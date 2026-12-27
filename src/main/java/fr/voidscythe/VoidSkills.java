package fr.voidscythe;

import net.minecraft.ChatFormatting;
import net.minecraft.core.particles.ParticleOptions;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.network.chat.Component;
import net.minecraft.network.protocol.game.ClientboundSetTitleTextPacket;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.animal.Animal;
import net.minecraft.world.entity.TamableAnimal;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;

import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;

/** Les 4 compétences de la faux : effets (particules, sons, dégâts) exécutés côté serveur. */
public final class VoidSkills {
    private static final Map<UUID, long[]> COOLDOWNS = new HashMap<>();
    private static final Map<UUID, Long> BUSY = new HashMap<>();
    private static final int[] ANIMATION_TICKS = {17, 13, 25, 49};
    private static final String[] MOTIONS = {"ronde", "fente", "singularite", "eclipse_cast"};
    private static final int[] NEED_LEVEL = {1, 50, 125, 200};
    private static final int[] COOLDOWN_TICKS = {100, 120, 300, 1200};
    private static final String[] NAMES = {"Ronde des Âmes", "Fente Abyssale", "Singularité", "Éclipse du Néant"};

    private VoidSkills() {}

    public static void clearPlayer(UUID playerId) {
        COOLDOWNS.remove(playerId);
        BUSY.remove(playerId);
    }

    public static void cast(ServerPlayer p, int skill) {
        if (skill < 0 || skill > 3) return;
        ItemStack stack = p.getMainHandItem();
        if (!p.isAlive() || !(stack.getItem() instanceof VoidScytheItem)) return;
        if (skill == 3 && EclipseForm.isForm(stack)) return;

        int lvl = VoidScytheItem.getLevel(stack);
        if (lvl < NEED_LEVEL[skill]) {
            p.displayClientMessage(Component.literal(NAMES[skill] + " : scellée jusqu'au niveau " + NEED_LEVEL[skill]).withStyle(ChatFormatting.RED), true);
            return;
        }
        long now = p.serverLevel().getServer().overworld().getGameTime();
        if (now < BUSY.getOrDefault(p.getUUID(), 0L)) return;
        long[] cd = COOLDOWNS.computeIfAbsent(p.getUUID(), k -> new long[4]);
        if (now < cd[skill]) {
            long secs = (cd[skill] - now) / 20 + 1;
            p.displayClientMessage(Component.literal(NAMES[skill] + " : " + secs + " s").withStyle(ChatFormatting.GRAY), true);
            return;
        }
        cd[skill] = now + COOLDOWN_TICKS[skill];
        BUSY.put(p.getUUID(), now + ANIMATION_TICKS[skill]);
        p.stopUsingItem();
        if (!EchoDuVide.playTechnique(p, MOTIONS[skill])) p.swing(InteractionHand.MAIN_HAND, true);
        p.displayClientMessage(Component.literal(NAMES[skill]).withStyle(ChatFormatting.AQUA), true);

        switch (skill) {
            case 0 -> tourbillon(p);
            case 1 -> fente(p);
            case 2 -> trouNoir(p);
            default -> ultime(p);
        }
    }

    private static boolean canContinue(ServerPlayer player, ServerLevel originalLevel) {
        return player.isAlive() && originalLevel.getServer().getPlayerList().getPlayer(player.getUUID()) == player
                && player.serverLevel() == originalLevel
                && player.getMainHandItem().getItem() instanceof VoidScytheItem;
    }

    // ---------- utilitaires ----------

    private static List<LivingEntity> targets(ServerPlayer p, Vec3 c, double r) {
        AABB box = new AABB(c.x - r, c.y - r, c.z - r, c.x + r, c.y + r, c.z + r);
        return p.serverLevel().getEntitiesOfClass(LivingEntity.class, box, e ->
                e != p && e.isAlive() && !(e instanceof Player)
                        && !(e instanceof TamableAnimal t && t.isOwnedBy(p))
                        && e.position().distanceTo(c) <= r);
    }

    private static void hurt(ServerPlayer p, LivingEntity e, float dmg) {
        e.invulnerableTime = 0;
        e.hurt(p.damageSources().playerAttack(p), dmg);
    }

    private static void ring(ServerLevel lv, Vec3 c, double r, double offset, int n, ParticleOptions type) {
        for (int i = 0; i < n; i++) {
            double a = offset + i * 2 * Math.PI / n;
            double x = c.x + Math.cos(a) * r;
            double z = c.z + Math.sin(a) * r;
            lv.sendParticles(type, x, c.y + 1.0, z, 1, 0, 0, 0, 0.02);
            if (i % 6 == 0) lv.sendParticles(ParticleTypes.SWEEP_ATTACK, x, c.y + 1.0, z, 1, 0, 0, 0, 0);
        }
    }

    // ---------- 1. Ronde des Âmes (niv. 1) ----------

    private static void tourbillon(ServerPlayer p) {
        ServerLevel lv = p.serverLevel();
        float dmg = (float) p.getAttributeValue(Attributes.ATTACK_DAMAGE) * 0.8f;
        lv.playSound(null, p.blockPosition(), SoundEvents.PLAYER_ATTACK_SWEEP, SoundSource.PLAYERS, 1.2f, 0.6f);
        for (int i = 0; i < 10; i++) {
            final int k = i;
            Scheduler.later(i + 1, () -> {
                if (!canContinue(p, lv)) return;
                VoidVisuals.ring(lv, p.position(), 1.3 + k * .30, .65 + .24*Math.sin(k*.5), k*.45, 28);
            });
        }
        Scheduler.later(6, () -> {
            if (!canContinue(p, lv)) return;
            for (LivingEntity e : targets(p, p.position(), 4.5)) {
                hurt(p, e, dmg);
                e.knockback(1.0, p.getX() - e.getX(), p.getZ() - e.getZ());
            }
        });
    }

    // ---------- 2. Fente du néant (niv. 50) ----------

    private static void fente(ServerPlayer p) {
        ServerLevel lv = p.serverLevel();
        Vec3 look = p.getLookAngle();
        Vec3 flat = new Vec3(look.x, 0, look.z);
        final Vec3 dir = flat.lengthSqr() < 1.0E-4 ? new Vec3(0, 0, 1) : flat.normalize();
        p.setDeltaMovement(dir.x * 2.2, 0.15, dir.z * 2.2);
        p.hurtMarked = true;
        lv.playSound(null, p.blockPosition(), SoundEvents.ENDERMAN_TELEPORT, SoundSource.PLAYERS, 1.0f, 0.5f);

        float dmg = (float) p.getAttributeValue(Attributes.ATTACK_DAMAGE) * 1.5f;
        Set<UUID> hit = new HashSet<>();
        for (int i = 1; i <= 8; i++) {
            Scheduler.later(i, () -> {
                if (!canContinue(p, lv)) return;
                VoidVisuals.rift(p, dir, p.tickCount);
                for (LivingEntity e : targets(p, p.position(), 2.2)) {
                    if (hit.add(e.getUUID())) hurt(p, e, dmg);
                }
            });
        }
    }

    // ---------- 3. Trou noir (niv. 125) ----------

    private static void trouNoir(ServerPlayer p) {
        ServerLevel lv = p.serverLevel();
        final Vec3 c = p.getEyePosition().add(p.getLookAngle().scale(8));
        float dmg = (float) p.getAttributeValue(Attributes.ATTACK_DAMAGE) * 0.5f;
        lv.playSound(null, p.blockPosition(), SoundEvents.WITHER_SPAWN, SoundSource.PLAYERS, 0.6f, 1.6f);

        for (int i = 0; i <= 20; i++) {
            final int k = i;
            Scheduler.later(i * 5 + 1, () -> {
                if (!canContinue(p, lv)) return;
                double r = 3.5 * (1 - k / 20.0) + 0.5;
                VoidVisuals.vortex(lv, c, k*5, r);
                VoidVisuals.ring(lv, c, r*.8, -.45, -k*.3, 18);
                lv.sendParticles(VoidVisuals.DARK, c.x,c.y,c.z,6,.22,.22,.22,.01);
                for (LivingEntity e : targets(p, c, 7.0)) {
                    Vec3 pull = c.subtract(e.position().add(0, e.getBbHeight() / 2, 0)).normalize().scale(0.45);
                    e.setDeltaMovement(pull);
                    e.hurtMarked = true;
                    if (k % 4 == 0) hurt(p, e, dmg);
                }
            });
        }
    }

    // ---------- 4. Fin du Néant — ULTIME (niv. 200) ----------

    private static void ultime(ServerPlayer p) {
        ServerLevel lv = p.serverLevel();
        p.addEffect(new MobEffectInstance(MobEffects.MOVEMENT_SLOWDOWN, 60, 6, true, false));
        p.addEffect(new MobEffectInstance(MobEffects.DAMAGE_RESISTANCE, 70, 4, true, false));
        lv.playSound(null, p.blockPosition(), SoundEvents.ENDER_DRAGON_GROWL, SoundSource.PLAYERS, 2.0f, 0.5f);
        p.connection.send(new ClientboundSetTitleTextPacket(
                Component.literal("✦ ÉCLIPSE DU NÉANT ✦").withStyle(ChatFormatting.BLUE, ChatFormatting.BOLD)));

        // Phase 1 : le néant converge vers le joueur (2 s)
        for (int i = 0; i < 40; i++) {
            final int k = i;
            Scheduler.later(i + 1, () -> {
                if (!canContinue(p, lv)) return;
                double r = 9.0 * (1 - k / 40.0) + 0.5;
                if (k % 2 == 0) {
                    VoidVisuals.ring(lv,p.position(),r,.18,k*.29,32);
                    VoidVisuals.vortex(lv,p.position().add(0,1.2,0),k,Math.min(3,r));
                }
            });
        }

        // Phase 2 : explosion de néant
        Scheduler.later(42, () -> {
            if (!canContinue(p, lv)) return;
            final Vec3 c = p.position();
            float dmg = (float) p.getAttributeValue(Attributes.ATTACK_DAMAGE) * 5.0f;
            lv.playSound(null, p.blockPosition(), SoundEvents.GENERIC_EXPLODE, SoundSource.PLAYERS, 2.0f, 0.5f);
            lv.playSound(null, p.blockPosition(), SoundEvents.WITHER_BREAK_BLOCK, SoundSource.PLAYERS, 2.0f, 0.6f);
            lv.sendParticles(VoidVisuals.LIGHT,c.x,c.y+1,c.z,28,.8,.8,.8,.04);
            lv.sendParticles(ParticleTypes.REVERSE_PORTAL,c.x,c.y+1,c.z,32,1,1,1,.08);
            for (LivingEntity e : targets(p, c, 14.0)) {
                hurt(p, e, dmg);
                e.addEffect(new MobEffectInstance(MobEffects.WITHER, 200, 2), p);
                e.setDeltaMovement(0, 1.1, 0);
                e.hurtMarked = true;
            }
            EclipseForm.activate(p);
            for (int j = 1; j <= 14; j++) {
                final int rr = j;
                Scheduler.later(j, () -> {
                    if (!canContinue(p, lv)) return;
                    VoidVisuals.ring(lv,c,rr,.2,rr*.21,32);
                    if (rr%2==0) VoidVisuals.ring(lv,c,rr*.7,1.05,rr*.16,24);
                });
            }
        });
    }
}

