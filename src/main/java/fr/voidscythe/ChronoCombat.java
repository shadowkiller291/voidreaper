package fr.voidscythe;

import net.minecraft.core.particles.*;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.*;
import net.minecraft.sounds.*;
import net.minecraft.world.effect.*;
import net.minecraft.world.entity.*;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.projectile.Projectile;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.phys.*;
import net.minecraftforge.event.TickEvent;
import net.minecraftforge.event.entity.living.*;
import net.minecraftforge.event.entity.player.PlayerEvent;
import net.minecraftforge.eventbus.api.*;
import net.minecraftforge.fml.common.Mod;
import java.util.*;

@Mod.EventBusSubscriber(modid=VoidMod.MOD_ID)
public final class ChronoCombat {
    private static final Map<ServerPlayer,State> STATES=new WeakHashMap<>();
    private static final DustParticleOptions ICE=new DustParticleOptions(new org.joml.Vector3f(.2f,.88f,1f),.87f);
    private record Snap(long tick,Vec3 at,float hp){}
    private static class State {
        final Deque<Snap> past=new ArrayDeque<>();
        ItemStack blade;
        String prefix="";
        int mode=-2,bits,index,errors,lag;
        long start,lock,last,anchor;
        Vec3 origin;
    }
    static boolean held(ServerPlayer p){return p.isAlive() && !p.isSpectator() && p.getMainHandItem().getItem() instanceof KatanaItem;}
    private static long now(ServerPlayer p){return p.serverLevel().getGameTime();}
    private static long remaining(ServerPlayer p,int i){return Math.max(0,p.getPersistentData().getLong("AstralJiku"+i)-now(p));}
    private static void sync(ServerPlayer p,State s){
        int[] cd=new int[4];
        for(int i=0;i<4;i++)cd[i]=(int)remaining(p,i);
        new ChronoPacket(s.mode,s.bits,s.index,s.errors,(int)(now(p)-s.start),s.prefix,cd).send(p);
    }
    private static void stop(ServerPlayer p,State s){
        if(s.mode>=0)p.getPersistentData().putLong("AstralRitualLock",now(p)+100);
        s.mode=-2;s.prefix="";s.lock=now(p)+8;s.blade=null;sync(p,s);
    }
    static void toggle(ServerPlayer p){
        State s=STATES.computeIfAbsent(p,k->new State());
        if(s.mode!=-2){stop(p,s);return;}
        if(now(p)<s.lock || p.isPassenger())return;
        if(now(p)<p.getPersistentData().getLong("AstralRitualLock")){
            p.displayClientMessage(Component.literal("§b⌛ "+((p.getPersistentData().getLong("AstralRitualLock")-now(p)+19)/20)+" s"),true);return;
        }
        p.stopUsingItem();s.anchor=now(p);s.mode=-1;s.blade=p.getMainHandItem();s.start=now(p);
        s.index=s.errors=s.bits=0;s.prefix="";sync(p,s);
    }
    static void input(ServerPlayer p,int key,int note,float displayed){
        State s=STATES.get(p);
        if(s==null || s.mode==-2)return;
        if(key==6 || s.blade!=p.getMainHandItem()){stop(p,s);return;}
        if(key!=4 && key!=5)return;
        if(s.mode==-1){
            if(note!=-1)return;
            s.prefix+=key==4?"G":"D";
            int select=ChronoRules.selection(s.prefix);
            if(select==-2){s.prefix="";sync(p,s);return;}
            if(select==-1){sync(p,s);return;}
            if(remaining(p,select)>0 || (select==2 && (s.past.isEmpty() || s.past.getFirst().tick>=s.anchor))){
                p.displayClientMessage(Component.literal("§c⌛ ").append(Component.translatable("tooltip.voidscythe.jiku."+select)),true);stop(p,s);return;
            }
            p.getPersistentData().putLong("AstralRitualLock",now(p)+100);s.mode=select;s.bits=p.getRandom().nextInt();s.start=now(p);s.origin=p.position();
            s.lag=Math.min(6,Math.max(0,Math.round(p.latency/50f)));
            sync(p,s);
            clearTargets(p);return;
        }
        // Ignore late packets for expired notes. Only accept the displayed time within bounded network jitter.
        double elapsed=now(p)-s.start-s.lag;
        if(!Float.isFinite(displayed) || Math.abs(elapsed-displayed)>2.5)return;
        if(note==s.index+1 && displayed>ChronoRules.due(s.mode,s.index)+ChronoRules.window(s.mode)){
            s.errors++;
            advance(p,s);
        }
        if(s.mode<0 || note!=s.index)return;
        if(!ChronoRules.correct(s.mode,s.index,s.bits,key-4,displayed))s.errors++;
        advance(p,s);
    }
    private static void advance(ServerPlayer p,State s){
        int spell=s.mode;
        if(++s.index<ChronoRules.COUNT[spell] && s.errors<5){sync(p,s);return;}
        int mistakes=s.errors;
        p.displayClientMessage(Component.literal((mistakes==5?"§c":"§b")+ChronoRules.GRADE[mistakes]),true);
        if(mistakes<5 && spell==2 && !rewind(p,s,ChronoRules.POWER[mistakes])){
            stop(p,s);
            p.getPersistentData().remove("AstralRitualLock");
            p.displayClientMessage(Component.translatable("tooltip.voidscythe.jiku.unsafe"),true);
            return;
        }
        if(mistakes<5)p.getPersistentData().putLong("AstralJiku"+spell,now(p)+ChronoRules.CD[spell]);
        stop(p,s);
        if(mistakes<5)cast(p,s,spell,ChronoRules.POWER[mistakes]);
    }
    private static boolean active(ServerPlayer p){
        State s=STATES.get(p);
        return s!=null && s.mode>=0 && held(p) && s.blade==p.getMainHandItem();
    }
    private static void clearTargets(ServerPlayer p){
        for(Mob mob:p.serverLevel().getEntitiesOfClass(Mob.class,p.getBoundingBox().inflate(15),
            x->x.getTarget()==p && x.distanceToSqr(p)<=225))mob.setTarget(null);
    }
    @SubscribeEvent public static void target(LivingChangeTargetEvent e){
        if(e.getNewTarget() instanceof ServerPlayer p && active(p) && e.getEntity() instanceof Mob mob && mob.distanceToSqr(p)<=225)
            e.setNewTarget(null);
    }
    @SubscribeEvent public static void logout(PlayerEvent.PlayerLoggedOutEvent e){STATES.remove(e.getEntity());}
    @SubscribeEvent public static void dimension(PlayerEvent.PlayerChangedDimensionEvent e){STATES.remove(e.getEntity());}
    @SubscribeEvent public static void tick(TickEvent.PlayerTickEvent e){
        if(e.phase!=TickEvent.Phase.END || !(e.player instanceof ServerPlayer p))return;
        if(!p.isAlive() || p.isSpectator()){STATES.remove(p);return;}
        State s=STATES.computeIfAbsent(p,k->new State());
        long t=now(p);
        s.past.addLast(new Snap(t,p.position(),p.getHealth()));
        while(!s.past.isEmpty() && s.past.getFirst().tick<t-480)s.past.removeFirst();
        if(!held(p)){
            if(s.mode!=-2)stop(p,s);
            s.last=0;return;
        }
        if(s.last==0 || (s.mode==-2 && t%20==0))sync(p,s);
        s.last=t;
        if(s.mode==-2)return;
        if(s.blade!=p.getMainHandItem() || p.isPassenger() || (s.mode==-1 && t-s.start>120)){stop(p,s);return;}
        if(s.mode<0)return;
        if(p.position().distanceToSqr(s.origin)>4){stop(p,s);return;}
        clearTargets(p);
        if(t-s.start-s.lag>ChronoRules.due(s.mode,s.index)+ChronoRules.window(s.mode)+2.5){
            s.errors++;advance(p,s);
        }
    }
    @SubscribeEvent(priority=EventPriority.HIGH)
    public static void guard(LivingHurtEvent e){
        if(e.getSource().getDirectEntity() instanceof ServerPlayer attacker && active(attacker)){e.setCanceled(true);return;}
        if(!(e.getEntity() instanceof ServerPlayer p) || !held(p) || !p.isUsingItem() || p.getUseItem()!=p.getMainHandItem()
            || !(e.getSource().getDirectEntity() instanceof LivingEntity foe) || !CombatTargets.direct(p,foe)
            || p.getLookAngle().dot(foe.position().subtract(p.position()).normalize())<.2)return;
        if(p.getTicksUsingItem()>6){e.setAmount(e.getAmount()*.35f);return;}
        p.stopUsingItem();p.getCooldowns().addCooldown(VoidMod.JIKU.get(),18);e.setCanceled(true);
        EchoDuVide.playTechnique(p,"jiku_4");
        cut(p,2,false);foe.hurt(p.damageSources().playerAttack(p),(float)p.getAttributeValue(Attributes.ATTACK_DAMAGE)*1.25f);
        foe.knockback(.75,p.getX()-foe.getX(),p.getZ()-foe.getZ());
    }
    private static final int[] ANGLES={-38,29,-9,73,-57,16,-44};
    // Epic Fight owns hit deduplication, damage, and the six-strike cap for each phase.
    static List<Entity> zankaiTargets(ServerPlayer p){
        Vec3 origin=p.getEyePosition().add(0,-.52,0);
        Vec3 end=origin.add(p.getLookAngle().scale(2.65));
        List<Entity> hits=new ArrayList<>();
        for(LivingEntity target:p.serverLevel().getEntitiesOfClass(LivingEntity.class,new AABB(origin,end).inflate(1.1))){
            if(!CombatTargets.direct(p,target) || !p.hasLineOfSight(target))continue;
            AABB box=target.getBoundingBox();
            if(CombatTargets.distanceSquared(target,origin)>2.65*2.65)continue;
            if(box.getCenter().subtract(origin).dot(p.getLookAngle())<0 && !box.contains(origin))continue;
            AABB sweep=box.inflate(.95,.65,.95);
            if(sweep.contains(origin) || sweep.clip(origin,end).isPresent())hits.add(target);
        }
        hits.sort(Comparator.comparingDouble(e->e.distanceToSqr(p)));
        return hits;
    }
    static void cut(ServerPlayer p,int phase,boolean innate){
        Vec3 forward=p.getLookAngle();
        Vec3 right=p.getViewVector(1).cross(new Vec3(0,1,0)).normalize();
        Vec3 up=right.cross(forward);
        Vec3 center=p.getEyePosition().add(forward.scale(1.85)).add(0,-.52,0);
        for(int i=0;i<(phase==6?3:2);i++){
            double angle=Math.toRadians(ANGLES[phase]+i*61);
            Vec3 span=right.scale(Math.cos(angle)).add(up.scale(Math.sin(angle))).scale(phase==6?2.45:1.75);
            Vec3 mid=center.add(forward.scale(i*.32)).add(0,(phase%3-1)*.18+i*.12,0);
            CutPacket.send(p,mid.subtract(span),mid.add(span),phase==6,innate && i==0?p.getId():-1);
        }
    }
    @SubscribeEvent(priority=EventPriority.LOWEST)
    public static void impact(LivingHurtEvent e){
        if(e.getSource().getDirectEntity() instanceof ServerPlayer p && held(p) && e.getAmount()>0){
            Vec3 mid=e.getEntity().getBoundingBox().getCenter();
            Vec3 span=p.getLookAngle().cross(new Vec3(0,1,0)).normalize().add(0,p.tickCount%2==0?.58:-.58,0);
            CutPacket.send(p,mid.subtract(span),mid.add(span),false);
        }
    }
    private static boolean safe(ServerPlayer p,Vec3 at){
        var lv=p.serverLevel();
        var box=p.getBoundingBox().move(at.subtract(p.position()));
        var pos=net.minecraft.core.BlockPos.containing(at);
        return lv.hasChunkAt(pos) && lv.getWorldBorder().isWithinBounds(box) && lv.noCollision(p,box)
            && !lv.containsAnyLiquid(box) && lv.getBlockState(pos.below()).blocksMotion();
    }
    private static boolean rewind(ServerPlayer p,State s,float power){
        long first=s.anchor-Math.round(100*power);
        for(Snap snap:s.past){
            if(snap.tick<first)continue;
            if(snap.tick>=s.anchor)break;
            Vec3 at=snap.at;
            var lv=p.serverLevel();
            var box=p.getBoundingBox().move(at.subtract(p.position()));
            if(!lv.hasChunkAt(net.minecraft.core.BlockPos.containing(at)) ||
               !lv.getWorldBorder().isWithinBounds(box) || !lv.noCollision(p,box) ||
               lv.containsAnyLiquid(box) || lv.noCollision(p,box.move(0,-.08,0)))continue;
            Vec3 old=p.position();
            p.connection.teleport(at.x,at.y,at.z,p.getYRot(),p.getXRot());
            p.setDeltaMovement(Vec3.ZERO);
            p.hurtMarked=true;
            p.fallDistance=0;
            if(snap.hp>p.getHealth())p.heal((snap.hp-p.getHealth())*power);
            lv.sendParticles(ICE,old.x,old.y+1,old.z,32,.4,.7,.4,.06);
            return true;
        }
        return false;
    }
    private static void cast(ServerPlayer p,State s,int spell,float power){
        var lv=p.serverLevel();var eye=p.getEyePosition();var dir=p.getLookAngle();
        EchoDuVide.playTechnique(p,"jiku_"+spell);
        float attack=(float)p.getAttributeValue(Attributes.ATTACK_DAMAGE);
        lv.playSound(null,p.blockPosition(),SoundEvents.ENDERMAN_TELEPORT,SoundSource.PLAYERS,.7f,1.35f);
        if(spell==3){
            freeze(p,Math.round(200*power));
            p.addEffect(new MobEffectInstance(MobEffects.MOVEMENT_SPEED,Math.round(200*power),0,false,false));
        }else if(spell==2){
            lv.sendParticles(ICE,p.getX(),p.getY()+1,p.getZ(),32,.4,.7,.4,.06);
        }else if(spell==1){
            Vec3 d=dir.multiply(1,0,1).normalize(),dest=p.position();
            for(double r=.5;r<=8*power;r+=.5){
                Vec3 q=p.position().add(d.scale(r));
                if(!lv.noCollision(p,p.getBoundingBox().move(d.scale(r))))break;
                if(safe(p,q))dest=q;
            }
            if(dest.distanceToSqr(p.position())<.25)return;
            for(var foe:CombatTargets.around(p,p.position(),9,true)){
                Vec3 rel=foe.position().subtract(p.position());
                double along=rel.dot(d);
                if(along>=0 && along<=dest.distanceTo(p.position())+1 && rel.subtract(d.scale(along)).lengthSqr()<2.25)
                    foe.hurt(p.damageSources().playerAttack(p),attack*power);
            }
            CutPacket.send(p,p.position().add(0,.8,0),dest.add(0,1.3,0),true);
            p.teleportTo(dest.x,dest.y,dest.z);
            p.addEffect(new MobEffectInstance(MobEffects.DAMAGE_RESISTANCE,6,2,false,false));
        }else{
            Vec3 end=lv.clip(new net.minecraft.world.level.ClipContext(eye,eye.add(dir.scale(15)),
                net.minecraft.world.level.ClipContext.Block.COLLIDER,net.minecraft.world.level.ClipContext.Fluid.NONE,p)).getLocation();
            for(var foe:lv.getEntitiesOfClass(LivingEntity.class,new AABB(eye,end).inflate(.85))){
                if(!CombatTargets.direct(p,foe) || !p.hasLineOfSight(foe)
                    || CombatTargets.distanceSquared(foe,eye)>225
                    || foe.getBoundingBox().getCenter().subtract(eye).dot(dir)<0)continue;
                var box=foe.getBoundingBox().inflate(.85);
                if(box.contains(eye)||box.clip(eye,end).isPresent()){
                    if(foe.hurt(p.damageSources().playerAttack(p),attack*2*power))
                        foe.addEffect(new MobEffectInstance(MobEffects.MOVEMENT_SLOWDOWN,40,1,false,false));
                }
            }
            // A ray seen along its own axis collapses to a point. Sweep across it instead.
            Vec3 side=Vec3.directionFromRotation(0,p.getYRot()+90);
            Vec3 blade=side.scale(1.45).add(dir.cross(side).scale(.7));
            double distance=eye.distanceTo(end);
            for(double d=Math.min(1.5,distance);d<=distance;d+=3){
                Vec3 mid=eye.add(dir.scale(d));
                CutPacket.send(p,mid.subtract(blade),mid.add(blade),d<=1.5);
            }
            if(distance>1)CutPacket.send(p,eye.add(dir).add(0,-.6,0),end,false);
        }
        lv.sendParticles(ParticleTypes.REVERSE_PORTAL,p.getX(),p.getY()+1,p.getZ(),30,.45,.8,.45,.1);
    }
    // Snapshot only nearby hostiles and hostile shots. No server tick-rate or AI flag changes.
    private static final Map<Entity,Long> PAUSED=new WeakHashMap<>();
    private static final Set<Projectile> SUSPENDED=new HashSet<>();
    private static void freeze(ServerPlayer p,int ticks){
        ServerLevel lv=p.serverLevel();
        long until=now(p)+ticks;
        for(var mob:CombatTargets.around(p,p.position(),15,true)){
            if(!(mob instanceof Mob) || mob.distanceToSqr(p)>225)continue;
            PAUSED.merge(mob,until,Math::max);
            mob.setDeltaMovement(Vec3.ZERO);mob.hurtMarked=true;
            mob.addEffect(new MobEffectInstance(MobEffects.GLOWING,ticks,0,false,false));
        }
        for(var shot:lv.getEntitiesOfClass(Projectile.class,p.getBoundingBox().inflate(15))){
            if(shot.distanceToSqr(p)>225 || !p.hasLineOfSight(shot))continue;
            if(shot.getOwner() instanceof LivingEntity shooter && !CombatTargets.direct(p,shooter))continue;
            PAUSED.merge(shot,until,Math::max);
        }
        for(int i=0;i<24;i++){
            double a=i*Math.PI/12;
            lv.sendParticles(ICE,p.getX()+Math.cos(a)*3,p.getY()+.25,p.getZ()+Math.sin(a)*3,2,0,.4,0,0);
        }
    }
    @SubscribeEvent public static void stasis(LivingEvent.LivingTickEvent e){
        if(e.getEntity() instanceof Mob mob && mob.level() instanceof ServerLevel lv && PAUSED.getOrDefault(mob,0L)>lv.getGameTime()){
            // Keep vanilla damage immunity counting down while AI and locomotion are suspended.
            if(mob.invulnerableTime>0)mob.invulnerableTime--;
            mob.setDeltaMovement(Vec3.ZERO);
            if(mob.isAlive())e.setCanceled(true);
        }
    }
    @SubscribeEvent public static void level(TickEvent.LevelTickEvent e){
        if(!(e.level instanceof ServerLevel lv))return;
        if(e.phase==TickEvent.Phase.END){
            SUSPENDED.removeIf(shot->{if(shot.level()!=lv)return false;shot.canUpdate(true);return true;});
            return;
        }
        PAUSED.entrySet().removeIf(x->x.getKey().isRemoved() || (x.getKey().level()==lv && x.getValue()<=lv.getGameTime()));
        for(Entity entity:PAUSED.keySet())if(entity instanceof Projectile shot && shot.level()==lv && shot.canUpdate()){
            SUSPENDED.add(shot);shot.canUpdate(false);
        }
    }
    @SubscribeEvent public static void leave(net.minecraftforge.event.entity.EntityLeaveLevelEvent e){
        if(e.getLevel().isClientSide)return;
        PAUSED.remove(e.getEntity());
        if(e.getEntity() instanceof Projectile shot && SUSPENDED.remove(shot))shot.canUpdate(true);
    }
}
