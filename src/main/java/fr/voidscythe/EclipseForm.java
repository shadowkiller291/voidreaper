package fr.voidscythe;

import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.InteractionHand;
import net.minecraftforge.event.entity.living.LivingDeathEvent;
import net.minecraftforge.event.entity.player.PlayerEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;

/** Server-authoritative temporary item variant. Both items share the same progression and innate. */
@Mod.EventBusSubscriber(modid = VoidMod.MOD_ID)
public final class EclipseForm {
    static final int DURATION = 300;
    private static final String UNTIL = "VoidEclipseUntil";
    private static final String OWNER = "VoidEclipseOwner";
    private EclipseForm() {}

    static boolean isForm(ItemStack stack) {
        return stack.getItem() == VoidMod.ECLIPSE_SCYTHE.get();
    }

    private static long now(ServerPlayer p) { return p.serverLevel().getServer().overworld().getGameTime(); }

    static boolean active(ServerPlayer p) {
        ItemStack s = p.getMainHandItem();
        return isForm(s) && valid(p, s);
    }

    private static boolean valid(ServerPlayer p, ItemStack s) {
        var tag = s.getTag();
        return tag != null && tag.hasUUID(OWNER) && tag.getUUID(OWNER).equals(p.getUUID())
                && tag.getLong(UNTIL) > now(p) && tag.getLong(UNTIL) <= now(p) + DURATION
                && VoidScytheItem.getLevel(s) >= 200;
    }

    static void activate(ServerPlayer p) {
        ItemStack original = p.getMainHandItem();
        if (original.getItem() != VoidMod.VOID_SCYTHE.get() || VoidScytheItem.getLevel(original) < 200) return;
        EchoFinisher.Charge charge=EchoFinisher.captureCharge(p);
        ItemStack form = new ItemStack(VoidMod.ECLIPSE_SCYTHE.get());
        if (original.hasTag()) form.setTag(original.getTag().copy());
        form.getOrCreateTag().putLong(UNTIL, now(p) + DURATION);
        form.getOrCreateTag().putUUID(OWNER, p.getUUID());
        p.stopUsingItem();
        p.setItemInHand(InteractionHand.MAIN_HAND, form);
        EchoFinisher.transferCharge(p,form,charge);
        AstralEffects.eclipse(p);
        p.getInventory().setChanged();
        p.displayClientMessage(Component.literal("ÉCLIPSE • 15 secondes"), true);
    }

    static boolean restoreIfNeeded(ServerPlayer p, ItemStack s) {
        if (!isForm(s) || (p.isAlive() && p.getMainHandItem() == s && valid(p, s))) return false;
        return restore(p, s);
    }

    private static boolean restore(ServerPlayer p, ItemStack s) {
        if (!isForm(s)) return false;
        for (int i = 0; i < p.getInventory().getContainerSize(); i++) {
            if (p.getInventory().getItem(i) != s) continue;
            ItemStack normal = new ItemStack(VoidMod.VOID_SCYTHE.get());
            if (s.hasTag()) normal.setTag(s.getTag().copy());
            normal.getOrCreateTag().remove(UNTIL);
            normal.getOrCreateTag().remove(OWNER);
            boolean held=p.getMainHandItem()==s;
            EchoFinisher.Charge charge=held?EchoFinisher.captureCharge(p):null;
            if(held)p.stopUsingItem();
            p.getInventory().setItem(i, normal);
            if(held)EchoFinisher.transferCharge(p,normal,charge);
            p.getInventory().setChanged();
            return true;
        }
        return false;
    }

    private static void restoreAll(ServerPlayer p) {
        for (int i = 0; i < p.getInventory().getContainerSize(); i++) restore(p, p.getInventory().getItem(i));
    }

    @SubscribeEvent public static void logout(PlayerEvent.PlayerLoggedOutEvent e) {
        if (e.getEntity() instanceof ServerPlayer p) restoreAll(p);
    }
    @SubscribeEvent public static void dimension(PlayerEvent.PlayerChangedDimensionEvent e) {
        if (e.getEntity() instanceof ServerPlayer p) restoreAll(p);
    }
    @SubscribeEvent public static void death(LivingDeathEvent e) {
        if (e.getEntity() instanceof ServerPlayer p) restoreAll(p);
    }
}
