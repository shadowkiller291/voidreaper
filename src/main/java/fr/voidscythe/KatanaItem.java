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
        String key="tooltip.voidscythe.jiku";
        for(String part:new String[]{".title",".combo",".guard",".innate",".bonus",".point","",".rules"})
            lines.add(Component.translatable(key+part));
        for(int i=0;i<4;i++){
            lines.add(Component.literal("§b"+ChronoRules.CODE[i]+" §7"+ChronoRules.NAMES[i]+" • ")
                .append(Component.translatable(key+"."+i)));
            lines.add(Component.literal("  §7").append(Component.translatable(key+"."+i+".effect"))
                .append(" • "+ChronoRules.CD[i]/20+" s"));
        }
    }
}
