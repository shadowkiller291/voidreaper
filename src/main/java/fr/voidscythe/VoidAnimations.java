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
import yesman.epicfight.api.forgeevent.SkillBuildEvent;
import yesman.epicfight.api.animation.property.AnimationProperty.AttackPhaseProperty;
import yesman.epicfight.api.utils.math.ValueModifier;
import yesman.epicfight.skill.weaponinnate.SimpleWeaponInnateSkill;

/**
 * Epic Fight 20.15.5 animation registry for the Void Scythe.
 * The clips themselves are original VoidReaper keyframes generated under
 * assets/voidscythe/animmodels/animations.
 */
@Mod.EventBusSubscriber(modid = VoidMod.MOD_ID, bus = Mod.EventBusSubscriber.Bus.MOD)
public final class VoidAnimations {
    private static AnimationManager.AnimationAccessor<AttackAnimation> echo;

    @SubscribeEvent
    public static void registerSkill(SkillBuildEvent event) {
        event.createRegistryWorker(VoidMod.MOD_ID).build("void_echo", SimpleWeaponInnateSkill::new,
                SimpleWeaponInnateSkill.createSimpleWeaponInnateBuilder().setAnimations(echo))
                .newProperty()
                .addProperty(AttackPhaseProperty.DAMAGE_MODIFIER, ValueModifier.multiplier(0.85F));
    }

    private VoidAnimations() {}

    @SubscribeEvent
    public static void registerAnimations(AnimationManager.AnimationRegistryEvent event) {
        event.newBuilder(VoidMod.MOD_ID, VoidAnimations::build);
    }

    private static void build(AnimationManager.AnimationBuilder builder) {
        echo = builder.<AttackAnimation>nextAccessor("biped/combat/void_echo",
                accessor -> new AttackAnimation(0.12F, accessor, Armatures.BIPED,
                        phase(0.00F, 0.21F, 0.37F, 0.46F, 0.52F),
                        phase(0.52F, 0.76F, 0.92F, 0.98F, 1.04F),
                        phase(1.04F, 1.16F, 1.35F, 1.56F, 1.80F)));
        builder.<BasicAttackAnimation>nextAccessor("biped/combat/void_scythe_auto_1",
                accessor -> new BasicAttackAnimation(0.10F, accessor, Armatures.BIPED,
                        phase(0.00F, 0.18F, 0.34F, 0.46F, 0.72F)));
        builder.<BasicAttackAnimation>nextAccessor("biped/combat/void_scythe_auto_2",
                accessor -> new BasicAttackAnimation(0.10F, accessor, Armatures.BIPED,
                        phase(0.00F, 0.18F, 0.36F, 0.50F, 0.78F)));
        builder.<BasicAttackAnimation>nextAccessor("biped/combat/void_scythe_auto_3",
                accessor -> new BasicAttackAnimation(0.10F, accessor, Armatures.BIPED,
                        phase(0.00F, 0.42F, 0.58F, 0.62F, 0.88F)));
        builder.<BasicAttackAnimation>nextAccessor("biped/combat/void_scythe_auto_4",
                accessor -> new BasicAttackAnimation(0.10F, accessor, Armatures.BIPED,
                        phase(0.00F, 0.35F, 0.53F, 0.68F, 1.02F)));
        builder.<BasicAttackAnimation>nextAccessor("biped/combat/void_scythe_finisher",
                accessor -> new BasicAttackAnimation(0.10F, accessor, Armatures.BIPED,
                        phase(0.00F, 0.52F, 0.72F, 1.02F, 1.36F)));
        builder.<DashAttackAnimation>nextAccessor("biped/combat/void_scythe_dash",
                accessor -> new DashAttackAnimation(0.10F, accessor, Armatures.BIPED,
                        phase(0.00F, 0.10F, 0.26F, 0.36F, 0.52F)));

        builder.<StaticAnimation>nextAccessor("biped/living/void_scythe_idle",
                accessor -> new StaticAnimation(0.10F, true, accessor, Armatures.BIPED));
        builder.<MovementAnimation>nextAccessor("biped/living/void_scythe_walk",
                accessor -> new MovementAnimation(0.10F, true, accessor, Armatures.BIPED));
        builder.<MovementAnimation>nextAccessor("biped/living/void_scythe_run",
                accessor -> new MovementAnimation(0.10F, true, accessor, Armatures.BIPED));
    }

    private static AttackAnimation.Phase phase(float start, float windup, float contact,
                                               float recovery, float end) {
        return new AttackAnimation.Phase(
                start, start + 0.05F, windup, contact, recovery, end,
                InteractionHand.MAIN_HAND,
                Armatures.BIPED.get().searchJointByName("Tool_R"),
                new MultiOBBCollider(3, 0.30, 1.05, 0.75, 0.0, -0.55, -1.45)
        );
    }
}
