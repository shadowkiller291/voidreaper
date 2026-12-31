package fr.voidscythe;

import com.google.common.collect.ImmutableMultimap;
import com.google.common.collect.Multimap;
import net.minecraft.network.chat.Component;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResultHolder;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.ai.attributes.*;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.*;
import net.minecraft.world.level.Level;
import org.jetbrains.annotations.Nullable;
import java.util.List;
import java.util.UUID;

/** Compact, independent weapon. All attributes supplied only while mainhand-equipped. */
public final class BerserkerItem extends SwordItem {
    private static final UUID ARMOR=UUID.fromString("419082a3-37db-49af-a000-85b901b24320");
    private static final UUID AGILITY=UUID.fromString("419082a3-37db-49af-a000-85b901b24321");
    public BerserkerItem(Properties props){super(Tiers.NETHERITE,25,-2.5f,props);}
    @Override public Multimap<Attribute,AttributeModifier> getAttributeModifiers(EquipmentSlot slot,ItemStack stack){
        if(slot!=EquipmentSlot.MAINHAND)return ImmutableMultimap.of();
        return ImmutableMultimap.<Attribute,AttributeModifier>builder()
            .put(Attributes.ATTACK_DAMAGE,new AttributeModifier(BASE_ATTACK_DAMAGE_UUID,"Berserker attack",29,AttributeModifier.Operation.ADDITION))
            .put(Attributes.ATTACK_SPEED,new AttributeModifier(BASE_ATTACK_SPEED_UUID,"Berserker cadence",-2.5,AttributeModifier.Operation.ADDITION))
            .put(Attributes.ARMOR,new AttributeModifier(ARMOR,"Berserker defense",10,AttributeModifier.Operation.ADDITION))
            .put(Attributes.MOVEMENT_SPEED,new AttributeModifier(AGILITY,"Berserker agility",.08,AttributeModifier.Operation.MULTIPLY_TOTAL)).build();
    }
    @Override public Component getName(ItemStack stack){return Component.translatable(getDescriptionId(stack)).withStyle(s->s.withColor(0xE72A3D).withBold(true));}
    @Override public InteractionResultHolder<ItemStack> use(Level level,Player player,InteractionHand hand){
        if(hand!=InteractionHand.MAIN_HAND)return InteractionResultHolder.pass(player.getItemInHand(hand));
        player.startUsingItem(hand);return InteractionResultHolder.consume(player.getItemInHand(hand));
    }
    @Override public UseAnim getUseAnimation(ItemStack stack){return UseAnim.BLOCK;}
    @Override public int getUseDuration(ItemStack stack){return 72000;}
    private static Component line(String key,boolean title){return Component.translatable("tooltip.voidscythe.berserker."+key).withStyle(s->s.withColor(title?0xFF4153:0xCDB6BC).withBold(title));}
    @Override public void appendHoverText(ItemStack stack,@Nullable Level level,List<Component> tip,TooltipFlag flag){
        for(String k:new String[]{"title","stats","physical","assault","bleed","devastation","rage","innate","charge","hidden","lore"})tip.add(line(k,k.equals("title")||k.equals("innate")));
    }
}
