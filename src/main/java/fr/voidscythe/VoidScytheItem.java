package fr.voidscythe;

import com.google.common.collect.ImmutableMultimap;
import com.google.common.collect.Multimap;
import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResultHolder;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.ai.attributes.Attribute;
import net.minecraft.world.entity.ai.attributes.AttributeModifier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.SwordItem;
import net.minecraft.world.item.Tiers;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.item.UseAnim;
import net.minecraft.world.level.Level;
import net.minecraft.nbt.CompoundTag;
import net.minecraftforge.common.ForgeMod;
import org.jetbrains.annotations.Nullable;

import java.util.List;
import java.util.UUID;

public class VoidScytheItem extends SwordItem {
    public static final int MAX_LEVEL = 200;
    public static final int TIER_STEP = 25;
    public static final int MAX_TIER = 8;

    private static final UUID ARMOR_ID = UUID.fromString("7c1f6b0e-3a52-4d0e-9a4b-0d3c51a0a001");
    private static final UUID SPEED_ID = UUID.fromString("7c1f6b0e-3a52-4d0e-9a4b-0d3c51a0a002");
    private static final UUID HEALTH_ID = UUID.fromString("7c1f6b0e-3a52-4d0e-9a4b-0d3c51a0a003");
    private static final UUID REACH_ID = UUID.fromString("7c1f6b0e-3a52-4d0e-9a4b-0d3c51a0a004");
    private static final UUID TOUGH_ID = UUID.fromString("7c1f6b0e-3a52-4d0e-9a4b-0d3c51a0a005");
    private static final UUID POWER_ID = UUID.fromString("7c1f6b0e-3a52-4d0e-9a4b-0d3c51a0a006");

    /** Bonus débloqués à chaque palier (cumulatifs). Index 0 = palier 1 (niveau 25). */
    public static final String[] TIER_TEXT = {
            "Soif du Néant : 5 % des dégâts infligés vous soignent",
            "Cœur du Vide : +2 cœurs • débloque Fente Abyssale",
            "Œil de l'Abîme : vision nocturne",
            "Ombre Fuyante : +5 % d'esquive, +2 de robustesse",
            "Peau de Néant : immunité au Wither, chute sans dégâts • débloque Singularité",
            "Souffle Éternel : régénération",
            "Faim Insatiable : +25 % de dégâts",
            "Souverain du Néant : aura de terreur • débloque Éclipse du Néant"
    };

    private static final UUID ECLIPSE_POWER = UUID.fromString("7c1f6b0e-3a52-4d0e-9a4b-0d3c51a0a007");
    private static final UUID ECLIPSE_SPEED = UUID.fromString("7c1f6b0e-3a52-4d0e-9a4b-0d3c51a0a008");
    private static final UUID ECLIPSE_ATTACK = UUID.fromString("7c1f6b0e-3a52-4d0e-9a4b-0d3c51a0a009");

    public VoidScytheItem(Properties props) {
        super(Tiers.NETHERITE, 0, -2.8f, props);
    }

    @Override
    public Component getName(ItemStack stack) {
        return Component.translatable(this.getDescriptionId(stack)).withStyle(style -> style.withColor(0xD6B0FF).withBold(true));
    }

    public static int getLevel(ItemStack stack) {
        CompoundTag nbt = stack.getTag();
        int lvl = nbt == null ? 1 : nbt.getInt("VoidLevel");
        return Math.max(1, Math.min(MAX_LEVEL, lvl));
    }

    public static int getTier(int level) {
        return Math.min(MAX_TIER, level / TIER_STEP);
    }

    /** Stats niveau 1 : attaque 25, défense 15, agilité 2 — elles montent avec le niveau. */
    @Override
    public Multimap<Attribute, AttributeModifier> getAttributeModifiers(EquipmentSlot slot, ItemStack stack) {
        if (slot != EquipmentSlot.MAINHAND) return ImmutableMultimap.of();
        int lvl = getLevel(stack);
        int tier = getTier(lvl);
        double attack = 25.0 + (lvl - 1) * 0.5;
        double armor = 15.0 + (lvl - 1) * 0.05;

        ImmutableMultimap.Builder<Attribute, AttributeModifier> b = ImmutableMultimap.builder();
        b.put(Attributes.ATTACK_DAMAGE, new AttributeModifier(BASE_ATTACK_DAMAGE_UUID, "Weapon modifier", attack - 1.0, AttributeModifier.Operation.ADDITION));
        b.put(Attributes.ATTACK_SPEED, new AttributeModifier(BASE_ATTACK_SPEED_UUID, "Weapon modifier", -2.8, AttributeModifier.Operation.ADDITION));
        b.put(Attributes.ARMOR, new AttributeModifier(ARMOR_ID, "Void defense", armor, AttributeModifier.Operation.ADDITION));
        b.put(Attributes.MOVEMENT_SPEED, new AttributeModifier(SPEED_ID, "Void agility", 0.02, AttributeModifier.Operation.MULTIPLY_TOTAL));
        b.put(ForgeMod.ENTITY_REACH.get(), new AttributeModifier(REACH_ID, "Void reach", 1.0, AttributeModifier.Operation.ADDITION));
        if (tier >= 2) b.put(Attributes.MAX_HEALTH, new AttributeModifier(HEALTH_ID, "Void vitality", 4.0, AttributeModifier.Operation.ADDITION));
        if (tier >= 4) b.put(Attributes.ARMOR_TOUGHNESS, new AttributeModifier(TOUGH_ID, "Void toughness", 2.0, AttributeModifier.Operation.ADDITION));
        if (tier >= 7) b.put(Attributes.ATTACK_DAMAGE, new AttributeModifier(POWER_ID, "Void power", 0.25, AttributeModifier.Operation.MULTIPLY_TOTAL));
        if (EclipseForm.isForm(stack)) {
            b.put(Attributes.ATTACK_DAMAGE, new AttributeModifier(ECLIPSE_POWER, "Eclipse power", .25, AttributeModifier.Operation.MULTIPLY_TOTAL));
            b.put(Attributes.MOVEMENT_SPEED, new AttributeModifier(ECLIPSE_SPEED, "Eclipse agility", .15, AttributeModifier.Operation.MULTIPLY_TOTAL));
            b.put(Attributes.ATTACK_SPEED, new AttributeModifier(ECLIPSE_ATTACK, "Eclipse haste", .20, AttributeModifier.Operation.MULTIPLY_TOTAL));
        }
        return b.build();
    }

    @Override
    public void inventoryTick(ItemStack stack, Level level, Entity entity, int slot, boolean selected) {
        if (level.isClientSide || !(entity instanceof ServerPlayer p)) return;
        if (EclipseForm.restoreIfNeeded(p, stack)) return;
        VoidState st = VoidState.get(p.getServer());
        int lvl = Math.max(1, Math.min(MAX_LEVEL, st.level));
        long need = VoidLeveling.xpToNext(lvl);
        CompoundTag nbt = stack.getOrCreateTag();
        if (nbt.getLong("VoidXp") != st.xp) nbt.putLong("VoidXp", st.xp);
        if (nbt.getLong("VoidNext") != need) nbt.putLong("VoidNext", need);
        int old = nbt.getInt("VoidLevel");
        if (old != lvl) {
            nbt.putInt("VoidLevel", lvl);
            if (old > 0 && getTier(lvl) > getTier(old)) {
                for (int t = getTier(old) + 1; t <= getTier(lvl); t++) {
                    p.sendSystemMessage(Component.literal("✦ ÉVEIL " + t + " ✦ " + TIER_TEXT[t - 1])
                            .withStyle(ChatFormatting.AQUA));
                }
            }
        }
        if (!nbt.getBoolean("Unbreakable")) nbt.putBoolean("Unbreakable", true);
        // Compétence « cacher » : accroupi avec la faux en main = invisible
        if (selected && p.isShiftKeyDown()) {
            p.addEffect(new MobEffectInstance(MobEffects.INVISIBILITY, 40, 0, true, false));
        }
    }

    /** Magie : le néant ronge la cible. */
    @Override
    public boolean hurtEnemy(ItemStack stack, LivingEntity target, LivingEntity attacker) {
        target.addEffect(new MobEffectInstance(MobEffects.WITHER, 100, 1), attacker);
        return super.hurtEnemy(stack, target, attacker);
    }

    // Garde du néant : clic droit maintenu = posture de garde, dégâts reçus -50 % (voir VoidEvents)
    @Override
    public InteractionResultHolder<ItemStack> use(Level level, Player player, InteractionHand hand) {
        player.startUsingItem(hand);
        return InteractionResultHolder.consume(player.getItemInHand(hand));
    }

    @Override
    public UseAnim getUseAnimation(ItemStack stack) { return UseAnim.BLOCK; }

    @Override
    public int getUseDuration(ItemStack stack) { return 72000; }

    // Pas d'animation de "re-équipement" quand le niveau change
    @Override
    public boolean shouldCauseReequipAnimation(ItemStack oldStack, ItemStack newStack, boolean slotChanged) {
        return slotChanged || oldStack.getItem() != newStack.getItem();
    }

    @Override
    public boolean shouldCauseBlockBreakReset(ItemStack oldStack, ItemStack newStack) {
        return oldStack.getItem() != newStack.getItem();
    }

    private static net.minecraft.network.chat.MutableComponent cosmicRule() {
        int[] colors = {0x3D264F, 0x8050BA, 0xBB91EE, 0xEEE0FF, 0xBB91EE, 0x8050BA, 0x3D264F};
        String[] parts = {"· ⋆ ──", "── ✧ ──", "── ", "◈", " ──", "── ✧ ──", "── ⋆ ·"};
        var line = Component.empty();
        for (int i=0;i<parts.length;i++) {
            final int color=colors[i];
            line.append(Component.literal(parts[i]).withStyle(style -> style.withColor(color)));
        }
        return line;
    }

    private static Component cosmicText(String text, int color, boolean italic) {
        return Component.literal(text).withStyle(style -> style.withColor(color).withItalic(italic));
    }

    @Override
    public void appendHoverText(ItemStack stack, @Nullable Level level, List<Component> tip, TooltipFlag flag) {
        int lvl = getLevel(stack);
        int tier = getTier(lvl);
        tip.add(Component.translatable("tooltip.voidscythe.subtitle").withStyle(style -> style.withColor(0xB99AE7).withItalic(true)));
        tip.add(cosmicText("無極深淵  ·  ASTRAL PARADOX", 0xA083D2, false));
        tip.add(cosmicRule());
        if (EclipseForm.isForm(stack)) tip.add(Component.literal("Éclipse • +25 % dégâts • +15 % vitesse • +20 % vitesse d’attaque").withStyle(ChatFormatting.LIGHT_PURPLE));
        tip.add(cosmicText("Écho du Vide • 6 cibles • 20 touches / charge", 0xC5A3FF, false));
        tip.add(cosmicText("10 charges max • Retournée à 10/10", 0x9775D6, false));
        tip.add(cosmicText("✦ Arme universelle • Exemplaire unique ✦", 0xCDB5FF, false));
        tip.add(Component.literal("Niveau " + lvl + " / " + MAX_LEVEL + "  —  Palier " + tier + " / " + MAX_TIER).withStyle(ChatFormatting.GOLD));
        CompoundTag tg = stack.getTag();
        if (lvl < MAX_LEVEL && tg != null) {
            tip.add(Component.literal("Âmes absorbées : " + tg.getLong("VoidXp") + " / " + tg.getLong("VoidNext")).withStyle(ChatFormatting.DARK_AQUA));
        }
        tip.add(Component.empty());
        tip.add(Component.translatable("tooltip.voidscythe.lore1").withStyle(style -> style.withColor(0xD7BDFF).withItalic(true)));
        tip.add(Component.translatable("tooltip.voidscythe.lore2").withStyle(style -> style.withColor(0xA891CD).withItalic(true)));
        tip.add(cosmicRule());
        tip.add(cosmicText("✦ Pouvoirs", 0xD4B4FF, false));
        tip.add(Component.literal(" ▸ Morsure du Néant : le Wither ronge chaque cible").withStyle(ChatFormatting.GRAY));
        tip.add(Component.literal(" ▸ Pas de Spectre : 10 % d'esquive").withStyle(ChatFormatting.GRAY));
        tip.add(Component.literal(" ▸ Voile d'Ombre : accroupi, vous disparaissez").withStyle(ChatFormatting.GRAY));
        tip.add(Component.literal(" ▸ Garde de l'Abîme : clic droit, -50 % de dégâts").withStyle(ChatFormatting.GRAY));
        tip.add(Component.empty());
        tip.add(cosmicText("✧ Techniques (Z / X / C / V)", 0xD4B4FF, false));
        tip.add(Component.literal(" ▸ Ronde des Âmes  [niv. 1]").withStyle(ChatFormatting.GRAY));
        tip.add(Component.literal(" ▸ Fente Abyssale  [niv. 50]").withStyle(lvl >= 50 ? ChatFormatting.GRAY : ChatFormatting.DARK_GRAY));
        tip.add(Component.literal(" ▸ Singularité  [niv. 125]").withStyle(lvl >= 125 ? ChatFormatting.GRAY : ChatFormatting.DARK_GRAY));
        tip.add(Component.literal(" ▸ ÉCLIPSE DU NÉANT  [niv. 200] • forme 15 s").withStyle(lvl >= 200 ? ChatFormatting.DARK_RED : ChatFormatting.DARK_GRAY, ChatFormatting.BOLD));
        tip.add(Component.literal(" Combos souris : D,G Ronde • G,G,D Fente • D,D,G Singularité • G,D,G,D Éclipse").withStyle(ChatFormatting.DARK_GRAY));
        tip.add(Component.empty());
        tip.add(cosmicText("⋆ Éveils (tous les 25 niveaux)", 0xD4B4FF, false));
        for (int t = 1; t <= MAX_TIER; t++) {
            boolean ok = tier >= t;
            tip.add(Component.literal(" " + (ok ? "✔" : "✘") + " " + (t * TIER_STEP) + " — " + TIER_TEXT[t - 1])
                    .withStyle(ok ? ChatFormatting.GREEN : ChatFormatting.DARK_GRAY));
        }
        tip.add(Component.empty());
        tip.add(cosmicRule());
        tip.add(cosmicText("Nul ne peut la dérober. Nul ne peut la perdre.", 0x9B83B6, true));
    }
}

