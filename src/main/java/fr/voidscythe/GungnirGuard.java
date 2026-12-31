package fr.voidscythe;

import com.mojang.logging.LogUtils;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.tags.DamageTypeTags;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.phys.Vec3;
import net.minecraftforge.event.entity.living.LivingAttackEvent;
import net.minecraftforge.eventbus.api.EventPriority;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;
import net.minecraft.network.FriendlyByteBuf;
import io.netty.buffer.Unpooled;
import java.lang.reflect.Method;
import java.util.WeakHashMap;

/** One server-side riposte path for both the vanilla use action and Epic Fight's guard skill. */
@Mod.EventBusSubscriber(modid=VoidMod.MOD_ID)
public final class GungnirGuard {
    private static final String EF="yesman.epicfight.";
    private static final WeakHashMap<ServerPlayer,Long> NEXT=new WeakHashMap<>();
    private record NativeBlock(Object patch,Object skill,Object container,long tick,boolean successful){}
    private static final WeakHashMap<ServerPlayer,NativeBlock> BLOCKS=new WeakHashMap<>();
    private static final int WINDOW=7, RECOVERY=16;
    private static boolean warned;
    private GungnirGuard(){}
    private static final class Api {
        final Class<?> player=Class.forName(EF+"world.capabilities.entitypatch.player.PlayerPatch");
        final Class<?> server=Class.forName(EF+"world.capabilities.entitypatch.player.ServerPlayerPatch");
        final Class<?> guard=Class.forName(EF+"skill.guard.GuardSkill");
        final Class<?> container=Class.forName(EF+"skill.SkillContainer");
        final Class<?> attack=Class.forName(EF+"world.entity.eventlistener.TakeDamageEvent$Attack");
        final Method original=Class.forName(EF+"world.capabilities.entitypatch.EntityPatch").getMethod("getOriginal");
        final Method patch=Class.forName(EF+"world.capabilities.EpicFightCapabilities").getMethod("getEntityPatch",Entity.class,Class.class);
        final Method holding=player.getMethod("getHoldingSkill");
        final Method start=player.getMethod("getLastChargingTick");
        final Method active=container.getMethod("isActivated");
        final Method cancel=guard.getMethod("cancelOnServer",container,FriendlyByteBuf.class);
        final Method source=attack.getMethod("getDamageSource");
        final Method damage=attack.getMethod("getDamage");
        Api() throws ReflectiveOperationException{}
    }
    private static Api api;
    private static Api api() throws ReflectiveOperationException{if(api==null)api=new Api();return api;}
    private static void warn(Throwable ex){if(!warned){warned=true;LogUtils.getLogger().warn("Gungnir native guard bridge unavailable",ex);}}
    private static boolean nativeActive(ServerPlayer p){
        try{
            Api a=api();Object patch=a.patch.invoke(null,p,a.server);
            return patch!=null&&a.guard.isInstance(a.holding.invoke(patch));
        }catch(ReflectiveOperationException|RuntimeException|LinkageError ex){warn(ex);return false;}
    }
    /** Called at the native guard-impact motion selection, before the stock reaction plays. */
    public static void nativeMotion(Object skill,Object container,Object patch,Object blockType){
        try{
            Api a=api();
            if(!(a.original.invoke(patch) instanceof ServerPlayer p)||!GungnirSkills.held(p))return;
            String name=blockType instanceof Enum<?> type?type.name():"";
            boolean success=name.equals("GUARD")||name.equals("ADVANCED_GUARD");
            BLOCKS.put(p,new NativeBlock(patch,skill,container,CombatCast.now(p),success));
        }catch(ReflectiveOperationException|RuntimeException|LinkageError ex){warn(ex);}
    }
    /** Native dealEvent runs after stamina, blockability, facing and guard-break checks. */
    public static void nativeParry(Object skill,Object patch,Object event){
        try{
            Api a=api();
            if(!(a.original.invoke(patch) instanceof ServerPlayer p)||!GungnirSkills.held(p))return;
            NativeBlock b=BLOCKS.remove(p);
            if(b==null||!b.successful()||b.patch()!=patch||b.skill()!=skill||b.tick()!=CombatCast.now(p))return;
            if(a.holding.invoke(patch)!=skill||!(boolean)a.active.invoke(b.container()))return;
            int age=p.tickCount-(int)a.start.invoke(patch);
            if(age<0||age>WINDOW)return;
            attempt(p,(DamageSource)a.source.invoke(event),((Number)a.damage.invoke(event)).floatValue(),b);
        }catch(ReflectiveOperationException|RuntimeException|LinkageError ex){warn(ex);}
    }
    @SubscribeEvent(priority=EventPriority.HIGH)
    public static void onParry(LivingAttackEvent e){
        if(!(e.getEntity() instanceof ServerPlayer p)||!GungnirSkills.held(p)
            ||!p.isUsingItem()||p.getUsedItemHand()!=InteractionHand.MAIN_HAND
            ||!(p.getUseItem().getItem() instanceof GungnirItem)
            ||p.getTicksUsingItem()>WINDOW||nativeActive(p))return;
        attempt(p,e.getSource(),e.getAmount(),null);
    }
    private static void attempt(ServerPlayer p,DamageSource source,float amount,NativeBlock nativeBlock){
        if(amount<=0||source.is(DamageTypeTags.BYPASSES_SHIELD)
            ||!(source.getDirectEntity() instanceof LivingEntity attacker)
            ||source.getEntity()!=attacker||!CombatTargets.direct(p,attacker)
            ||p.distanceToSqr(attacker)>16||!p.hasLineOfSight(attacker))return;
        Vec3 look=p.getLookAngle(),delta=attacker.position().subtract(p.position());
        Vec3 facing=new Vec3(look.x,0,look.z).normalize(),toward=new Vec3(delta.x,0,delta.z).normalize();
        if(facing.dot(toward)<.35||CombatCast.busy(p))return;
        long tick=CombatCast.now(p);
        if(tick<NEXT.getOrDefault(p,Long.MIN_VALUE))return;
        CombatCast.Token token=CombatCast.capture(p);
        if(token==null)return;
        NEXT.put(p,tick+RECOVERY);
        Scheduler.later(1,()->{
            if(!token.valid()||!GungnirSkills.held(p)||CombatCast.busy(p)
                ||!attacker.isAlive()||attacker.level()!=p.level()
                ||!CombatTargets.direct(p,attacker))return;
            if(nativeBlock!=null){
                // Cancel the exact native guard using its normal synchronized cancellation.
                // Do not cancel a different skill if the player changed actions in the interim.
                try{
                    Api a=api();Object current=a.holding.invoke(nativeBlock.patch());
                    if(current!=null&&current!=nativeBlock.skill())return;
                    if(current==nativeBlock.skill()&&(boolean)a.active.invoke(nativeBlock.container())){
                        FriendlyByteBuf buf=new FriendlyByteBuf(Unpooled.buffer(0));
                        try{a.cancel.invoke(nativeBlock.skill(),nativeBlock.container(),buf);}
                        finally{buf.release();}
                    }
                }catch(ReflectiveOperationException|RuntimeException|LinkageError ex){warn(ex);return;}
            }
            p.stopUsingItem();
            if(!EchoDuVide.playTechnique(p,"gungnir_counter"))return;
            CombatCast.start(p,RECOVERY);
            Vec3 at=p.position().add(0,1.3,0).add(p.getLookAngle().scale(.75));
            GungnirFx.sparks(p.serverLevel(),at,6,.2);
        });
    }
}
