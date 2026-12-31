package fr.voidscythe;

import net.minecraft.core.particles.DustParticleOptions;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.ai.attributes.*;
import net.minecraft.world.phys.Vec3;
import net.minecraft.network.chat.Component;
import net.minecraftforge.event.TickEvent;
import net.minecraftforge.event.entity.living.*;
import net.minecraftforge.event.entity.player.PlayerEvent;
import net.minecraftforge.eventbus.api.EventPriority;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;
import org.joml.Vector3f;
import java.util.*;

/** Server-authoritative mechanics; no idle particles or world-wide scans. */
@Mod.EventBusSubscriber(modid=VoidMod.MOD_ID)
public final class BerserkerSkills {
    private static final UUID RAGE_ARMOR=UUID.fromString("419082a3-37db-49af-a000-85b901b24322");
    private static final DustParticleOptions RED=new DustParticleOptions(new Vector3f(1f,.025f,.075f),.8f);
    private static final WeakHashMap<ServerPlayer,State> STATES=new WeakHashMap<>();
    private static final WeakHashMap<LivingEntity,Bleed> BLEEDS=new WeakHashMap<>();
    private static final WeakHashMap<ServerLevel,long[]> FX=new WeakHashMap<>();
    private static final class State {final long[] next=new long[3];long rageUntil;}
    private static final class Bleed {
        final UUID owner; final float amount; long next; int pulses=BerserkerRules.BLEED_PULSES;
        Bleed(ServerPlayer p,LivingEntity target){owner=p.getUUID();amount=BerserkerRules.bleedPulse(target.getMaxHealth());next=target.level().getGameTime()+BerserkerRules.BLEED_INTERVAL;}
    }
    private static boolean bleeding;
    static boolean held(ServerPlayer p){return p.getMainHandItem().getItem() instanceof BerserkerItem;}
    private static boolean rage(ServerPlayer p){State s=STATES.get(p);return held(p)&&s!=null&&CombatCast.now(p)<s.rageUntil;}
    static int[] remaining(ServerPlayer p){
        State s=STATES.get(p);int[] a=new int[4];
        if(s!=null)for(int i=0;i<3;i++)a[i]=(int)Math.max(0,s.next[i]-CombatCast.now(p));
        return a;
    }
    private static void sparks(ServerLevel level,Vec3 at,int count,double spread){
        long[] b=FX.computeIfAbsent(level,k->new long[2]);
        if(b[0]!=level.getGameTime()){b[0]=level.getGameTime();b[1]=0;}
        count=(int)Math.min(count,24-b[1]);if(count<=0)return;b[1]+=count;
        level.sendParticles(RED,at.x,at.y,at.z,count,spread,spread*.65,spread,.025);
    }
    static void cast(ServerPlayer p,int skill){
        if(!held(p)||!p.isAlive()||p.isSpectator()||skill<0||skill>2)return;
        State s=STATES.computeIfAbsent(p,k->new State());long now=CombatCast.now(p);
        if(now<s.next[skill]||CombatCast.busy(p))return;
        CombatCast.Token token=CombatCast.start(p,skill==0?18:skill==1?23:16);
        if(token==null)return;
        s.next[skill]=now+BerserkerRules.COOLDOWN[skill];
        p.stopUsingItem();
        EchoDuVide.playTechnique(p,"berserker_cast_"+skill);
        if(skill==2){
            s.rageUntil=now+BerserkerRules.RAGE_DURATION;armor(p,true);
            sparks(p.serverLevel(),p.position().add(0,1,0),18,.55);
            p.serverLevel().playSound(null,p.blockPosition(),net.minecraft.sounds.SoundEvents.RAVAGER_ROAR,net.minecraft.sounds.SoundSource.PLAYERS,.65f,.85f);
            return;
        }
        Vec3 look=p.getLookAngle();Vec3 flat=new Vec3(look.x,0,look.z).normalize();
        if(skill==0){
            final Vec3 initialFacing=flat;
            // Short physical lunge: movement remains subject to normal world collision.
            var target=CombatTargets.around(p,p.position().add(0,.8,0),6,true).stream()
                .filter(t->initialFacing.dot(t.position().subtract(p.position()).normalize())>.55).findFirst().orElse(null);
            if(target!=null){
                Vec3 toward=target.position().subtract(p.position());flat=new Vec3(toward.x,0,toward.z).normalize();
            }
            double distance=target==null?2.0:Math.min(3.2,Math.max(0,p.distanceTo(target)-1.2));
            Vec3 velocity=flat.scale(Math.min(.92,distance*.37));
            p.setDeltaMovement(velocity.x,Math.max(p.getDeltaMovement().y,.07),velocity.z);p.hurtMarked=true;
        }
        final Vec3 heading=flat;
        Scheduler.later(skill==0?6:9,()->{
            if(!token.valid()||!held(p))return;
            Vec3 center=p.position().add(0,.85,0);
            float strength=(float)p.getAttributeValue(Attributes.ATTACK_DAMAGE)*(skill==0?BerserkerRules.ASSAULT:BerserkerRules.DEVASTATION);
            int hits=0;
            for(LivingEntity target:CombatTargets.around(p,center,skill==0?2.6:3.0,true)){
                Vec3 delta=target.position().subtract(p.position());Vec3 direction=new Vec3(delta.x,0,delta.z).normalize();
                if(direction.lengthSqr()>0&&heading.dot(direction)<(skill==0?.30:-.25))continue;
                if(target.hurt(p.damageSources().playerAttack(p),strength)){
                    target.knockback(skill==0?1.05:.65,p.getX()-target.getX(),p.getZ()-target.getZ());
                    if(++hits>=6)break;
                }
            }
            sparks(p.serverLevel(),center.add(heading.scale(1.05)),skill==0?14:22,.6);
            p.serverLevel().playSound(null,p.blockPosition(),net.minecraft.sounds.SoundEvents.PLAYER_ATTACK_STRONG,net.minecraft.sounds.SoundSource.PLAYERS,.85f,skill==0?.95f:.70f);
        });
    }
    @SubscribeEvent(priority=EventPriority.NORMAL)
    public static void hurt(LivingHurtEvent event){
        if(!bleeding&&event.getSource().getDirectEntity() instanceof ServerPlayer p&&rage(p)&&CombatTargets.direct(p,event.getEntity()))
            event.setAmount(event.getAmount()*BerserkerRules.RAGE_DAMAGE);
    }
    @SubscribeEvent(priority=EventPriority.LOWEST)
    public static void damage(LivingDamageEvent event){
        if(bleeding||event.getAmount()<=0||!(event.getSource().getDirectEntity() instanceof ServerPlayer p)
            ||!held(p)||!CombatTargets.direct(p,event.getEntity()))return;
        LivingEntity target=event.getEntity();
        p.heal(BerserkerRules.heal(event.getAmount(),target.getHealth()));
        if(target.getRandom().nextFloat()<BerserkerRules.BLEED_CHANCE&&!BLEEDS.containsKey(target))BLEEDS.put(target,new Bleed(p,target));
        sparks(p.serverLevel(),target.position().add(0,target.getBbHeight()*.6,0),3,.13);
    }
    @SubscribeEvent public static void tick(TickEvent.ServerTickEvent event){
        if(event.phase!=TickEvent.Phase.END||BLEEDS.isEmpty())return;
        var it=BLEEDS.entrySet().iterator();
        while(it.hasNext()){
            var entry=it.next();LivingEntity target=entry.getKey();Bleed b=entry.getValue();
            if(target==null||!target.isAlive()||!(target.level() instanceof ServerLevel lv)){it.remove();continue;}
            if(lv.getGameTime()<b.next)continue;
            ServerPlayer p=lv.getServer().getPlayerList().getPlayer(b.owner);
            if(p==null||!p.isAlive()||!held(p)||p.level()!=lv||!CombatTargets.direct(p,target)){it.remove();continue;}
            b.next+=BerserkerRules.BLEED_INTERVAL;b.pulses--;
            try{bleeding=true;target.hurt(p.damageSources().playerAttack(p),b.amount);}finally{bleeding=false;}
            sparks(lv,target.position().add(0,target.getBbHeight()*.55,0),2,.15);
            if(b.pulses<=0||!target.isAlive())it.remove();
        }
    }
    private static void armor(ServerPlayer p,boolean enabled){
        AttributeInstance a=p.getAttribute(Attributes.ARMOR);if(a==null)return;
        if(enabled){if(a.getModifier(RAGE_ARMOR)==null)a.addTransientModifier(new AttributeModifier(RAGE_ARMOR,"Berserker rage penalty",-.15,AttributeModifier.Operation.MULTIPLY_TOTAL));}
        else if(a.getModifier(RAGE_ARMOR)!=null)a.removeModifier(RAGE_ARMOR);
    }
    @SubscribeEvent public static void playerTick(TickEvent.PlayerTickEvent event){
        if(event.phase!=TickEvent.Phase.END||!(event.player instanceof ServerPlayer p)||!STATES.containsKey(p))return;
        State s=STATES.get(p);
        if(!held(p)||!p.isAlive())s.rageUntil=0;
        armor(p,rage(p));
    }
    @SubscribeEvent public static void logout(PlayerEvent.PlayerLoggedOutEvent event){
        if(event.getEntity() instanceof ServerPlayer p){armor(p,false);STATES.remove(p);}
    }
    private BerserkerSkills(){}
}
