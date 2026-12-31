package fr.voidscythe;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.tags.DamageTypeTags;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.phys.Vec3;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraftforge.event.TickEvent;
import net.minecraftforge.event.entity.living.LivingAttackEvent;
import net.minecraftforge.event.entity.living.LivingHurtEvent;
import net.minecraftforge.event.entity.player.PlayerEvent;
import net.minecraftforge.eventbus.api.EventPriority;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;
import java.util.WeakHashMap;
import java.lang.reflect.Method;

/** Axe-specific guard, independent of Epic Fight's learnable Guard skill.
 * A short perfect-parry window, directional partial block, and real server riposte.
 * No global immunity. Packets expire, costs are server-side, delayed hits are epoch-bound. */
@Mod.EventBusSubscriber(modid=VoidMod.MOD_ID)
public final class BerserkerGuard {
    private static final int LEASE=BerserkerGuardRules.LEASE, RECOVERY=BerserkerGuardRules.RECOVERY, MAX_GUARD=BerserkerGuardRules.MAX_GUARD;
    private static final WeakHashMap<ServerPlayer,State> STATES=new WeakHashMap<>();
    private static final class State {
        long armed,expires,nextCounter,nextPose,nextStart;
        boolean down,needsRelease; int stamina=MAX_GUARD;
        CombatCast.Token token;
    }
    private static Method original;
    public static boolean usesCustomGuard(Object patch){
        try{
            if(original==null)original=Class.forName("yesman.epicfight.world.capabilities.entitypatch.EntityPatch").getMethod("getOriginal");
            return original.invoke(patch) instanceof Player p&&p.getMainHandItem().getItem() instanceof BerserkerItem;
        }catch(ReflectiveOperationException|RuntimeException|LinkageError ex){return false;}
    }
    static int stamina(ServerPlayer p){State s=STATES.get(p);return s==null?MAX_GUARD:s.stamina;}
    static void restore(ServerPlayer p,int amount){State s=STATES.get(p);if(s!=null)s.stamina=Math.min(MAX_GUARD,s.stamina+Math.max(0,amount));}
    static boolean blocking(ServerPlayer p){
        State s=STATES.get(p);return s!=null&&s.down&&p.isAlive()&&BerserkerSkills.held(p)&&s.token!=null&&s.token.valid()&&CombatCast.now(p)<=s.expires&&s.stamina>=18&&!CombatCast.busy(p);
    }
    static void input(ServerPlayer p,boolean down){
        State s=STATES.get(p);long now=CombatCast.now(p);
        if(!down){if(s!=null){s.down=false;s.needsRelease=false;s.nextStart=Math.max(s.nextStart,now+4);}return;}
        if(!BerserkerSkills.held(p)||!p.isAlive()||p.isSpectator()||CombatCast.busy(p))return;
        if(s==null){s=new State();STATES.put(p,s);}
        if(s.needsRelease)return;
        if(!s.down||s.token==null||!s.token.valid()||now>s.expires){
            if(now<s.nextStart||s.stamina<18)return;
            s.down=true;s.armed=now;s.token=CombatCast.capture(p);s.nextPose=now;
        }
        s.expires=now+LEASE;
    }
    private static boolean frontal(ServerPlayer p,DamageSource source){
        if(source.is(DamageTypeTags.BYPASSES_SHIELD)||source.getEntity()==null||source.getSourcePosition()==null)return false;
        Vec3 v=source.getSourcePosition().subtract(p.position()),look=p.getLookAngle();
        return BerserkerGuardRules.facing(new Vec3(v.x,0,v.z).normalize().dot(new Vec3(look.x,0,look.z).normalize()));
    }
    @SubscribeEvent(priority=EventPriority.HIGHEST)
    public static void parry(LivingAttackEvent e){
        if(!(e.getEntity() instanceof ServerPlayer p)||!blocking(p)||e.getAmount()<=0||!frontal(p,e.getSource()))return;
        State s=STATES.get(p);long now=CombatCast.now(p);
        if(!BerserkerGuardRules.perfect(now-s.armed)||now<s.nextCounter||!(e.getSource().getDirectEntity() instanceof LivingEntity attacker)
            ||e.getSource().getEntity()!=attacker||!CombatTargets.direct(p,attacker)||p.distanceToSqr(attacker)>16||!p.hasLineOfSight(attacker))return;
        CombatCast.Token token=CombatCast.start(p,RECOVERY);if(token==null)return;
        e.setCanceled(true);s.stamina=BerserkerGuardRules.spend(s.stamina,BerserkerGuardRules.PARRY_COST);s.down=false;s.needsRelease=true;s.nextStart=now+RECOVERY;s.nextCounter=now+RECOVERY;
        p.stopUsingItem();EchoDuVide.playTechnique(p,"berserker_counter");
        BerserkerFx.ring(p,false);p.serverLevel().playSound(null,p.blockPosition(),SoundEvents.SHIELD_BLOCK,SoundSource.PLAYERS,.9f,.8f);
        Scheduler.later(7,()->{
            if(!token.valid()||!BerserkerSkills.held(p)||!attacker.isAlive()||attacker.level()!=p.level()
                ||!CombatTargets.direct(p,attacker)||p.distanceToSqr(attacker)>16||!p.hasLineOfSight(attacker))return;
            float dmg=(float)p.getAttributeValue(Attributes.ATTACK_DAMAGE)*BerserkerGuardRules.COUNTER_DAMAGE;
            if(attacker.hurt(p.damageSources().playerAttack(p),dmg))attacker.knockback(.75,p.getX()-attacker.getX(),p.getZ()-attacker.getZ());
            BerserkerFx.arc(p,true,false);BerserkerFx.impact(p.serverLevel(),attacker.position().add(0,attacker.getBbHeight()*.6,0),true);
        });
    }
    @SubscribeEvent(priority=EventPriority.HIGH)
    public static void guard(LivingHurtEvent e){
        if(!(e.getEntity() instanceof ServerPlayer p)||!blocking(p)||e.getAmount()<=0||!frontal(p,e.getSource()))return;
        State s=STATES.get(p);s.stamina=BerserkerGuardRules.spend(s.stamina,BerserkerGuardRules.BLOCK_COST);e.setAmount(e.getAmount()*BerserkerGuardRules.BLOCK_DAMAGE);
        BerserkerFx.impact(p.serverLevel(),p.position().add(0,1.2,0).add(p.getLookAngle().scale(.6)),false);
        if(s.stamina<18){s.down=false;s.needsRelease=true;s.nextStart=CombatCast.now(p)+20;}
    }
    @SubscribeEvent public static void tick(TickEvent.PlayerTickEvent e){
        if(e.phase!=TickEvent.Phase.END||!(e.player instanceof ServerPlayer p))return;
        State s=STATES.get(p);if(s==null)return;long now=CombatCast.now(p);
        if(!blocking(p)){s.down=false;s.stamina=Math.min(MAX_GUARD,s.stamina+3);return;}
        if(now>=s.nextPose){
            // Repeat only a short brace during the held input; release can never leave an endless animation.
            EchoDuVide.playTechnique(p,"berserker_guard_hold");s.nextPose=now+10;
        }
    }
    @SubscribeEvent public static void logout(PlayerEvent.PlayerLoggedOutEvent e){
        if(e.getEntity() instanceof ServerPlayer p)STATES.remove(p);
    }
    private BerserkerGuard(){}
}
