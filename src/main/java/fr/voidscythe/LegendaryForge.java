package fr.voidscythe;

import java.util.*;
import net.minecraft.world.item.*;
import net.minecraft.world.item.context.UseOnContext;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.*;
import net.minecraftforge.registries.RegistryObject;
import net.minecraftforge.fml.common.Mod;
import net.minecraftforge.event.TickEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.network.PacketDistributor;

@Mod.EventBusSubscriber(modid=VoidMod.MOD_ID)
public final class LegendaryForge {
    static final List<RegistryObject<Item>> parts=new ArrayList<>();
    static final List<RegistryObject<Item>> weapons=List.of(VoidMod.VOID_SCYTHE,VoidMod.GUNGNIR,VoidMod.BERSERKER,VoidMod.JIKU,VoidMod.BLADE,VoidMod.GUN);
    static void register(){
        for(var weapon:weapons){
            String name=weapon.getId().getPath();
            for(String suffix:List.of("_heart","_crystal","_essence"))
                parts.add(VoidMod.ITEMS.register(name+suffix,()->new Item(new Item.Properties().rarity(Rarity.RARE))));
            parts.add(VoidMod.ITEMS.register(name+"_sigil",()->new Sigil(weapon)));
        }
    }
    private static final String PENDING="AstralForging";
    private static final class Sigil extends Item {
        final RegistryObject<Item> weapon;
        Sigil(RegistryObject<Item> weapon){super(new Properties().rarity(Rarity.EPIC));this.weapon=weapon;}
        @Override public boolean isFoil(ItemStack s){return true;}
        @Override public void appendHoverText(ItemStack s,Level level,List<Component> lines,TooltipFlag flags){
            lines.add(Component.translatable("forge.tip"));
            if(weapon==VoidMod.JIKU)lines.add(Component.translatable("forge.egg"));
        }
        @Override public InteractionResult useOn(UseOnContext c){
            var lv=c.getLevel();var pos=c.getClickedPos();
            if(!lv.getBlockState(pos).is(Blocks.SMITHING_TABLE))return InteractionResult.PASS;
            if(lv.isClientSide)return InteractionResult.SUCCESS;
            if(!(c.getPlayer() instanceof ServerPlayer p))return InteractionResult.FAIL;
            if(p.getPersistentData().contains(PENDING))return InteractionResult.FAIL;
            for(int i=1;i<=3;i++)if(!lv.isEmptyBlock(pos.above(i))){
                p.displayClientMessage(Component.translatable("forge.space"),true);return InteractionResult.FAIL;
            }
            if(weapon==VoidMod.JIKU && !p.getOffhandItem().is(Items.DRAGON_EGG)){
                p.displayClientMessage(Component.translatable("forge.egg"),true);return InteractionResult.FAIL;
            }
            var tag=new net.minecraft.nbt.CompoundTag();
            tag.putString("weapon",weapon.getId().getPath());tag.putInt("ticks",240);
            p.getPersistentData().put(PENDING,tag);
            if(!p.isCreative())c.getItemInHand().shrink(1);
            ModNetwork.CHANNEL.send(PacketDistributor.NEAR.with(()->new PacketDistributor.TargetPoint(
                pos.getX(),pos.getY(),pos.getZ(),48,lv.dimension())),new ForgeCue(pos.immutable(),weapons.indexOf(weapon)));
            lv.playSound(null,pos,SoundEvents.BEACON_ACTIVATE,SoundSource.BLOCKS,1,.65f);
            return InteractionResult.CONSUME;
        }
    }
    @SubscribeEvent public static void clone(net.minecraftforge.event.entity.player.PlayerEvent.Clone e){
        var old=e.getOriginal().getPersistentData();
        if(old.contains(PENDING))e.getEntity().getPersistentData().put(PENDING,old.getCompound(PENDING).copy());
    }
    @SubscribeEvent public static void tick(TickEvent.PlayerTickEvent e){
        if(e.phase!=TickEvent.Phase.END || !(e.player instanceof ServerPlayer p)||!p.isAlive())return;
        var data=p.getPersistentData();
        if(!data.contains(PENDING))return;
        var tag=data.getCompound(PENDING);
        int t=tag.getInt("ticks")-1;
        tag.putInt("ticks",t);
        if(t>0)return;
        for(var w:weapons)if(w.getId().getPath().equals(tag.getString("weapon"))){
            var item=new ItemStack(w.get());
            if(!p.addItem(item))return;
            data.remove(PENDING);
            p.displayClientMessage(Component.translatable("forge.quote."+w.getId().getPath()).withStyle(net.minecraft.ChatFormatting.LIGHT_PURPLE),false);
            p.serverLevel().playSound(null,p.blockPosition(),SoundEvents.UI_TOAST_CHALLENGE_COMPLETE,SoundSource.PLAYERS,.75f,1);
            return;
        }
    }
}
