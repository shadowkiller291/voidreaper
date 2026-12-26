package fr.voidscythe;

import com.google.gson.JsonParser;
import com.mojang.logging.LogUtils;
import net.minecraft.world.item.ItemStack;
import net.minecraftforge.common.MinecraftForge;
import net.minecraftforge.event.server.ServerStartedEvent;
import net.minecraftforge.eventbus.api.Event;
import net.minecraftforge.eventbus.api.EventPriority;
import net.minecraftforge.eventbus.api.IEventBus;
import net.minecraftforge.fml.ModList;
import org.slf4j.Logger;

import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;
import java.util.List;
import java.util.Objects;
import java.util.function.Function;
import java.util.function.Consumer;

/** Optional Epic Fight 20.15 / EDP 2.5 integration, without bundling either mod. */
final class EchoDuVide {
    private static final Logger LOG = LogUtils.getLogger();
    private static final String NAME = "echo_du_vide";
    private static final String ID = VoidMod.MOD_ID + ":" + NAME;
    private static final String EF = "yesman.epicfight.";
    private static final String EDP = "sleys.efedp.forge.system.skills.weapon.innate.";
    private static final String SOURCE = "/data_driven/voidscythe/innate_skill_builder/"
            + "sequential_innate_skill/echo_du_vide.json";

    private EchoDuVide() {}

    static void install(IEventBus bus) {
        if (!ModList.get().isLoaded("epicfight")) return;
        MinecraftForge.EVENT_BUS.addListener(EchoDuVide::checkBinding);
        if (!ModList.get().isLoaded("epicfight_edp") || !ModList.get().isLoaded("wom")) {
            LOG.warn("{} requires EDP and WoM for the three-stage sequence", ID);
            return;
        }
        try {
            var animations = Class.forName(EF + "api.animation.AnimationManager$AnimationRegistryEvent").asSubclass(Event.class);
            bus.addListener(EventPriority.NORMAL, false, animations, EchoDuVide::registerAnimations);
            var event = Class.forName(EF + "api.forgeevent.SkillBuildEvent").asSubclass(Event.class);
            bus.addListener(EventPriority.LOWEST, false, event, EchoDuVide::registerIfMissing);
        } catch (ReflectiveOperationException | LinkageError ex) {
            LOG.error("Cannot listen for Epic Fight skill registration", ex);
        }
    }

    // New AttackAnimation instances load only the source motion asset, never WoM callbacks.
    private static void registerAnimations(Event event) {
        try {
            Consumer<Object> task = builder -> {
                try {
                    addMotion(builder, "echo_sweep", "antitheus_agression", 0.18f, 0.30f, 0.65f, 1.65f);
                    addMotion(builder, "echo_flash", "agony_clawstrike", 0.10f, 0.20f, 0.48f, 1.45f);
                    addMotion(builder, "echo_requiem", "antitheus_guillotine", 0.22f, 0.42f, 0.80f, 1.75f);
                } catch (ReflectiveOperationException ex) {
                    throw new IllegalStateException("Cannot construct isolated Echo animations", ex);
                }
            };
            event.getClass().getMethod("newBuilder", String.class, Consumer.class)
                    .invoke(event, VoidMod.MOD_ID, task);
        } catch (ReflectiveOperationException ex) {
            throw new IllegalStateException("Cannot register Echo animations", ex);
        }
    }

    private static void addMotion(Object builder, String name, String source,
                                  float antic, float pre, float contact, float recovery)
            throws ReflectiveOperationException {
        var accessorType = Class.forName(EF + "api.animation.AnimationManager$AnimationAccessor");
        var assetType = Class.forName(EF + "api.asset.AssetAccessor");
        var jointType = Class.forName(EF + "api.animation.Joint");
        var colliderType = Class.forName(EF + "api.collider.Collider");
        var attackType = Class.forName(EF + "api.animation.types.AttackAnimation");
        var armature = Class.forName(EF + "gameasset.Armatures").getField("BIPED").get(null);
        var constructor = attackType.getConstructor(float.class, float.class, float.class,
                float.class, float.class, colliderType, jointType, accessorType, assetType);
        Function<Object, Object> factory = accessor -> {
            try {
                Object rig = assetType.getMethod("get").invoke(armature);
                Object joint = rig.getClass().getField("toolR").get(rig);
                Object attack = constructor.newInstance(0.10f, antic, pre, contact, recovery,
                        null, joint, accessor, armature);
                attackType.getMethod("setResourceLocation", String.class, String.class)
                        .invoke(attack, "wom", "biped/combat/" + source);
                return attack;
            } catch (ReflectiveOperationException ex) {
                throw new IllegalStateException("Cannot create " + name, ex);
            }
        };
        builder.getClass().getMethod("nextAccessor", String.class, Function.class)
                .invoke(builder, "biped/skill/" + name, factory);
    }

    private static void registerIfMissing(Event event) {
        try (var reader = new InputStreamReader(Objects.requireNonNull(
                EchoDuVide.class.getResourceAsStream(SOURCE), SOURCE), StandardCharsets.UTF_8)) {
            var registryName = Class.forName(EF + "skill.Skill").getMethod("getRegistryName");
            for (Object skill : (List<?>) event.getClass().getMethod("getAllSkills").invoke(event)) {
                if (ID.equals(String.valueOf(registryName.invoke(skill)))) {
                    LOG.info("{} already registered by EDP", ID);
                    return;
                }
            }

            // Use the same sequence even if the EDP in-jar scanner skipped our namespace.
            var sequence = JsonParser.parseReader(reader).getAsJsonObject().getAsJsonArray("sequential_list");
            if (sequence.size() != 3) throw new IllegalStateException("Expected three Echo attacks");
            var manager = Class.forName(EF + "api.animation.AnimationManager");
            var byKey = manager.getMethod("byKey", String.class);
            var value = Class.forName(EDP + "values.AnimationSkillValues");
            var entry = value.getConstructor(Class.forName(manager.getName() + "$AnimationAccessor"), List.class);
            var type = Class.forName(EDP + "wrapper.sequential.WSequentialInnateSkill");
            var builder = type.getMethod("createSequentialBuilder").invoke(null);
            var builderType = builder.getClass();
            builderType.getMethod("setTooltipArray", List.class).invoke(builder, List.of());
            var append = builderType.getMethod("putAnimationData", value);
            for (var stage : sequence) {
                String key = stage.getAsJsonObject().get("animation").getAsString();
                Object animation = Objects.requireNonNull(byKey.invoke(null, key), "Missing animation " + key);
                append.invoke(builder, entry.newInstance(animation, List.of()));
            }

            var constructor = type.getConstructor(builderType);
            Function<Object, Object> factory = b -> {
                try {
                    return constructor.newInstance(b);
                } catch (ReflectiveOperationException ex) {
                    throw new IllegalStateException(ex);
                }
            };
            var worker = event.getClass().getMethod("createRegistryWorker", String.class)
                    .invoke(event, VoidMod.MOD_ID);
            worker.getClass().getMethod("build", String.class, Function.class, Class.forName(EF + "skill.SkillBuilder"))
                    .invoke(worker, NAME, factory, builder);
            LOG.info("Registered {} with three isolated attacks via SkillBuildEvent", ID);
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
