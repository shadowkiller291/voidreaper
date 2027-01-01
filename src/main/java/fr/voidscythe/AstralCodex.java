package fr.voidscythe;

import net.minecraft.world.*;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.*;
import net.minecraft.world.level.Level;
import net.minecraft.server.level.ServerPlayer;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.fml.DistExecutor;
import net.minecraftforge.fml.common.Mod;
import net.minecraftforge.event.entity.player.PlayerEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;

@Mod.EventBusSubscriber(modid=VoidMod.MOD_ID)
public final class AstralCodex extends Item {
    AstralCodex(){super(new Properties().stacksTo(1).rarity(Rarity.RARE).fireResistant());}
    @Override public InteractionResultHolder<ItemStack> use(Level world,Player player,InteractionHand hand){
        if(world.isClientSide)DistExecutor.unsafeRunWhenOn(Dist.CLIENT,()->CodexScreen::open);
        return InteractionResultHolder.sidedSuccess(player.getItemInHand(hand),world.isClientSide);
    }
    @SubscribeEvent public static void join(PlayerEvent.PlayerLoggedInEvent event){
        if(!(event.getEntity() instanceof ServerPlayer p))return;
        var data=p.getPersistentData();
        var tag=data.getCompound(Player.PERSISTED_NBT_TAG);
        if(tag.getBoolean("AstralGuideGiven"))return;
        var book=new ItemStack(VoidMod.GUIDE.get());
        if(!p.getInventory().contains(book) && !p.addItem(book)){
            var dropped=p.drop(book,false);
            if(dropped==null)return;
            dropped.setTarget(p.getUUID());
        }
        tag.putBoolean("AstralGuideGiven",true);
        data.put(Player.PERSISTED_NBT_TAG,tag);
    }
}
