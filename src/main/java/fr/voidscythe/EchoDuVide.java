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
    private static final String ANIMATION_NAMESPACE = VoidMod.MOD_ID;
    private static final String COUNTER = "biped/skill/void_counter";
    private static final String MOTION = "biped/skill/echo_agony";

    private static final java.util.WeakHashMap<net.minecraft.server.level.ServerPlayer, Long> IMPACTS = new java.util.WeakHashMap<>();
    private EchoDuVide() {}

    static void install(IEventBus bus) {
        if (!ModList.get().isLoaded("epicfight")) return;
        MinecraftForge.EVENT_BUS.addListener(EchoDuVide::checkBinding);
        MinecraftForge.EVENT_BUS.addListener(EchoFinisher::tick);
        MinecraftForge.EVENT_BUS.addListener(EchoDuVide::onEchoHit);
        MinecraftForge.EVENT_BUS.addListener(EventPriority.HIGHEST, false,
                net.minecraftforge.event.entity.living.LivingAttackEvent.class, EchoDuVide::counter);
        try {
            var animations = Class.forName(EF + "api.animation.AnimationManager$AnimationRegistryEvent").asSubclass(Event.class);
            bus.addListener(EventPriority.NORMAL, false, animations, EchoDuVide::registerAnimations);
            var event = Class.forName(EF + "api.forgeevent.SkillBuildEvent").asSubclass(Event.class);
            bus.addListener(EventPriority.LOWEST, false, event, EchoDuVide::registerSkill);
        } catch (ReflectiveOperationException | LinkageError ex) {
            LOG.error("Cannot listen for Epic Fight skill registration", ex);
        }
    }

    // Only enemies struck by Echo are drawn into the following slash.
    private static void onEchoHit(net.minecraftforge.event.entity.living.LivingDamageEvent event) {
        if (!(event.getSource().getDirectEntity() instanceof net.minecraft.server.level.ServerPlayer player)
                || !(player.getMainHandItem().getItem() instanceof VoidScytheItem)
                || !(event.getEntity() instanceof net.minecraft.world.entity.monster.Monster target)
                || event.getAmount() <= 0 || target.distanceToSqr(player) > 25) return;
        try {
            var playerType = Class.forName(EF + "world.capabilities.entitypatch.player.ServerPlayerPatch");
            Object patch = Class.forName(EF + "world.capabilities.EpicFightCapabilities")
                    .getMethod("getEntityPatch", net.minecraft.world.entity.Entity.class, Class.class)
                    .invoke(null, player, playerType);
            if (patch == null) return;
            Object motion = Class.forName(EF + "api.animation.AnimationManager").getMethod("byKey", String.class)
                    .invoke(null, ANIMATION_NAMESPACE + ":" + MOTION);
            if (motion == null) return;
            Object animator = playerType.getMethod("getAnimator").invoke(patch);
            Object playback = Class.forName(EF + "api.animation.Animator")
                    .getMethod("getPlayerFor", Class.forName(EF + "api.asset.AssetAccessor"))
                    .invoke(animator, motion);
            var timeline = Class.forName(EF + "api.animation.AnimationPlayer");
            if (playback == null || timeline.getMethod("getAnimation").invoke(playback) != motion) {
                Object reversal = Class.forName(EF + "api.animation.AnimationManager").getMethod("byKey", String.class)
                        .invoke(null, ANIMATION_NAMESPACE + ":biped/skill/echo_reversal");
                if (reversal != null) {
                    Object reverseTrack = Class.forName(EF + "api.animation.Animator")
                            .getMethod("getPlayerFor", Class.forName(EF + "api.asset.AssetAccessor"))
                            .invoke(animator, reversal);
                    if (reverseTrack != null && timeline.getMethod("getAnimation").invoke(reverseTrack) == reversal
                            && allowImpact(player)) {
                        VoidVisuals.ring(player.serverLevel(), target.position(), 2.2, .15, 0, 28);
                        VoidVisuals.rift(player, player.getLookAngle().multiply(1,0,1).normalize(), player.tickCount);
                    }
                }
                return;
            }
            if (allowImpact(player)) VoidVisuals.vortex(player.serverLevel(), target.position().add(0, .9, 0), player.tickCount, 1.1);
            float time = (float) timeline.getMethod("getElapsedTime").invoke(playback);
            if (time < .10f || time > 1.05f) return;
            var center = player.position().add(player.getLookAngle().multiply(1, 0, 1).normalize().scale(1.55));
            var delta = center.subtract(target.position()).multiply(1, 0, 1);
            var impulse = delta.scale(Math.min(.27, .42 / Math.max(.01, delta.length())));
            target.push(impulse.x, time < .5f ? .18 : .04, impulse.z);

        } catch (ReflectiveOperationException | LinkageError ex) {
            LOG.debug("Echo pull unavailable", ex);
        }
    }

    private static boolean allowImpact(net.minecraft.server.level.ServerPlayer player) {
        long now = player.serverLevel().getGameTime();
        if (IMPACTS.getOrDefault(player, -100L) + 3 > now) return false;
        IMPACTS.put(player, now);
        return true;
    }

    private static void registerAnimations(Event event) {
        try {
            Consumer<Object> task = builder -> {
                try {
                    addPose(builder, "biped/living/void_idle", false);
                    addPose(builder, "biped/living/void_walk", true);
                    addPose(builder, "biped/living/void_run", true);
                    addPose(builder, "biped/skill/void_guard", false);
                    addPose(builder, "biped/living/agony_hold", false);
                    // Isolated Epic Fight attacks use retargeted local motion files, never Demon Mark callbacks.
                    basic(builder, "auto_1", .15f, 1.9f, .35f,.55f,.69f, .70f,.90f,.90f);
                    basic(builder, "auto_2", .15f, 1.7f, .15f,.45f,.45f);
                    basic(builder, "auto_3", .15f, 1.9f, .15f,.35f,.50f, .55f,.70f,.75f);
                    basic(builder, "auto_4", .15f, 1.7f, .50f,.75f,.90f);
                    basic(builder, "agression", .05f, 1.9f, .20f,.35f,.59f, .60f,.65f,.85f);
                    basic(builder, "guillotine", .05f, 1.9f, .50f,.75f,.79f, .80f,1f,1.10f);
                    basic(builder, "eclipse_1", .085f, 1.85f, 0.3034f, 0.5248f, 0.6314f);
                    basic(builder, "eclipse_2", .085f, 1.85f, 0.3608f, 0.5904f, 0.6806f);
                    basic(builder, "eclipse_3", .085f, 1.85f, 0.5002f, 0.7462f, 0.8364f);
                    basic(builder, "eclipse_4", .085f, 1.85f, 0.1476f, 0.3280f, 0.4428f, 0.6232f, 0.8528f, 0.9430f);
                    basic(builder, "eclipse_dash", .06f, 1.85f, 0.3280f, 0.5494f, 0.6314f);
                    basic(builder, "eclipse_air", .06f, 1.85f, 0.3526f, 0.6068f, 0.6970f);
                    for (String name : new String[]{"ronde", "fente", "singularite", "eclipse_cast"}) technique(builder, name);
                    addMotion(builder, MOTION, false);
                    addMotion(builder, COUNTER, true);
                    addMotion(builder, "biped/skill/echo_reversal", false);
                    GungnirEpic.registerAnimations(builder);
                    BerserkerEpic.registerAnimations(builder);
                    KatanaEpic.registerAnimations(builder);
                    for(int i=0;i<5;i++)technique(builder,"jiku_"+i);
                    addPose(builder,"biped/living/twin_idle",false);
                    addPose(builder,"biped/living/twin_guard",false);
                    addPose(builder,"biped/living/twin_kneel",false);
                    addPose(builder,"biped/living/twin_sneak",false);
                    addPose(builder,"biped/living/twin_landing_recovery",false);
                    addPose(builder,"biped/living/twin_fall",false);
                    addPose(builder,"biped/living/twin_jump",false);
                    addPose(builder,"biped/living/twin_walk",true);
                    addPose(builder,"biped/living/twin_run",true);
                    for(int i=0;i<63;i++)if(i!=38)technique(builder,"finality_"+i);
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

    // These are visual action animations. VoidSkills owns the damage and timing.
    private static void technique(Object builder, String name) throws ReflectiveOperationException {
        String path = "biped/skill/" + name;
        var type = Class.forName(EF + "api.animation.types.ActionAnimation");
        var ctor = type.getConstructor(float.class,
                Class.forName(EF + "api.animation.AnimationManager$AnimationAccessor"),
                Class.forName(EF + "api.asset.AssetAccessor"));
        var rig = Class.forName(EF + "gameasset.Armatures").getField("BIPED").get(null);
        Function<Object, Object> factory = accessor -> {
            try {
                Object animation = ctor.newInstance(name.equals("eclipse_cast") ? .045f : .06f, accessor, rig);
                type.getMethod("setResourceLocation", String.class, String.class).invoke(animation, VoidMod.MOD_ID, path);
                var property = Class.forName(EF + "api.animation.property.AnimationProperty");
                var action = Class.forName(property.getName() + "$ActionAnimationProperty");
                var add = type.getMethod("addPropertyUnsafe", property, Object.class);
                add.invoke(animation, action.getField("STOP_MOVEMENT").get(null), !name.equals("fente") && !name.startsWith("finality_"));
                boolean eclipse = name.equals("eclipse_cast");
                add.invoke(animation, action.getField("REMOVE_DELTA_MOVEMENT").get(null), eclipse);
                if (eclipse) add.invoke(animation, action.getField("MOVE_VERTICAL").get(null), true);
                return animation;
            } catch (ReflectiveOperationException ex) { throw new IllegalStateException(path, ex); }
        };
        builder.getClass().getMethod("nextAccessor", String.class, Function.class).invoke(builder, path, factory);
    }

    static boolean playTechnique(net.minecraft.server.level.ServerPlayer player, String name) {
        if (!ModList.get().isLoaded("epicfight")) return false;
        try {
            var playerType = Class.forName(EF + "world.capabilities.entitypatch.player.ServerPlayerPatch");
            Object patch = Class.forName(EF + "world.capabilities.EpicFightCapabilities")
                    .getMethod("getEntityPatch", net.minecraft.world.entity.Entity.class, Class.class)
                    .invoke(null, player, playerType);
            if (patch == null || !Boolean.TRUE.equals(playerType.getMethod("isEpicFightMode").invoke(patch))) return false;
            Object motion = Class.forName(EF + "api.animation.AnimationManager").getMethod("byKey", String.class)
                    .invoke(null, ANIMATION_NAMESPACE + ":biped/skill/" + name);
            if (motion == null) return false;
            playerType.getMethod("playAnimationSynchronized", Class.forName(EF + "api.asset.AssetAccessor"), float.class)
                    .invoke(patch, motion, 0f);
            return true;
        } catch (ReflectiveOperationException | LinkageError | RuntimeException error) {
            LOG.warn("Cannot play technique {}", name, error);
            return false;
        }
    }

    private static void addPose(Object builder, String path, boolean moving)
            throws ReflectiveOperationException {
        var type = Class.forName(EF + "api.animation.types." + (moving ? "MovementAnimation" : "StaticAnimation"));
        var ctor = type.getConstructor(float.class, boolean.class,
                Class.forName(EF + "api.animation.AnimationManager$AnimationAccessor"),
                Class.forName(EF + "api.asset.AssetAccessor"));
        var rig = Class.forName(EF + "gameasset.Armatures").getField("BIPED").get(null);
        Function<Object, Object> factory = accessor -> {
            try {
                return ctor.newInstance(path.endsWith("guard") ? .15f : .16f, true, accessor, rig);
            } catch (ReflectiveOperationException ex) {
                throw new IllegalStateException(path, ex);
            }
        };
        builder.getClass().getMethod("nextAccessor", String.class, Function.class).invoke(builder, path, factory);
    }

    private static void counter(net.minecraftforge.event.entity.living.LivingAttackEvent event) {
        if (!(event.getEntity() instanceof net.minecraft.server.level.ServerPlayer player)
                || !player.isUsingItem() || player.getTicksUsingItem() > 7
                || player.getUsedItemHand() != net.minecraft.world.InteractionHand.MAIN_HAND
                || !(player.getUseItem().getItem() instanceof VoidScytheItem)
                || player.getCooldowns().isOnCooldown(VoidMod.VOID_SCYTHE.get())
                || event.getAmount() <= 0 || event.getSource().is(net.minecraft.tags.DamageTypeTags.BYPASSES_SHIELD)
                || !(event.getSource().getDirectEntity() instanceof net.minecraft.world.entity.LivingEntity attacker)
                || attacker != event.getSource().getEntity() || player.distanceToSqr(attacker) > 16
                || player.getLookAngle().dot(attacker.position().subtract(player.position()).normalize()) < .35) return;
        try {
            var playerType = Class.forName(EF + "world.capabilities.entitypatch.player.ServerPlayerPatch");
            Object patch = Class.forName(EF + "world.capabilities.EpicFightCapabilities")
                    .getMethod("getEntityPatch", net.minecraft.world.entity.Entity.class, Class.class)
                    .invoke(null, player, playerType);
            if (patch == null || !Boolean.TRUE.equals(playerType.getMethod("isEpicFightMode").invoke(patch))) return;
            Object motion = Class.forName(EF + "api.animation.AnimationManager").getMethod("byKey", String.class)
                    .invoke(null, ANIMATION_NAMESPACE + ":" + COUNTER);
            if (motion == null) return;
            playerType.getMethod("playAnimationSynchronized", Class.forName(EF + "api.asset.AssetAccessor"), float.class)
                    .invoke(patch, motion, 0f);
            VoidVisuals.ring(player.serverLevel(), player.position(), 1.4, .45, 0, 20);
            player.stopUsingItem();
            player.getCooldowns().addCooldown(VoidMod.VOID_SCYTHE.get(), 16);
            event.setCanceled(true);
        } catch (ReflectiveOperationException | LinkageError ex) {
            LOG.error("Unable to start Void counter", ex);
        }
    }

    private static void sixTargets(Object phases) throws ReflectiveOperationException {
        var key = Class.forName(EF + "api.animation.property.AnimationProperty$AttackPhaseProperty");
        Object max = key.getField("MAX_STRIKES_MODIFIER").get(null);
        Object six = Class.forName(EF + "api.utils.math.ValueModifier")
                .getMethod("setter", float.class).invoke(null, 6f);
        var add = phases.getClass().getComponentType().getMethod("addProperty", key, Object.class);
        for (int i = 0; i < Array.getLength(phases); i++) add.invoke(Array.get(phases, i), max, six);
    }

    // Each group is contact start, contact end, recovery in seconds.
    private static void basic(Object builder, String suffix, float blend, float speed, float... hits)
            throws ReflectiveOperationException {
        String path = "biped/combat/" + (suffix.startsWith("eclipse_") ? suffix : "antitheus_" + suffix);
        var accessorType = Class.forName(EF + "api.animation.AnimationManager$AnimationAccessor");
        var assetType = Class.forName(EF + "api.asset.AssetAccessor");
        var rig = Class.forName(EF + "gameasset.Armatures").getField("BIPED").get(null);
        var phase = Class.forName(EF + "api.animation.types.AttackAnimation$Phase");
        var make = phase.getConstructor(float.class, float.class, float.class, float.class, float.class,
                Class.forName(EF + "api.animation.Joint"), Class.forName(EF + "api.collider.Collider"));
        var type = Class.forName(EF + "api.animation.types.BasicAttackAnimation");
        var ctor = type.getConstructor(float.class, accessorType, assetType, phase.arrayType());
        Function<Object, Object> factory = accessor -> {
            try {
                Object skeleton = assetType.getMethod("get").invoke(rig);
                Object hand = skeleton.getClass().getField("toolR").get(skeleton);
                Object phases = Array.newInstance(phase, hits.length / 3);
                for (int i = 0; i < hits.length; i += 3) {
                    float start = i == 0 ? 0f : hits[i-1];
                    float end = i+3 == hits.length ? Float.MAX_VALUE : hits[i+2];
                    Array.set(phases, i/3, make.newInstance(start, hits[i], hits[i+1], hits[i+2], end, hand, null));
                }
                ScytheBlade.attach(phases,hand);
                sixTargets(phases);
                Object attack = ctor.newInstance(blend / 1.10f, accessor, rig, phases);
                type.getMethod("setResourceLocation", String.class, String.class).invoke(attack, VoidMod.MOD_ID, path);
                var property = Class.forName(EF + "api.animation.property.AnimationProperty");
                Object basis = Class.forName(property.getName() + "$AttackAnimationProperty")
                        .getField("BASIS_ATTACK_SPEED").get(null);
                type.getMethod("addPropertyUnsafe", property, Object.class).invoke(attack, basis, speed / 1.10f);
                if (suffix.startsWith("eclipse_") && !suffix.equals("eclipse_air")) {
                    var action = Class.forName(property.getName() + "$ActionAnimationProperty");
                    var add = type.getMethod("addPropertyUnsafe", property, Object.class);
                    add.invoke(attack, action.getField("MOVE_VERTICAL").get(null), true);
                    add.invoke(attack, action.getField("REMOVE_DELTA_MOVEMENT").get(null), true);
                }
                return attack;
            } catch (ReflectiveOperationException ex) {
                throw new IllegalStateException(path, ex);
            }
        };
        builder.getClass().getMethod("nextAccessor", String.class, Function.class).invoke(builder, path, factory);
    }

    private static void addMotion(Object builder, String path, boolean counter)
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
                boolean finisher = path.equals("biped/skill/echo_reversal");
                Object phases = Array.newInstance(phase, counter || finisher ? 1 : 6);
                if (counter) {
                    Array.set(phases, 0, createPhase.newInstance(0f, .08f, .14f, .32f, .71f, Float.MAX_VALUE, joint, null));
                } else if (finisher) {
                    Array.set(phases, 0, createPhase.newInstance(0f, .52f, .68f, .90f, 1.32f, Float.MAX_VALUE, joint, null));
                } else {
                    // Agony I–IV. The last attack has three separate contacts.
                    Array.set(phases, 0, createPhase.newInstance(0f, 0.08f, 0.11f, 0.31f, 0.36f, 0.38f, joint, null));
                    Array.set(phases, 1, createPhase.newInstance(0.38f, 0.55f, 0.68f, 1.03f, 1.06f, 1.08f, joint, null));
                    Array.set(phases, 2, createPhase.newInstance(1.08f, 1.2f, 1.3f, 1.89f, 1.93f, 1.95f, joint, null));
                    Array.set(phases, 3, createPhase.newInstance(1.95f, 1.96f, 1.98f, 2.04f, 2.05f, 2.06f, joint, null));
                    Array.set(phases, 4, createPhase.newInstance(2.06f, 2.07f, 2.08f, 2.15f, 2.18f, 2.2f, joint, null));
                    Array.set(phases, 5, createPhase.newInstance(2.2f, 2.26f, 2.33f, 3.29f, 3.52f, Float.MAX_VALUE, joint, null));
                }
                ScytheBlade.attach(phases,joint);
                sixTargets(phases);
                Object attack = constructor.newInstance(.08f, accessor, armature, phases);
                attackType.getMethod("setResourceLocation", String.class, String.class)
                        .invoke(attack, VoidMod.MOD_ID, path);
                // Keep all contact windows independent of attack-speed bonuses.
                var property = Class.forName(EF + "api.animation.property.AnimationProperty");
                Object speed = Class.forName(property.getName() + "$AttackAnimationProperty")
                        .getField("ATTACK_SPEED_FACTOR").get(null);
                attackType.getMethod("addPropertyUnsafe", property, Object.class).invoke(attack, speed, 0f);
                return attack;
            } catch (ReflectiveOperationException ex) {
                throw new IllegalStateException("Cannot create " + path, ex);
            }
        };
        builder.getClass().getMethod("nextAccessor", String.class, Function.class)
                .invoke(builder, path, factory);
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
            LOG.info("Registered {} with one six-phase attack via SkillBuildEvent", ID);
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

