package fr.voidscythe;

import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.TamableAnimal;
import net.minecraft.world.entity.monster.Enemy;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import net.minecraftforge.event.entity.living.LivingAttackEvent;
import net.minecraftforge.eventbus.api.EventPriority;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;
import java.util.Comparator;
import java.util.List;

@Mod.EventBusSubscriber(modid=VoidMod.MOD_ID)
public final class CombatTargets {
    private CombatTargets() {}

    static boolean direct(ServerPlayer owner, LivingEntity target) {
        Player other=target instanceof Player p ? p : null;
        boolean pvp=other!=null && owner.getServer()!=null && owner.getServer().isPvpAllowed()
                && owner.canHarmPlayer(other);
        return CombatPolicy.direct(owner==target, target.isAlive(), owner.isAlliedTo(target)||target.isAlliedTo(owner),
                target instanceof TamableAnimal pet && pet.isOwnedBy(owner),
                other!=null,pvp,other!=null && other.isSpectator());
    }

    static boolean area(ServerPlayer owner, LivingEntity target) {
        return CombatPolicy.area(direct(owner,target), target instanceof Player,
                target instanceof Enemy, target.getLastHurtByMob()==owner || owner.getLastHurtByMob()==target);
    }

    static double distanceSquared(LivingEntity target, Vec3 point) {
        AABB box=target.getBoundingBox();
        double x=Math.max(box.minX,Math.min(box.maxX,point.x))-point.x;
        double y=Math.max(box.minY,Math.min(box.maxY,point.y))-point.y;
        double z=Math.max(box.minZ,Math.min(box.maxZ,point.z))-point.z;
        return x*x+y*y+z*z;
    }

    static List<LivingEntity> around(ServerPlayer owner, Vec3 center, double radius, boolean visible) {
        AABB box=new AABB(center.x-radius,center.y-radius,center.z-radius,center.x+radius,center.y+radius,center.z+radius);
        // Behind-wall damage is never implicit, even for an effect centered away from the caster.
        List<LivingEntity> targets=owner.serverLevel().getEntitiesOfClass(LivingEntity.class,box,
                x->area(owner,x) && distanceSquared(x,center)<=radius*radius && (!visible || owner.hasLineOfSight(x)));
        targets.sort(Comparator.comparingDouble(x->distanceSquared(x,center)));
        return targets;
    }

    // Applies to the native melee pipeline too, including shared Epic Fight/WoM attacks.
    // Other weapons and indirect damage sources are untouched. Explicit neutral-mob attacks remain possible.
    @SubscribeEvent(priority=EventPriority.HIGHEST)
    public static void protectAllies(LivingAttackEvent event) {
        if(!(event.getSource().getDirectEntity() instanceof ServerPlayer owner))return;
        var item=owner.getMainHandItem().getItem();
        if(!(item instanceof VoidScytheItem) && !(item instanceof GungnirItem) && !(item instanceof BerserkerItem) && !(item instanceof KatanaItem))return;
        if(!direct(owner,event.getEntity()))event.setCanceled(true);
    }
}
