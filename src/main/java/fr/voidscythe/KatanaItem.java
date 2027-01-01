package fr.voidscythe;
import net.minecraft.network.chat.Component;
import net.minecraft.world.item.*;
import net.minecraft.world.*;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Level;
import java.util.List;

final class KatanaItem extends SwordItem {
    KatanaItem(){super(Tiers.NETHERITE,21,-1.8f,new Properties().durability(2000).fireResistant().rarity(Rarity.EPIC));}
    @Override public int getUseDuration(ItemStack s){return 72000;}
    @Override public UseAnim getUseAnimation(ItemStack s){return UseAnim.NONE;}
    @Override public InteractionResultHolder<ItemStack> use(Level level,Player p,InteractionHand hand){
        if(hand!=InteractionHand.MAIN_HAND || p.getCooldowns().isOnCooldown(this))return InteractionResultHolder.pass(p.getItemInHand(hand));
        p.startUsingItem(hand);
        return InteractionResultHolder.consume(p.getItemInHand(hand));
    }
    @Override public void appendHoverText(ItemStack s,Level level,List<Component> lines,TooltipFlag flags){
        lines.add(Component.literal("§b☾  The Moon that Severed Space-Time"));
        lines.add(Component.translatable("tooltip.voidscythe.jiku"));
        for(int i=0;i<4;i++)lines.add(Component.literal("§7"+ChronoRules.NAMES[i]+"  §b"+ChronoRules.CODE[i]));
        lines.add(Component.literal("§dZankai • Mutilation  §7|  300"));
    }
}
