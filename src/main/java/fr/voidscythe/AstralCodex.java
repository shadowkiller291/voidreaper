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
    @SubscribeEvent public static void crafted(PlayerEvent.ItemCraftedEvent e){
        if(!(e.getEntity() instanceof ServerPlayer p)||!e.getCrafting().is(VoidMod.GUIDE.get()))return;
        var lv=p.serverLevel();
        var at=p.position();
        ModNetwork.CHANNEL.send(net.minecraftforge.network.PacketDistributor.PLAYER.with(()->p),new CodexSpark());
        lv.playSound(null,p.blockPosition(),net.minecraft.sounds.SoundEvents.ENCHANTMENT_TABLE_USE,
            net.minecraft.sounds.SoundSource.PLAYERS,.8f,1.15f);
        for(int i=1;i<=24;i++){
            int t=i;
            Scheduler.later(i,()->{
                if(p.isRemoved()||p.serverLevel()!=lv)return;
                double r=1.15*(1-t/25.);
                for(int j=0;j<3;j++){
                    double a=t*.39+j*Math.PI*2/3;
                    lv.sendParticles(net.minecraft.core.particles.ParticleTypes.WITCH,
                        at.x+r*Math.cos(a),at.y+t*.076,at.z+r*Math.sin(a),1,0,0,0,0);
                }
                if(t==24)lv.sendParticles(net.minecraft.core.particles.ParticleTypes.END_ROD,at.x,at.y+1.8,at.z,18,.2,.2,.2,.07);
            });
        }
    }
}
