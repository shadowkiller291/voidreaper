package fr.voidscythe;

import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.ai.attributes.AttributeModifier;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.EntityHitResult;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;
import net.minecraftforge.common.ForgeMod;
import net.minecraftforge.event.TickEvent;
import net.minecraftforge.event.entity.living.LivingDamageEvent;
import net.minecraftforge.event.entity.living.LivingHurtEvent;
import net.minecraftforge.event.entity.player.PlayerEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;
import java.util.*;

@Mod.EventBusSubscriber(modid=VoidMod.MOD_ID)
public final class GungnirSkills {
    private static final UUID WRATH_REACH=UUID.fromString("6fa6cde9-b2e1-4f2e-982c-f746f22f2604");
    private static final WeakHashMap<ServerPlayer,State> STATES=new WeakHashMap<>();
    private static final class State{
        final long[] cooldown=new long[8];
        final StringBuilder input=new StringBuilder(4);
        long lastClick=Long.MIN_VALUE/2, lastHit=Long.MIN_VALUE/2, lastInnateCue=Long.MIN_VALUE/2, wrathUntil;
        CombatCast.Token inputHand, flightHand;
        int clicksThisTick,combo,discharge;
        boolean ability;
        int castSerial;
        UUID flight;
    }
    private GungnirSkills(){}
    static boolean held(ServerPlayer p){return p.isAlive() && !p.isSpectator() && p.getMainHandItem().getItem() instanceof GungnirItem;}
    private static long now(ServerPlayer p){return p.serverLevel().getServer().overworld().getGameTime();}
    private static State state(ServerPlayer p){return STATES.computeIfAbsent(p,k->new State());}
    static int[] remaining(ServerPlayer p){
        State s=STATES.get(p);int[] out=new int[8];long now=now(p);
        if(s!=null)for(int i=0;i<8;i++)out[i]=(int)Math.max(0,s.cooldown[i]-now);
        return out;
    }
    private static void message(ServerPlayer p,String msg){p.displayClientMessage(Component.literal(msg).withStyle(ChatFormatting.GOLD),true);}
    private static void wear(ServerPlayer p){if(held(p))p.getMainHandItem().hurtAndBreak(1,p,e->e.broadcastBreakEvent(InteractionHand.MAIN_HAND));}
    static void click(ServerPlayer p,int button){
        if(!held(p) || (button!=0 && button!=1))return;
        State s=state(p);long t=now(p);
        if(s.inputHand==null || !s.inputHand.valid()){s.input.setLength(0);s.inputHand=CombatCast.capture(p);}
        if(s.inputHand==null)return;
        if(t!=s.lastClick)s.clicksThisTick=0;
        if(++s.clicksThisTick>2)return;
        if(t-s.lastClick>=GungnirRules.WINDOW || s.input.length()>=4)s.input.setLength(0);
        s.input.append(button==0?'G':'D');s.lastClick=t;
    }
    private static void clearWrath(ServerPlayer p,State s){
        s.wrathUntil=0;
        var reach=p.getAttribute(ForgeMod.ENTITY_REACH.get());
        if(reach!=null)reach.removeModifier(WRATH_REACH);
    }
    @SubscribeEvent public static void onTick(TickEvent.PlayerTickEvent e){
        if(e.phase!=TickEvent.Phase.END || !(e.player instanceof ServerPlayer p))return;
        State s=STATES.get(p);
        if(s==null)return;
        long t=now(p);
        if(!held(p)){
            s.input.setLength(0);s.inputHand=null;s.combo=s.discharge=0;s.flight=null;s.flightHand=null;s.castSerial++;
            if(s.wrathUntil!=0)clearWrath(p,s);
            return;
        }
        if(s.inputHand!=null && !s.inputHand.valid()){s.input.setLength(0);s.inputHand=null;}
        if(t-s.lastHit>GungnirRules.RESET)s.combo=s.discharge=0;
        if(s.wrathUntil!=0 && t>=s.wrathUntil)clearWrath(p,s);
        if(s.wrathUntil>t && (s.wrathUntil-t)%20==0)AstralSeal.SUN.aura(p,1.18);
        if(s.input.length()>0 && t-s.lastClick>=GungnirRules.WINDOW){
            int k=GungnirRules.skill(s.input.toString());s.input.setLength(0);
            if(k>=0)cast(p,k);
        }
    }
    @SubscribeEvent public static void logout(PlayerEvent.PlayerLoggedOutEvent e){
        if(e.getEntity() instanceof ServerPlayer p){State s=STATES.remove(p);if(s!=null)clearWrath(p,s);}
    }
    @SubscribeEvent public static void dimension(PlayerEvent.PlayerChangedDimensionEvent e){
        if(e.getEntity() instanceof ServerPlayer p){State s=STATES.get(p);if(s!=null){s.flight=null;s.flightHand=null;s.input.setLength(0);s.inputHand=null;s.combo=s.discharge=0;s.castSerial++;clearWrath(p,s);}}
    }
    static void cast(ServerPlayer p,int skill){
        if(!held(p) || skill<0 || skill>=8)return;
        State s=state(p);long t=now(p);
        if(CombatCast.busy(p))return;
        if(t<s.cooldown[skill]){message(p,GungnirRules.NAMES[skill]+" • "+((s.cooldown[skill]-t+19)/20)+" s");return;}
        if(skill==0 && s.flight!=null)return;
        CombatCast.Token cast=CombatCast.start(p,new int[]{15,16,14,19,16,19,19,20}[skill]);
        if(cast==null)return;
        p.stopUsingItem();
        // Direct keys and mouse sequences share cooldowns, range checks and server authority.
        s.cooldown[skill]=t+GungnirRules.COOLDOWN[skill];s.input.setLength(0);
        message(p,"✦ "+GungnirRules.NAMES[skill]+" ✦");
        // Play in Epic Fight mode; resolve mechanics at the corresponding contact frame.
        int serial=++s.castSerial;
        var level=p.serverLevel();
        var original=p.getMainHandItem();
        if(GungnirEpic.play(p,skill)){
            int delay=new int[]{6,6,3,9,7,9,8,8}[skill];
            Scheduler.later(delay,()->{
                if(cast.valid()&&held(p)&&p.serverLevel()==level&&p.getMainHandItem()==original&&
                    STATES.get(p)==s&&s.castSerial==serial&&p.connection!=null)
                    resolve(p,skill,s,now(p),true);
            });
        }else resolve(p,skill,s,t,false);
    }
    private static void resolve(ServerPlayer p,int skill,State s,long t,boolean animated){
        if(skill==0){
            GungnirProjectile spear=new GungnirProjectile(p.serverLevel(),p);
            spear.shootFromRotation(p,p.getXRot(),p.getYRot(),0f,3.2f,0f);
            s.flight=spear.getUUID();s.flightHand=CombatCast.capture(p);
            if(!p.serverLevel().addFreshEntity(spear)){s.flight=null;s.flightHand=null;s.cooldown[skill]=t;return;}
            if(!animated)p.swing(InteractionHand.MAIN_HAND,true);
            GungnirFx.streak(p.serverLevel(),p.getEyePosition().add(p.getLookAngle().scale(1.4)),p.getLookAngle(),1.1);
            p.serverLevel().playSound(null,p.blockPosition(),SoundEvents.TRIDENT_THROW,SoundSource.PLAYERS,1f,1.2f);
            return;
        }
        if(skill==6){
            s.wrathUntil=t+180;
            AstralEffects.wrath(p);
            AstralSeal.SUN.ground(p.serverLevel(),p.position(),2.15);
            var reach=p.getAttribute(ForgeMod.ENTITY_REACH.get());
            if(reach!=null){reach.removeModifier(WRATH_REACH);reach.addTransientModifier(new AttributeModifier(WRATH_REACH,"Courroux d’Asgard",2,AttributeModifier.Operation.ADDITION));}
            GungnirFx.shock(p.serverLevel(),p.position().add(0,1,0),12);
            GungnirFx.spiral(p.serverLevel(),p.position().add(0,.15,0),p.getLookAngle(),1.7);
        }else if(skill==7){
            AstralSeal.SUN.ground(p.serverLevel(),p.position(),1.45);
            p.heal(6f);p.getFoodData().eat(2,.5f);
            AstralEffects.blessing(p);
            p.addEffect(new MobEffectInstance(MobEffects.DAMAGE_RESISTANCE,160,0,true,false));
            GungnirFx.sparks(p.serverLevel(),p.position().add(0,1,0),12,.6);
            GungnirFx.sigil(p.serverLevel(),p.position().add(0,1,0),p.getLookAngle(),1.15);
        }else if(skill==4){
            for(LivingEntity x:targets(p,p.position(),18,24))
                x.addEffect(new MobEffectInstance(MobEffects.GLOWING,100,0,false,false));
            GungnirFx.sparks(p.serverLevel(),p.position().add(0,1,0),8,.8);
            GungnirFx.sigil(p.serverLevel(),p.getEyePosition().add(p.getLookAngle().scale(1.7)),p.getLookAngle(),1.3);
        }else if(skill==2){
            Vec3 d=p.getLookAngle().multiply(1,0,1).normalize();
            p.setDeltaMovement(d.x*1.1,.60,d.z*1.1);p.hurtMarked=true;
            GungnirFx.sparks(p.serverLevel(),p.position(),8,.35);
            GungnirFx.ring(p.serverLevel(),p.position().add(0,.1,0),d,1.6);
            if(!animated)p.swing(InteractionHand.MAIN_HAND,true);
        }else if(skill==1){
            Vec3 d=p.getLookAngle();Vec3 c=p.getEyePosition().add(d.scale(3.5));
            for(LivingEntity x:targets(p,c,3,Integer.MAX_VALUE)){
                Vec3 toward=x.getEyePosition().subtract(p.getEyePosition()).normalize();
                if(d.dot(toward)>.65 && p.hasLineOfSight(x))damage(p,x,1.65f);
            }
            if(!animated)p.swing(InteractionHand.MAIN_HAND,true);
            GungnirFx.shock(p.serverLevel(),c,8);
            GungnirFx.streak(p.serverLevel(),c,d,1.9);
        }else if(skill==3 || skill==5){
            double radius=skill==3?6:4.5;
            for(LivingEntity x:targets(p,p.position(),radius,Integer.MAX_VALUE)){
                if(!p.hasLineOfSight(x))continue;
                if(!damage(p,x,skill==3?.70f:1.15f))continue;
                Vec3 d=x.position().subtract(p.position()).multiply(1,0,1).normalize();
                x.push(d.x*(skill==3?.95:.42),skill==3?.28:.78,d.z*(skill==3?.95:.42));x.hurtMarked=true;
            }
            if(!animated)p.swing(InteractionHand.MAIN_HAND,true);
            GungnirFx.shock(p.serverLevel(),p.position().add(0,.35,0),16);
            if(skill==3)GungnirFx.spiral(p.serverLevel(),p.position().add(0,.2,0),p.getLookAngle(),5.5);
            else GungnirFx.ring(p.serverLevel(),p.position().add(0,.15,0),p.getLookAngle(),4.3);
        }
        wear(p);
        p.serverLevel().playSound(null,p.blockPosition(),SoundEvents.TRIDENT_HIT_GROUND,SoundSource.PLAYERS,.8f,1.2f);
    }

    static List<LivingEntity> targets(ServerPlayer p,Vec3 center,double radius,int limit){
        List<LivingEntity> all=CombatTargets.around(p,center,radius,true);
        return all.subList(0,Math.min(limit,all.size()));
    }
    private static boolean damage(ServerPlayer p,LivingEntity x,float factor){
        if(!CombatTargets.area(p,x))return false;
        State s=state(p);boolean prior=s.ability;s.ability=true;
        try{
            Vec3 at=x.getBoundingBox().getCenter();
            boolean hit=x.hurt(p.damageSources().playerAttack(p),30f*factor*(s.wrathUntil>now(p)?1.2f:1f));
            // The directed lightning is attached to this authoritative hit, never an ambient second damage source.
            if(hit)GungnirFx.lightning(p.serverLevel(),at,factor>=1.15f||s.wrathUntil>now(p));
            return hit;
        }finally{s.ability=prior;}
    }

    /** One authoritative damage pulse at the precise animation contact. */
    static void resolveInnate(ServerPlayer p){
        if(!held(p))return;
        State s=state(p);long tick=now(p);
        if(tick-s.lastInnateCue<12||!EchoFinisher.claimSpearContact(p))return;
        s.lastInnateCue=tick;
        Vec3 origin=p.getEyePosition().add(0,-.35,0), aim=p.getLookAngle().normalize();
        double range=GungnirRules.INNATE_RANGE;
        var enemies=p.serverLevel().getEntitiesOfClass(LivingEntity.class,
            p.getBoundingBox().inflate(range),x->{
                if(!CombatTargets.area(p,x)||!p.hasLineOfSight(x))return false;
                // Evaluate the point on the victim's box closest to the aim ray.
                AABB box=x.getBoundingBox();
                Vec3 middle=box.getCenter();
                double along=Math.max(0,middle.subtract(origin).dot(aim));
                Vec3 ray=origin.add(aim.scale(along));
                Vec3 nearest=new Vec3(Math.max(box.minX,Math.min(box.maxX,ray.x)),
                    Math.max(box.minY,Math.min(box.maxY,ray.y)),Math.max(box.minZ,Math.min(box.maxZ,ray.z)));
                Vec3 delta=nearest.subtract(origin);double forward=delta.dot(aim),dist=delta.lengthSqr();
                return GungnirRules.fractureCone(forward,Math.max(0,dist-forward*forward),dist);
            });
        int hits=0;
        // One field for the whole cone, regardless of how many targets are hit.
        AstralSeal.SUN.ground(p.serverLevel(),p.position(),2.65);
        GungnirFx.fracture(p.serverLevel(),origin.add(aim.scale(3.55)),aim,3.55);
        for(LivingEntity x:enemies){
            Vec3 at=x.getBoundingBox().getCenter();
            if(damage(p,x,GungnirRules.INNATE_HITS)){
                hits++;
                AstralEffects.discharge(x);
                GungnirFx.sparks(p.serverLevel(),at,2,.20);
            }
        }
        if(hits>0){
            message(p,"✦ Serment des Runes • "+GungnirRules.INNATE_HITS+" impacts × "+hits+" cible(s) ✦");
            p.serverLevel().playSound(null,p.blockPosition(),SoundEvents.TRIDENT_THUNDER,SoundSource.PLAYERS,.9f,1.2f);
        }
    }

    @SubscribeEvent public static void guard(LivingHurtEvent e){
        if(e.getEntity() instanceof ServerPlayer p && held(p) && p.isUsingItem()
            && p.getUseItem().getItem() instanceof GungnirItem && e.getSource().getEntity()!=null)
            e.setAmount(e.getAmount()*.70f);
    }
    @SubscribeEvent public static void comboDamage(LivingHurtEvent e){
        if(!(e.getSource().getDirectEntity() instanceof ServerPlayer p) || !held(p) || !CombatTargets.direct(p,e.getEntity()) || e.getAmount()<=0)return;
        State s=state(p);if(s.ability)return;
        if(GungnirEpic.innateHit(e.getSource())){e.setCanceled(true);return;}
        int combo=now(p)-s.lastHit>GungnirRules.RESET?0:s.combo;
        e.setAmount(e.getAmount()*GungnirRules.multiplier(combo)*(s.wrathUntil>now(p)?1.2f:1f));
    }
    @SubscribeEvent public static void comboHit(LivingDamageEvent e){
        if(!(e.getSource().getDirectEntity() instanceof ServerPlayer p) || !held(p) || !CombatTargets.direct(p,e.getEntity()) || e.getAmount()<=0)return;
        State s=state(p);if(s.ability)return;
        if(GungnirEpic.innateHit(e.getSource()))return;
        if(now(p)-s.lastHit>GungnirRules.RESET)s.combo=s.discharge=0;
        s.lastHit=now(p);s.combo=Math.min(5,s.combo+1);s.discharge++;
        Vec3 at=e.getEntity().position().add(0,e.getEntity().getBbHeight()*.6,0);
        GungnirFx.sparks(p.serverLevel(),at,3,.18);
        GungnirFx.lightning(p.serverLevel(),at,s.discharge>=5||s.wrathUntil>now(p));
        if(s.discharge>=5){
            s.discharge=0;
            // One electrical bonus on the fifth confirmed impact; the custom bolt cannot cause fire or friendly damage.
            e.setAmount(e.getAmount()+6f);
            AstralEffects.discharge(e.getEntity());
            GungnirFx.shock(p.serverLevel(),at,10);
            GungnirFx.sigil(p.serverLevel(),at,p.getLookAngle(),1.1);
            p.serverLevel().playSound(null,e.getEntity().blockPosition(),SoundEvents.TRIDENT_THUNDER,SoundSource.PLAYERS,.6f,1.6f);
            int arcs=0;
            for(LivingEntity x:targets(p,at,3.0,4))
                if(x!=e.getEntity() && p.hasLineOfSight(x) && arcs++<2)damage(p,x,.20f);
        }
    }

    static boolean validFlight(ServerPlayer p,GungnirProjectile spear){
        State s=STATES.get(p);
        return held(p) && s!=null && spear.level()==p.level() && spear.getUUID().equals(s.flight) && s.flightHand!=null && s.flightHand.valid();
    }
    static void endFlight(ServerPlayer p,GungnirProjectile spear){
        State s=STATES.get(p);if(s!=null && spear.getUUID().equals(s.flight)){s.flight=null;s.flightHand=null;}
    }
    static void land(ServerPlayer p,GungnirProjectile spear,HitResult hit){
        Vec3 impact=hit.getLocation();
        if(p.distanceToSqr(impact)>256.0*256.0)return;
        if(hit instanceof EntityHitResult entity && entity.getEntity() instanceof LivingEntity x && CombatTargets.area(p,x))damage(p,x,1.4f);
        if(!(hit instanceof EntityHitResult))GungnirFx.lightning(p.serverLevel(),impact,true);
        GungnirFx.shock(p.serverLevel(),impact,16);
        GungnirFx.ring(p.serverLevel(),impact,p.getLookAngle(),1.8);
        Vec3 dir=spear.getDeltaMovement().normalize();
        if(dir.lengthSqr()<.001)dir=p.getLookAngle();
        Vec3 dest=safeLanding(p,impact,dir);
        if(dest!=null){
            GungnirFx.sparks(p.serverLevel(),p.position().add(0,.5,0),8,.4);
            GungnirFx.streak(p.serverLevel(),p.position().add(0,.8,0),p.getLookAngle(),1.3);
            p.teleportTo(p.serverLevel(),dest.x,dest.y,dest.z,p.getYRot(),p.getXRot());
            p.setDeltaMovement(Vec3.ZERO);p.fallDistance=0;p.hurtMarked=true;
            GungnirFx.sigil(p.serverLevel(),dest.add(0,1,0),p.getLookAngle(),1.1);
            p.serverLevel().playSound(null,p.blockPosition(),SoundEvents.ENDERMAN_TELEPORT,SoundSource.PLAYERS,.8f,1.4f);
        }else message(p,"Gungnir • aucune destination sûre");
        wear(p);
    }
    private static Vec3 safeLanding(ServerPlayer p,Vec3 impact,Vec3 dir){
        ServerLevel lv=p.serverLevel();
        Vec3 back=dir.scale(-1);
        // Only try positions on the incoming side of the impact: no wall phasing or forced chunk loads.
        Vec3 near=impact.add(back.scale(.05));
        for(double dist:new double[]{.85,1.5,2.1,2.8}){
            Vec3 base=impact.add(back.scale(dist));
            for(int y:new int[]{0,-1,1,-2,2,-3}){
                Vec3 dest=new Vec3(base.x,Math.floor(base.y)+y+.01,base.z);
                BlockPos feet=BlockPos.containing(dest),head=feet.above(),floor=feet.below();
                if(!lv.hasChunkAt(feet)||!lv.hasChunkAt(head)||!lv.hasChunkAt(floor)||lv.isOutsideBuildHeight(feet)||!lv.getWorldBorder().isWithinBounds(feet))continue;
                if(!lv.getFluidState(feet).isEmpty()||!lv.getFluidState(head).isEmpty()||!lv.getFluidState(floor).isEmpty())continue;
                var floorState=lv.getBlockState(floor);
                if(!floorState.isFaceSturdy(lv,floor,Direction.UP)||floorState.is(Blocks.MAGMA_BLOCK)||floorState.is(Blocks.CAMPFIRE)||floorState.is(Blocks.SOUL_CAMPFIRE)||floorState.is(Blocks.CACTUS)||floorState.is(Blocks.POWDER_SNOW))continue;
                if(lv.getBlockState(feet).is(Blocks.FIRE)||lv.getBlockState(feet).is(Blocks.SOUL_FIRE)||lv.getBlockState(feet).is(Blocks.POWDER_SNOW))continue;
                if(!lv.noCollision(p,p.getBoundingBox().move(dest.subtract(p.position()))))continue;
                if(lv.clip(new ClipContext(near,dest.add(0,.8,0),ClipContext.Block.COLLIDER,ClipContext.Fluid.NONE,p)).getType()!=HitResult.Type.MISS)continue;
                return dest;
            }
        }
        return null;
    }
}
