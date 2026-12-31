package fr.voidscythe;

import net.minecraft.server.level.ServerPlayer;
import net.minecraft.tags.DamageTypeTags;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.phys.Vec3;
import net.minecraftforge.event.entity.living.LivingAttackEvent;
import net.minecraftforge.eventbus.api.EventPriority;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;
import java.util.WeakHashMap;

/** Timed Gungnir-only riposte. The existing guard reduction remains authoritative. */
@Mod.EventBusSubscriber(modid=VoidMod.MOD_ID)
public final class GungnirGuard {
    private static final WeakHashMap<ServerPlayer,Long> NEXT=new WeakHashMap<>();
    private static final int WINDOW=7, RECOVERY=16;
    private GungnirGuard(){}

    @SubscribeEvent(priority=EventPriority.HIGH)
    public static void onParry(LivingAttackEvent e){
        if(!(e.getEntity() instanceof ServerPlayer p)||!GungnirSkills.held(p)
            ||!p.isUsingItem() || p.getUsedItemHand()!=InteractionHand.MAIN_HAND
            ||!(p.getUseItem().getItem() instanceof GungnirItem)
            ||p.getTicksUsingItem()>WINDOW || e.getAmount()<=0
            ||e.getSource().is(DamageTypeTags.BYPASSES_SHIELD)
            ||!(e.getSource().getDirectEntity() instanceof LivingEntity attacker)
            ||e.getSource().getEntity()!=attacker || !CombatTargets.direct(p,attacker)
            ||p.distanceToSqr(attacker)>16 || !p.hasLineOfSight(attacker))return;
        // Front-facing melee only. Steep look angles cannot turn a rear hit into a parry.
        Vec3 look=p.getLookAngle(),delta=attacker.position().subtract(p.position());
        Vec3 facing=new Vec3(look.x,0,look.z).normalize(),toward=new Vec3(delta.x,0,delta.z).normalize();
        if(facing.dot(toward)<.35 || CombatCast.busy(p))return;
        long tick=CombatCast.now(p);
        if(tick<NEXT.getOrDefault(p,Long.MIN_VALUE))return;
        CombatCast.Token token=CombatCast.capture(p);
        if(token==null)return;
        NEXT.put(p,tick+RECOVERY);
        // Let the original hit and normal guard reduction resolve before starting the riposte.
        // Thus not even a perfect counter changes the existing defensive damage formula.
        Scheduler.later(1,()->{
            if(!token.valid()||!GungnirSkills.held(p)||CombatCast.busy(p))return;
            if(!attacker.isAlive()||attacker.level()!=p.level())return;
            if(!EchoDuVide.playTechnique(p,"gungnir_counter"))return;
            CombatCast.start(p,RECOVERY);
            p.stopUsingItem();
            Vec3 at=p.position().add(0,1.3,0).add(p.getLookAngle().scale(.75));
            GungnirFx.sparks(p.serverLevel(),at,6,.2);
        });
    }
}
