package fr.voidscythe;

import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.TamableAnimal;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import net.minecraftforge.event.TickEvent;
import net.minecraftforge.event.entity.player.AttackEntityEvent;
import net.minecraftforge.event.entity.player.PlayerEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.ModList;
import net.minecraftforge.fml.common.Mod;

import java.util.HashMap;
import java.util.Map;
import java.util.UUID;

/**
 * Animations de combat de la Voidreaper :
 *  - combo en 3 coups (arc gauche -> droite, arc droite -> gauche, frappe au sol),
 *  - aura de néant qui orbite autour du joueur (plus intense en combat),
 *  - traînée de fumée quand on court avec la faux.
 * Tout est visuel/serveur : aucun fichier d'animation nécessaire.
 */
@Mod.EventBusSubscriber(modid = VoidMod.MOD_ID)
public final class VoidCombat {
    private static final int COMBO_WINDOW = 30;   // ticks pour enchaîner le coup suivant (1,5 s)
    private static final int COMBAT_TIME = 100;   // ticks de "mode combat" après un coup (5 s)

    private static final class State {
        int combo;
        long lastHit;
        long combatUntil;
    }

    private static final Map<UUID, State> STATES = new HashMap<>();

    private VoidCombat() {}

    private static boolean holding(Player p) {
        return p.getMainHandItem().getItem() instanceof VoidScytheItem;
    }

    // ------------------------------------------------------------------
    // Combo : chaque attaque au corps à corps avec la faux
    // ------------------------------------------------------------------
    @SubscribeEvent
    public static void onAttack(AttackEntityEvent e) {
        if (!(e.getEntity() instanceof ServerPlayer p) || !holding(p)) return;
        if (ModList.get().isLoaded("epicfight")) return; // Epic Fight gère ses propres combos
        if (!(e.getTarget() instanceof LivingEntity target)) return;

        ServerLevel lv = p.serverLevel();
        State s = STATES.computeIfAbsent(p.getUUID(), k -> new State());
        long now = lv.getGameTime();
        if (now - s.lastHit > COMBO_WINDOW) s.combo = 0;
        s.combo++;
        s.lastHit = now;
        s.combatUntil = now + COMBAT_TIME;

        int step = ((s.combo - 1) % 3) + 1;
        switch (step) {
            case 1 -> {
                lv.playSound(null, p.blockPosition(), SoundEvents.PLAYER_ATTACK_SWEEP, SoundSource.PLAYERS, 1.0f, 0.8f);
                arc(p, true);
            }
            case 2 -> {
                lv.playSound(null, p.blockPosition(), SoundEvents.PLAYER_ATTACK_SWEEP, SoundSource.PLAYERS, 1.0f, 0.6f);
                arc(p, false);
            }
            default -> {
                lv.playSound(null, p.blockPosition(), SoundEvents.WITHER_SHOOT, SoundSource.PLAYERS, 0.8f, 0.5f);
                slam(p, target);
            }
        }
        p.displayClientMessage(Component.literal(step == 3
                ? "✦ COUP FINAL ✦  (combo x" + s.combo + ")"
                : "Combo x" + s.combo), true);
    }

    /** Traînée de lame : un arc de particules qui balaie devant le joueur. */
    private static void arc(ServerPlayer p, boolean leftToRight) {
        ServerLevel lv = p.serverLevel();
        final float yaw = p.getYRot() * Mth.DEG_TO_RAD;
        for (int i = 0; i < 7; i++) {
            final int k = i;
            Scheduler.later(i + 1, () -> {
                double off = (leftToRight ? -1 : 1) * (1.2 - k * 0.4);
                double a = yaw + off;
                double y = p.getY() + 1.2;
                for (double r : new double[]{1.6, 2.2, 2.8}) {
                    double x = p.getX() - Math.sin(a) * r;
                    double z = p.getZ() + Math.cos(a) * r;
                    lv.sendParticles(ParticleTypes.SOUL_FIRE_FLAME, x, y, z, 1, 0, 0, 0, 0);
                }
                lv.sendParticles(ParticleTypes.SWEEP_ATTACK,
                        p.getX() - Math.sin(a) * 2.2, y, p.getZ() + Math.cos(a) * 2.2, 1, 0, 0, 0, 0);
            });
        }
    }

    /** Coup final : frappe au sol avec onde de choc qui projette les ennemis en l'air. */
    private static void slam(ServerPlayer p, LivingEntity target) {
        ServerLevel lv = p.serverLevel();
        final Vec3 c = target.position();
        final float dmg = (float) p.getAttributeValue(Attributes.ATTACK_DAMAGE) * 0.6f;
        Scheduler.later(3, () -> {
            lv.playSound(null, p.blockPosition(), SoundEvents.GENERIC_EXPLODE, SoundSource.PLAYERS, 0.8f, 0.7f);
            lv.sendParticles(ParticleTypes.EXPLOSION, c.x, c.y + 0.5, c.z, 1, 0, 0, 0, 0);
            for (int j = 1; j <= 4; j++) {
                final int rr = j;
                Scheduler.later(j, () -> {
                    for (int n = 0; n < 24; n++) {
                        double a = n * 2 * Math.PI / 24;
                        double x = c.x + Math.cos(a) * rr;
                        double z = c.z + Math.sin(a) * rr;
                        lv.sendParticles(ParticleTypes.SOUL_FIRE_FLAME, x, c.y + 0.2, z, 1, 0, 0.1, 0, 0.02);
                        lv.sendParticles(ParticleTypes.SMOKE, x, c.y + 0.2, z, 1, 0, 0.1, 0, 0.02);
                    }
                });
            }
            AABB box = new AABB(c.x - 3.5, c.y - 2, c.z - 3.5, c.x + 3.5, c.y + 3, c.z + 3.5);
            for (LivingEntity v : lv.getEntitiesOfClass(LivingEntity.class, box, x ->
                    x != p && x.isAlive() && !(x instanceof Player)
                            && !(x instanceof TamableAnimal t && t.isOwnedBy(p)))) {
                v.invulnerableTime = 0;
                v.hurt(p.damageSources().playerAttack(p), dmg);
                v.setDeltaMovement(v.getDeltaMovement().add(0, 0.7, 0));
                v.hurtMarked = true;
            }
        });
    }

    // ------------------------------------------------------------------
    // Aura de néant : animation "entre les attaques"
    // ------------------------------------------------------------------
    @SubscribeEvent
    public static void onPlayerTick(TickEvent.PlayerTickEvent e) {
        if (e.phase != TickEvent.Phase.END || !(e.player instanceof ServerPlayer p) || !holding(p)) return;
        if (p.tickCount % 2 != 0) return;

        ServerLevel lv = p.serverLevel();
        State s = STATES.get(p.getUUID());
        boolean combat = s != null && lv.getGameTime() < s.combatUntil;

        double t = p.tickCount * 0.25;
        int orbs = combat ? 3 : 1;
        double r = combat ? 1.0 : 0.8;
        for (int i = 0; i < orbs; i++) {
            double a = t + i * (2 * Math.PI / orbs);
            double y = p.getY() + 0.9 + Math.sin(t * 0.7 + i) * 0.5;
            lv.sendParticles(ParticleTypes.SOUL_FIRE_FLAME,
                    p.getX() + Math.cos(a) * r, y, p.getZ() + Math.sin(a) * r, 1, 0, 0, 0, 0);
        }
        if (combat) {
            lv.sendParticles(ParticleTypes.REVERSE_PORTAL, p.getX(), p.getY() + 1, p.getZ(), 2, 0.4, 0.6, 0.4, 0.05);
        }
        if (p.isSprinting()) {
            lv.sendParticles(ParticleTypes.SMOKE, p.getX(), p.getY() + 0.1, p.getZ(), 3, 0.2, 0.05, 0.2, 0.01);
        }
    }

    @SubscribeEvent
    public static void onLogout(PlayerEvent.PlayerLoggedOutEvent e) {
        STATES.remove(e.getEntity().getUUID());
    }
}
