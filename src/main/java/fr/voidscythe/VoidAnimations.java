package fr.voidscythe;

import net.minecraft.world.InteractionHand;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;
import yesman.epicfight.api.animation.AnimationManager;
import yesman.epicfight.api.animation.types.AttackAnimation;
import yesman.epicfight.api.animation.types.BasicAttackAnimation;
import yesman.epicfight.api.animation.types.DashAttackAnimation;
import yesman.epicfight.api.animation.types.MovementAnimation;
import yesman.epicfight.api.animation.types.StaticAnimation;
import yesman.epicfight.api.collider.MultiOBBCollider;
import yesman.epicfight.gameasset.Armatures;

/**
 * Epic Fight 20.15.5 animation registry for the Void Scythe.
 * The clips themselves are original VoidReaper keyframes generated under
 * assets/voidscythe/animmodels/animations.
 */
@Mod.EventBusSubscriber(modid = VoidMod.MOD_ID, bus = Mod.EventBusSubscriber.Bus.MOD)
public final class VoidAnimations {
    private VoidAnimations() {}

    @SubscribeEvent
    public static void registerAnimations(AnimationManager.AnimationRegistryEvent event) {
        event.newBuilder(VoidMod.MOD_ID, VoidAnimations::build);
    }

    private static void build(AnimationManager.AnimationBuilder builder) {
        builder.<BasicAttackAnimation>nextAccessor("biped/combat/void_scythe_auto_1",
                accessor -> attack(accessor, 0.30F, 0.50F, 0.72F));
        builder.<BasicAttackAnimation>nextAccessor("biped/combat/void_scythe_auto_2",
                accessor -> attack(accessor, 0.34F, 0.58F, 0.78F));
        builder.<BasicAttackAnimation>nextAccessor("biped/combat/void_scythe_auto_3",
                accessor -> attack(accessor, 0.40F, 0.68F, 0.88F));
        builder.<BasicAttackAnimation>nextAccessor("biped/combat/void_scythe_auto_4",
                accessor -> attack(accessor, 0.52F, 0.82F, 1.02F));
        builder.<BasicAttackAnimation>nextAccessor("biped/combat/void_scythe_finisher",
                accessor -> attack(accessor, 0.64F, 1.10F, 1.36F));
        builder.<DashAttackAnimation>nextAccessor("biped/combat/void_scythe_dash",
                accessor -> dash(accessor, 0.18F, 0.36F, 0.52F));

        builder.<StaticAnimation>nextAccessor("biped/living/void_scythe_idle",
                accessor -> new StaticAnimation(0.10F, true, accessor, Armatures.BIPED));
        builder.<MovementAnimation>nextAccessor("biped/living/void_scythe_walk",
                accessor -> new MovementAnimation(0.10F, true, accessor, Armatures.BIPED));
        builder.<MovementAnimation>nextAccessor("biped/living/void_scythe_run",
                accessor -> new MovementAnimation(0.10F, true, accessor, Armatures.BIPED));
    }

    private static BasicAttackAnimation attack(
            AnimationManager.AnimationAccessor<? extends BasicAttackAnimation> accessor,
            float contact, float recovery, float end) {
        return new BasicAttackAnimation(0.10F, accessor, Armatures.BIPED,
                phase(contact, recovery, end));
    }

    private static DashAttackAnimation dash(
            AnimationManager.AnimationAccessor<? extends DashAttackAnimation> accessor,
            float contact, float recovery, float end) {
        return new DashAttackAnimation(0.10F, accessor, Armatures.BIPED,
                phase(contact, recovery, end));
    }

    private static AttackAnimation.Phase phase(float contact, float recovery, float end) {
        return new AttackAnimation.Phase(
                0.0F,
                Math.min(0.08F, contact * 0.20F),
                Math.min(0.14F, contact * 0.45F),
                contact,
                recovery,
                end,
                InteractionHand.MAIN_HAND,
                Armatures.BIPED.get().searchJointByName("Tool_R"),
                new MultiOBBCollider(3, 0.30, 1.05, 0.75, 0.0, -0.55, -1.45)
        );
    }
}
