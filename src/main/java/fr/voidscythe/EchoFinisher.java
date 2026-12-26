package fr.voidscythe;

import com.mojang.logging.LogUtils;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.Entity;
import net.minecraftforge.event.TickEvent;
import org.slf4j.Logger;

import java.lang.reflect.Method;
import java.util.Map;
import java.util.UUID;
import java.util.WeakHashMap;
import java.util.function.Consumer;

/** Server-only. Capture the count before Epic Fight debits the innate slot.
 * Only queue the follow-up if the original cast actually plays to recovery. */
final class EchoFinisher {
    private static final String EF = "yesman.epicfight.";
    private static final String ID = VoidMod.MOD_ID + ":echo_du_vide";
    private static final Logger LOG = LogUtils.getLogger();
    private static final UUID KEY = UUID.fromString("27d801cd-d9ce-4a14-accd-c352d83163e2");
    private static final Map<ServerPlayer, State> STATES = new WeakHashMap<>();
    private static Api api;
    private static boolean unavailable;

    private EchoFinisher() {}

    private static final class State {
        int count = -1;
        int remaining;
        boolean playing;
        boolean reportError;
    }

    private static final class Api {
        private static Class<?> type(String path) throws ClassNotFoundException {
            return Class.forName(EF + path);
        }
        final Class<?> player = type("world.capabilities.entitypatch.player.ServerPlayerPatch");
        final Class<?> slot = type("skill.SkillSlot");
        final Object innate = type("skill.SkillSlots").getField("WEAPON_INNATE").get(null);
        final Class<?> container = type("skill.SkillContainer");
        final Class<?> listener = type("world.entity.eventlistener.PlayerEventListener");
        final Class<?> eventType = type("world.entity.eventlistener.PlayerEventListener$EventType");
        final Object cast = eventType.getField("SKILL_CAST_EVENT").get(null);
        final Class<?> asset = type("api.asset.AssetAccessor");
        final Class<?> timeline = type("api.animation.AnimationPlayer");
        final Method patch = type("world.capabilities.EpicFightCapabilities").getMethod("getEntityPatch", Entity.class, Class.class);
        final Method getSlot = player.getMethod("getSkill", slot);
        final Method getSkill = container.getMethod("getSkill");
        final Method getStack = container.getMethod("getStack");
        final Method id = type("skill.Skill").getMethod("getRegistryName");
        final Method max = type("skill.Skill").getMethod("getMaxStack");
        final Method getListener = player.getMethod("getEventListener");
        final Method subscribe = listener.getMethod("addEventListener", eventType, UUID.class, Consumer.class);
        final Method castSlot = type("world.entity.eventlistener.SkillCastEvent").getMethod("getSkillContainer");
        final Method animator = player.getMethod("getAnimator");
        final Method playback = type("api.animation.Animator").getMethod("getPlayerFor", asset);
        final Method current = timeline.getMethod("getAnimation");
        final Method elapsed = timeline.getMethod("getElapsedTime");
        final Method lookup = type("api.animation.AnimationManager").getMethod("byKey", String.class);
        final Method reserve = player.getMethod("reserveAnimation", asset);
        Api() throws ReflectiveOperationException {}

        boolean isEcho(Object equipped) throws ReflectiveOperationException {
            Object skill = getSkill.invoke(equipped);
            return skill != null && ID.equals(String.valueOf(id.invoke(skill)));
        }

        void listen(Object patchObject, State state) throws ReflectiveOperationException {
            Consumer<Object> onCast = event -> {
                try {
                    Object equipped = castSlot.invoke(event);
                    if (!isEcho(equipped)) return;
                    state.playing = false;
                    state.remaining = (int) getStack.invoke(equipped) == 10 ? 46 : 0;
                } catch (ReflectiveOperationException ex) {
                    state.remaining = 0;
                    LOG.error("Cannot read Echo cast", ex);
                }
            };
            subscribe.invoke(getListener.invoke(patchObject), cast, KEY, onCast);
        }

        void update(ServerPlayer p) throws ReflectiveOperationException {
            Object patchObject = patch.invoke(null, p, player);
            if (patchObject == null) return;
            State state = STATES.get(p);
            if (state == null) {
                state = new State();
                listen(patchObject, state);
                STATES.put(p, state);
            }
            Object equipped = getSlot.invoke(patchObject, innate);
            if (equipped == null || !isEcho(equipped)) {
                state.remaining = 0;
                if (!state.reportError && p.tickCount % 40 == 0) {
                    LOG.warn("VoidReaper 1.1.0: Echo missing from equipped innate slot");
                    p.displayClientMessage(Component.literal("VoidReaper 1.1.0 • Écho du Vide non équipé"), true);
                    state.reportError = true;
                }
                return;
            }
            state.reportError = false;
            int stacks = (int) getStack.invoke(equipped);
            if (state.count != stacks) {
                state.count = stacks;
                int limit = (int) max.invoke(getSkill.invoke(equipped));
                p.displayClientMessage(Component.literal("Écho du Vide • " + stacks + "/" + limit
                        + (stacks == 10 ? " • Retournée prête" : "")), true);
            }
            if (state.remaining <= 0) return;
            state.remaining--;
            Object echo = lookup.invoke(null, VoidMod.MOD_ID + ":biped/skill/echo_du_vide");
            if (echo == null) return;
            Object track = playback.invoke(animator.invoke(patchObject), echo);
            if (track == null || current.invoke(track) != echo) {
                // A short link animation can precede the attack. Never finish an interrupted cast.
                if (state.playing || state.remaining < 39) state.remaining = 0;
                return;
            }
            state.playing = true;
            if ((float) elapsed.invoke(track) < 1.78f) return;
            state.remaining = 0;
            Object flip = lookup.invoke(null, VoidMod.MOD_ID + ":biped/skill/echo_reversal");
            if (flip != null) reserve.invoke(patchObject, flip);
        }
    }

    static void tick(TickEvent.PlayerTickEvent event) {
        if (unavailable || event.phase != TickEvent.Phase.END || !(event.player instanceof ServerPlayer p)) return;
        if (!p.isAlive() || !(p.getMainHandItem().getItem() instanceof VoidScytheItem)) {
            State state = STATES.get(p);
            if (state != null) {
                state.remaining = 0;
                state.count = -1;
            }
            return;
        }
        try {
            if (api == null) api = new Api();
            api.update(p);
        } catch (ReflectiveOperationException | LinkageError | RuntimeException ex) {
            unavailable = true;
            LOG.error("Cannot enable Echo finisher with this Epic Fight API", ex);
        }
    }
}
