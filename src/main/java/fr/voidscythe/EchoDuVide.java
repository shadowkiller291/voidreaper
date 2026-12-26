package fr.voidscythe;

import com.mojang.logging.LogUtils;
import net.minecraft.world.item.ItemStack;
import net.minecraftforge.common.MinecraftForge;
import net.minecraftforge.event.server.ServerStartedEvent;
import net.minecraftforge.eventbus.api.Event;
import net.minecraftforge.eventbus.api.EventPriority;
import net.minecraftforge.eventbus.api.IEventBus;
import net.minecraftforge.fml.ModList;
import org.slf4j.Logger;

import java.lang.reflect.Array;
import java.util.Objects;
import java.util.function.Function;
import java.util.function.Consumer;

/** Optional Epic Fight 20.15 integration. */
final class EchoDuVide {
    private static final Logger LOG = LogUtils.getLogger();
    private static final String NAME = "echo_du_vide";
    private static final String ID = VoidMod.MOD_ID + ":" + NAME;
    private static final String EF = "yesman.epicfight.";
    // EDP already registers the living poses under voidscythe. Epic Fight permits
    // only one builder per namespace, even for disjoint animation paths.
    private static final String ANIMATION_NAMESPACE = VoidMod.MOD_ID + "_echo";
    private static final String MOTION = "biped/skill/" + NAME;

    private EchoDuVide() {}

    static void install(IEventBus bus) {
        if (!ModList.get().isLoaded("epicfight")) return;
        MinecraftForge.EVENT_BUS.addListener(EchoDuVide::checkBinding);
        try {
            var animations = Class.forName(EF + "api.animation.AnimationManager$AnimationRegistryEvent").asSubclass(Event.class);
            bus.addListener(EventPriority.NORMAL, false, animations, EchoDuVide::registerAnimations);
            var event = Class.forName(EF + "api.forgeevent.SkillBuildEvent").asSubclass(Event.class);
            bus.addListener(EventPriority.LOWEST, false, event, EchoDuVide::registerSkill);
        } catch (ReflectiveOperationException | LinkageError ex) {
            LOG.error("Cannot listen for Epic Fight skill registration", ex);
        }
    }

    private static void registerAnimations(Event event) {
        try {
            Consumer<Object> task = builder -> {
                try {
                    addMotion(builder);
                } catch (ReflectiveOperationException ex) {
                    throw new IllegalStateException("Cannot construct isolated Echo animations", ex);
                }
            };
            event.getClass().getMethod("newBuilder", String.class, Consumer.class)
                    .invoke(event, ANIMATION_NAMESPACE, task);
        } catch (ReflectiveOperationException ex) {
            throw new IllegalStateException("Cannot register Echo animations", ex);
        }
    }

    private static void addMotion(Object builder)
            throws ReflectiveOperationException {
        var accessorType = Class.forName(EF + "api.animation.AnimationManager$AnimationAccessor");
        var assetType = Class.forName(EF + "api.asset.AssetAccessor");
        var jointType = Class.forName(EF + "api.animation.Joint");
        var colliderType = Class.forName(EF + "api.collider.Collider");
        var attackType = Class.forName(EF + "api.animation.types.AttackAnimation");
        var armature = Class.forName(EF + "gameasset.Armatures").getField("BIPED").get(null);
        var phase = Class.forName(attackType.getName() + "$Phase");
        var createPhase = phase.getConstructor(float.class, float.class, float.class,
                float.class, float.class, float.class, jointType, colliderType);
        var constructor = attackType.getConstructor(float.class, accessorType, assetType, phase.arrayType());
        Function<Object, Object> factory = accessor -> {
            try {
                Object rig = assetType.getMethod("get").invoke(armature);
                Object joint = rig.getClass().getField("toolR").get(rig);
                Object phases = Array.newInstance(phase, 3);
                // Absolute seconds: start, anticipation, hit start/end, recovery, phase end.
                // Null collider selects the equipped scythe's collider.
                Array.set(phases, 0, createPhase.newInstance(0f, .14f, .21f, .42f, .48f, .50f, joint, null));
                Array.set(phases, 1, createPhase.newInstance(.50f, .56f, .60f, .81f, .88f, .90f, joint, null));
                Array.set(phases, 2, createPhase.newInstance(.90f, 1.14f, 1.24f, 1.48f, 1.94f, Float.MAX_VALUE, joint, null));
                Object attack = constructor.newInstance(.08f, accessor, armature, phases);
                attackType.getMethod("setResourceLocation", String.class, String.class)
                        .invoke(attack, VoidMod.MOD_ID, MOTION);
                // Keep all three contact windows independent of attack-speed bonuses.
                var property = Class.forName(EF + "api.animation.property.AnimationProperty");
                Object speed = Class.forName(property.getName() + "$AttackAnimationProperty")
                        .getField("ATTACK_SPEED_FACTOR").get(null);
                attackType.getMethod("addPropertyUnsafe", property, Object.class).invoke(attack, speed, 0f);
                return attack;
            } catch (ReflectiveOperationException ex) {
                throw new IllegalStateException("Cannot create " + MOTION, ex);
            }
        };
        builder.getClass().getMethod("nextAccessor", String.class, Function.class)
                .invoke(builder, MOTION, factory);
    }

    private static void registerSkill(Event event) {
        try {
            var manager = Class.forName(EF + "api.animation.AnimationManager");
            var accessor = Class.forName(manager.getName() + "$AnimationAccessor");
            Object animation = Objects.requireNonNull(manager.getMethod("byKey", String.class)
                    .invoke(null, ANIMATION_NAMESPACE + ":" + MOTION), MOTION);
            var type = Class.forName(EF + "skill.weaponinnate.SimpleWeaponInnateSkill");
            var builder = type.getMethod("createSimpleWeaponInnateBuilder").invoke(null);
            var builderType = builder.getClass();
            builderType.getMethod("setAnimations", accessor).invoke(builder, animation);
            var constructor = type.getConstructor(builderType);
            Function<Object, Object> factory = b -> {
                try {
                    // Epic Fight reads properties[0] for the tooltip and every phase.
                    return type.getMethod("newProperty").invoke(constructor.newInstance(b));
                } catch (ReflectiveOperationException ex) {
                    throw new IllegalStateException(ex);
                }
            };
            var worker = event.getClass().getMethod("createRegistryWorker", String.class)
                    .invoke(event, VoidMod.MOD_ID);
            worker.getClass().getMethod("build", String.class, Function.class, Class.forName(EF + "skill.SkillBuilder"))
                    .invoke(worker, NAME, factory, builder);
            LOG.info("Registered {} with one three-phase attack via SkillBuildEvent", ID);
        } catch (Exception | LinkageError ex) {
            LOG.error("Could not register the three stages of {}", ID, ex);
        }
    }

    // The scythe has an unconditional two_hand style. No player is needed for this lookup.
    private static void checkBinding(ServerStartedEvent event) {
        try {
            var stack = new ItemStack(VoidMod.VOID_SCYTHE.get());
            Object expected = Class.forName(EF + "api.data.reloader.SkillManager")
                    .getMethod("getSkill", String.class).invoke(null, ID);
            Object capability = Class.forName(EF + "world.capabilities.EpicFightCapabilities")
                    .getMethod("getItemStackCapability", ItemStack.class).invoke(null, stack);
            Object actual = Class.forName(EF + "world.capabilities.item.CapabilityItem")
                    .getMethod("getInnateSkill", Class.forName(EF + "world.capabilities.entitypatch.player.PlayerPatch"),
                            ItemStack.class).invoke(capability, null, stack);
            if (expected == null || actual != expected) {
                LOG.error("{} binding failed: registered={}, capability={}, equipped={}", ID, expected, capability, actual);
            } else {
                LOG.info("{} bound to void_scythe using {}", ID, actual.getClass().getName());
            }
        } catch (ReflectiveOperationException | RuntimeException | LinkageError ex) {
            LOG.error("Could not verify {} on void_scythe", ID, ex);
        }
    }
}
