package fr.voidscythe;

import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.monster.Enemy;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraftforge.common.Tags;
import net.minecraftforge.event.entity.living.LivingDeathEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;

/**
 * Le niveau de la faux ne dépend plus de l'XP vanilla : elle se nourrit des âmes que son propriétaire fauche.
 * XP gagnée = vie max du mob (x1 monstres, x0,2 animaux, x5 boss). Courbe réglable ci-dessous.
 */
@Mod.EventBusSubscriber(modid = VoidMod.MOD_ID)
public final class VoidLeveling {
    private VoidLeveling() {}

    /** XP nécessaire pour passer du niveau `level` au suivant. */
    public static long xpToNext(int level) {
        return 20L + 3L * level + (long) (0.02 * level * level);
    }

    private static boolean hasScythe(Player p) {
        for (ItemStack s : p.getInventory().items) if (s.getItem() instanceof VoidScytheItem) return true;
        for (ItemStack s : p.getInventory().offhand) if (s.getItem() instanceof VoidScytheItem) return true;
        return false;
    }

    @SubscribeEvent
    public static void onKill(LivingDeathEvent e) {
        if (!(e.getSource().getEntity() instanceof ServerPlayer p)) return;
        LivingEntity dead = e.getEntity();
        if (dead instanceof Player || !hasScythe(p) || p.getServer() == null) return;

        VoidState st = VoidState.get(p.getServer());
        if (st.owner == null || !p.getUUID().equals(st.owner)) return;
        if (st.level >= VoidScytheItem.MAX_LEVEL) return;

        double mult = dead.getType().is(Tags.EntityTypes.BOSSES) ? 5.0 : (dead instanceof Enemy ? 1.0 : 0.2);
        long gain = Math.max(1L, Math.round(dead.getMaxHealth() * mult));
        addXp(p, st, gain);
    }

    public static void addXp(ServerPlayer p, VoidState st, long gain) {
        st.xp += gain;
        boolean up = false;
        while (st.level < VoidScytheItem.MAX_LEVEL && st.xp >= xpToNext(st.level)) {
            st.xp -= xpToNext(st.level);
            st.level++;
            up = true;
        }
        if (st.level >= VoidScytheItem.MAX_LEVEL) st.xp = 0;
        st.setDirty();

        String bar = st.level >= VoidScytheItem.MAX_LEVEL ? "NIVEAU MAX"
                : st.xp + " / " + xpToNext(st.level);
        p.displayClientMessage(Component.literal("+" + gain + " âme  •  " + bar).withStyle(ChatFormatting.DARK_PURPLE), true);
        if (up) {
            p.sendSystemMessage(Component.literal("✦ La Voidreaper atteint le NIVEAU " + st.level + " ✦")
                    .withStyle(ChatFormatting.LIGHT_PURPLE, ChatFormatting.BOLD));
            p.level().playSound(null, p.blockPosition(), SoundEvents.PLAYER_LEVELUP, SoundSource.PLAYERS, 1.0f, 0.6f);
        }
    }
}
