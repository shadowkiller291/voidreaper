package fr.voidscythe;

import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.ai.attributes.*;
import net.minecraft.world.phys.Vec3;
import net.minecraftforge.event.TickEvent;
import net.minecraftforge.event.entity.living.LivingDamageEvent;
import net.minecraftforge.event.entity.living.LivingHurtEvent;
import net.minecraftforge.event.entity.player.PlayerEvent;
import net.minecraftforge.eventbus.api.EventPriority;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import java.util.UUID;
import java.util.WeakHashMap;

/** New independent moves: short physical rush, paired cuts, and a timed defensive stance.
 * All hits, cooldowns and progression are server-authoritative; no ambient polling of mobs. */
@Mod.EventBusSubscriber(modid=VoidMod.MOD_ID)
public final class BerserkerSkills {
    private static final UUID VOW_ARMOR=UUID.fromString("419082a3-37db-49af-a000-85b901b24322");
    private static final WeakHashMap<ServerPlayer,State> STATES=new WeakHashMap<>();
    private static final class State {
        final long[] next=new long[3];
        long vowUntil,furyUntil,nextReward; int fury;
    }
    static boolean held(ServerPlayer p){return p.getMainHandItem().getItem() instanceof BerserkerItem;}
    private static boolean vowed(ServerPlayer p){State s=STATES.get(p);return held(p)&&s!=null&&CombatCast.now(p)<s.vowUntil;}
    static int[] remaining(ServerPlayer p){
        State s=STATES.get(p);int[] a=new int[4];
        if(s!=null)for(int i=0;i<3;i++)a[i]=(int)Math.max(0,s.next[i]-CombatCast.now(p));
        a[3]=BerserkerGuard.stamina(p);return a;
    }
    static void cast(ServerPlayer p,int skill){
        if(!held(p)||!p.isAlive()||p.isSpectator()||skill<0||skill>2||BerserkerGuard.blocking(p))return;
        State s=STATES.computeIfAbsent(p,k->new State());long now=CombatCast.now(p);
        if(now<s.next[skill]||CombatCast.busy(p))return;
        CombatCast.Token token=CombatCast.start(p,skill==0?22:skill==1?31:21);
        if(token==null)return;
        s.next[skill]=now+BerserkerRules.COOLDOWN[skill];
        p.stopUsingItem();EchoDuVide.playTechnique(p,"berserker_cast_"+skill);
        if(skill==2){
            Scheduler.later(6,()->{
                if(!token.valid()||!held(p))return;
                s.vowUntil=CombatCast.now(p)+BerserkerRules.VOW_DURATION;
                AstralEffects.vow(p);
                armor(p,true);BerserkerGuard.restore(p,BerserkerRules.VOW_GUARD);
                BerserkerFx.ring(p,true);
                p.serverLevel().playSound(null,p.blockPosition(),SoundEvents.SHIELD_BLOCK,SoundSource.PLAYERS,.9f,.65f);
            });
            return;
        }
        Vec3 look=p.getLookAngle(),heading=new Vec3(look.x,0,look.z).normalize();
        if(skill==0){
            Scheduler.later(3,()->{
                if(!token.valid()||!held(p))return;
                Vec3 velocity=heading.scale(.90);
                p.setDeltaMovement(velocity.x,Math.max(p.getDeltaMovement().y,.07),velocity.z);p.hurtMarked=true;
            });
            Scheduler.later(8,()->sweep(p,token,heading,3.0,.22,BerserkerRules.RUPTURE,.9,true));
        }else{
            // Separate contact windows, eleven ticks apart: normal vanilla invulnerability is respected.
            Scheduler.later(8,()->sweep(p,token,heading,3.2,-.25,BerserkerRules.CYCLONE,.12,false));
            Scheduler.later(19,()->sweep(p,token,heading,3.2,-.25,BerserkerRules.CYCLONE,.85,true));
        }
    }
    private static void sweep(ServerPlayer p,CombatCast.Token token,Vec3 heading,double radius,double cone,float multiplier,double knock,boolean finisher){
        if(!token.valid()||!held(p))return;
        Vec3 center=p.position().add(0,.85,0);
        float damage=(float)p.getAttributeValue(Attributes.ATTACK_DAMAGE)*multiplier;
        int hits=0;
        for(LivingEntity target:CombatTargets.around(p,center,radius,true)){
            Vec3 delta=target.position().subtract(p.position());
            Vec3 dir=new Vec3(delta.x,0,delta.z).normalize();
            if(dir.lengthSqr()>0&&heading.dot(dir)<cone)continue;
            if(target.hurt(p.damageSources().playerAttack(p),damage)){
                target.knockback(knock,p.getX()-target.getX(),p.getZ()-target.getZ());
                if(++hits>=6)break;
            }
        }
        BerserkerFx.arc(p,finisher,false);
        BerserkerFx.impact(p.serverLevel(),center.add(heading.scale(1.7)),finisher);
        p.serverLevel().playSound(null,p.blockPosition(),SoundEvents.PLAYER_ATTACK_STRONG,SoundSource.PLAYERS,.8f,finisher?.67f:1.04f);
    }
    @SubscribeEvent(priority=EventPriority.NORMAL)
    public static void hurt(LivingHurtEvent event){
        if(event.getSource().getDirectEntity() instanceof ServerPlayer p&&vowed(p)&&CombatTargets.direct(p,event.getEntity()))
            event.setAmount(event.getAmount()*BerserkerRules.VOW_DAMAGE);
    }
    @SubscribeEvent(priority=EventPriority.LOWEST)
    public static void damage(LivingDamageEvent event){
        if(event.getAmount()<=0||!(event.getSource().getDirectEntity() instanceof ServerPlayer p)
            ||!held(p)||!CombatTargets.direct(p,event.getEntity()))return;
        LivingEntity target=event.getEntity();
        State s=STATES.computeIfAbsent(p,k->new State());long now=CombatCast.now(p);
        if(now>=s.nextReward){
            boolean expired=now>s.furyUntil;
            if(s.fury==0||expired)s.furyUntil=now+BerserkerRules.FURY_WINDOW;
            s.fury=BerserkerRules.nextFury(s.fury,expired);
            if(s.fury==BerserkerRules.FURY_HITS){
                s.fury=0;s.nextReward=now+BerserkerRules.FURY_RECOVERY;
                AstralEffects.wound(target);
                p.heal(BerserkerRules.FURY_HEAL);BerserkerGuard.restore(p,BerserkerRules.FURY_GUARD);
                BerserkerFx.ring(p,false);
            }
        }
        BerserkerFx.impact(p.serverLevel(),target.position().add(0,target.getBbHeight()*.6,0),false);
    }
    private static void armor(ServerPlayer p,boolean enabled){
        AttributeInstance a=p.getAttribute(Attributes.ARMOR);if(a==null)return;
        if(enabled){if(a.getModifier(VOW_ARMOR)==null)a.addTransientModifier(new AttributeModifier(VOW_ARMOR,"Berserker iron vow",4,AttributeModifier.Operation.ADDITION));}
        else if(a.getModifier(VOW_ARMOR)!=null)a.removeModifier(VOW_ARMOR);
    }
    @SubscribeEvent public static void playerTick(TickEvent.PlayerTickEvent event){
        if(event.phase!=TickEvent.Phase.END||!(event.player instanceof ServerPlayer p)||!STATES.containsKey(p))return;
        State s=STATES.get(p);
        if(!held(p)||!p.isAlive()){s.vowUntil=0;s.fury=0;}
        boolean active=vowed(p);
        armor(p,active);
        if(active && (s.vowUntil-CombatCast.now(p))%20==0)AstralSeal.IRON.aura(p,1.08);
    }
    @SubscribeEvent public static void logout(PlayerEvent.PlayerLoggedOutEvent event){
        if(event.getEntity() instanceof ServerPlayer p){armor(p,false);STATES.remove(p);}
    }
    private BerserkerSkills(){}
}
