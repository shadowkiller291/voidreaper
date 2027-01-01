package fr.voidscythe;

import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.item.ItemStack;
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
    private static final int[] ANIMATION_TICKS = {18, 15, 25, 41};
    private static final String[] MOTIONS = {"ronde", "fente", "singularite", "eclipse_cast"};
    private static final int[] NEED_LEVEL = {1, 50, 125, 200};
    private static final int[] COOLDOWN_TICKS = {100, 120, 300, 1200};
    private static final String[] NAMES = {"Ronde des Âmes", "Fente Abyssale", "Singularité", "Éclipse du Néant"};

    private VoidSkills() {}

    static int[] remaining(ServerPlayer p){
        long now=CombatCast.now(p);long[] cd=COOLDOWNS.get(p.getUUID());int[] out=new int[4];
        if(cd!=null)for(int i=0;i<4;i++)out[i]=(int)Math.max(0,cd[i]-now);
        return out;
    }
    public static void clearPlayer(UUID playerId) {
        COOLDOWNS.remove(playerId);
    }

    public static void cast(ServerPlayer p, int skill) {
        if (skill < 0 || skill > 3) return;
        ItemStack stack = p.getMainHandItem();
        if (!p.isAlive() || p.isSpectator() || !(stack.getItem() instanceof VoidScytheItem)) return;
        if (skill == 3 && EclipseForm.isForm(stack)) return;

        int lvl = VoidScytheItem.getLevel(stack);
        if (lvl < NEED_LEVEL[skill]) {
            p.displayClientMessage(Component.literal(NAMES[skill] + " : scellée jusqu'au niveau " + NEED_LEVEL[skill]).withStyle(ChatFormatting.RED), true);
            return;
        }
        long now = p.serverLevel().getServer().overworld().getGameTime();
        if (CombatCast.busy(p)) return;
        long[] cd = COOLDOWNS.computeIfAbsent(p.getUUID(), k -> new long[4]);
        if (now < cd[skill]) {
            long secs = (cd[skill] - now) / 20 + 1;
            p.displayClientMessage(Component.literal(NAMES[skill] + " : " + secs + " s").withStyle(ChatFormatting.GRAY), true);
            return;
        }
        CombatCast.Token cast=CombatCast.start(p,ANIMATION_TICKS[skill]);
        if(cast==null)return;
        cd[skill] = now + COOLDOWN_TICKS[skill];
        p.stopUsingItem();
        boolean animated = EchoDuVide.playTechnique(p, MOTIONS[skill]);
        if (!animated) p.swing(InteractionHand.MAIN_HAND, true);
        p.displayClientMessage(Component.literal(NAMES[skill]).withStyle(ChatFormatting.AQUA), true);

        switch (skill) {
            case 0 -> tourbillon(p,cast);
            case 1 -> fente(p,cast);
            case 2 -> trouNoir(p,cast);
            default -> ultime(p, animated,cast);
        }
    }

    private static List<LivingEntity> targets(ServerPlayer p, Vec3 c, double r) {
        return CombatTargets.around(p,c,r,true);
    }

    private static void hurt(ServerPlayer p, LivingEntity e, float dmg) {
        if(!CombatTargets.area(p,e))return;
        e.invulnerableTime=0;
        e.hurt(p.damageSources().playerAttack(p), dmg);
    }

    // ---------- 1. Ronde des Âmes (niv. 1) ----------

    private static void tourbillon(ServerPlayer p, CombatCast.Token cast) {
        ServerLevel lv = p.serverLevel();
        float dmg = (float) p.getAttributeValue(Attributes.ATTACK_DAMAGE) * 0.8f;
        lv.playSound(null, p.blockPosition(), SoundEvents.PLAYER_ATTACK_SWEEP, SoundSource.PLAYERS, 1.2f, 0.6f);
        for (int i = 0; i < 10; i++) {
            final int k = i;
            Scheduler.later(i + 1, () -> {
                if (!cast.valid()) return;
                if (k%3==0) VoidVisuals.ring(lv, p.position(), 1.3 + k * .38, .16, k*.45, 28);
            });
        }
        Scheduler.later(7, () -> {
            if (!cast.valid()) return;
            for (LivingEntity e : targets(p, p.position(), 4.5)) {
                hurt(p, e, dmg);
                e.knockback(1.0, p.getX() - e.getX(), p.getZ() - e.getZ());
            }
        });
    }

    // ---------- 2. Fente du néant (niv. 50) ----------

    private static void fente(ServerPlayer p, CombatCast.Token cast) {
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
                if (!cast.valid()) return;
                VoidVisuals.rift(p, dir, p.tickCount);
                for (LivingEntity e : targets(p, p.position(), 2.2)) {
                    if (hit.add(e.getUUID())) hurt(p, e, dmg);
                }
            });
        }
    }

    // ---------- 3. Trou noir (niv. 125) ----------

    private static void trouNoir(ServerPlayer p, CombatCast.Token cast) {
        ServerLevel lv = p.serverLevel();
        Vec3 eye=p.getEyePosition(), end=eye.add(p.getLookAngle().scale(8));
        // Stop the singularity at the first wall, never center it inside or beyond a block.
        var ray=lv.clip(new net.minecraft.world.level.ClipContext(eye,end,
                net.minecraft.world.level.ClipContext.Block.COLLIDER,net.minecraft.world.level.ClipContext.Fluid.NONE,p));
        final Vec3 c=ray.getType()==net.minecraft.world.phys.HitResult.Type.MISS?end:
                ray.getLocation().subtract(p.getLookAngle().scale(.45));
        float dmg = (float) p.getAttributeValue(Attributes.ATTACK_DAMAGE) * 0.5f;
        lv.playSound(null, p.blockPosition(), SoundEvents.WITHER_SPAWN, SoundSource.PLAYERS, 0.6f, 1.6f);

        for (int i = 0; i <= 20; i++) {
            final int k = i;
            Scheduler.later(i * 5 + 1, () -> {
                if (!cast.valid()) return;
                double r = 3.5 * (1 - k / 20.0) + 0.5;
                VoidVisuals.vortex(lv, c, k*5, r);
                VoidVisuals.ring(lv, c, r*.8, -.45, -k*.3, 18);
                VoidVisuals.emit(lv,VoidVisuals.spark(), c.x,c.y,c.z,6,.22,.22,.22,.01);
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

    private static void ultime(ServerPlayer p, boolean animated,CombatCast.Token cast) {
        ServerLevel lv = p.serverLevel();
        // The Epic Fight clip provides real, collision-aware displacement.
        // Vanilla fallback gets one forward impulse instead of a stationary cast.
        if (!animated) {
            Vec3 f=p.getLookAngle().multiply(1,0,1).normalize();
            p.setDeltaMovement(f.x*.95,.25,f.z*.95);
            p.hurtMarked=true;
        }
        p.addEffect(new MobEffectInstance(MobEffects.DAMAGE_RESISTANCE, 70, 4, true, false));
        lv.playSound(null, p.blockPosition(), SoundEvents.ENDER_DRAGON_GROWL, SoundSource.PLAYERS, 2.0f, 0.5f);
        p.displayClientMessage(Component.literal("✦ ÉCLIPSE DU NÉANT ✦").withStyle(ChatFormatting.LIGHT_PURPLE, ChatFormatting.BOLD), true);

        // A handful of timed effects follow the moving blade: two aerial cuts, then impact.
        for (int tick : new int[]{7, 12, 19, 26, 31}) {
            Scheduler.later(tick, () -> {
                if (!cast.valid()) return;
                Vec3 dir=p.getLookAngle().multiply(1,0,1).normalize();
                if (tick==12 || tick==26) VoidVisuals.rift(p,dir,tick&~1);
                else VoidVisuals.ring(lv,p.position(),1.7,.16,0,12);
            });
        }

        // Phase 2 : explosion de néant
        Scheduler.later(35, () -> {
            if (!cast.valid()) return;
            final Vec3 c = p.position();
            float dmg = (float) p.getAttributeValue(Attributes.ATTACK_DAMAGE) * 5.0f;
            lv.playSound(null, p.blockPosition(), SoundEvents.GENERIC_EXPLODE, SoundSource.PLAYERS, 2.0f, 0.5f);
            lv.playSound(null, p.blockPosition(), SoundEvents.WITHER_BREAK_BLOCK, SoundSource.PLAYERS, 2.0f, 0.6f);
            VoidVisuals.emit(lv,VoidVisuals.spark(),c.x,c.y+.65,c.z,8,.55,.42,.55,.04);
            AstralSeal.ECLIPSE.ground(lv,c,5.5);
            for (LivingEntity e : targets(p, c, 14.0)) {
                hurt(p, e, dmg);
                e.addEffect(new MobEffectInstance(MobEffects.WITHER, 200, 2), p);
                e.addEffect(new MobEffectInstance(MobEffects.MOVEMENT_SLOWDOWN,80,1,false,false,true),p);
                e.setDeltaMovement(0, 1.1, 0);
                e.hurtMarked = true;
            }
            EclipseForm.activate(p);
            CombatCast.Token form=CombatCast.capture(p);
            // Three expanding shockwaves replace 17 overlapping translucent rings.
            for (int stage=1; stage<=3; stage++) {
                int n=stage;
                Scheduler.later(n*3, () -> {
                    if (form==null || !form.valid()) return;
                    if(n==3)AstralSeal.ECLIPSE.ground(lv,c,14);
                    else VoidVisuals.ring(lv,c,n==1?6:10,.10+n*.025,0,24);
                });
            }
        });
    }
}

