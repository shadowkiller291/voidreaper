package fr.voidscythe;

import net.minecraft.core.BlockPos;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.*;
import net.minecraft.world.*;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.*;
import net.minecraft.world.item.enchantment.*;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.*;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.state.*;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.network.chat.Component;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.fml.DistExecutor;
import net.minecraftforge.network.PacketDistributor;
import net.minecraftforge.registries.*;

public final class AstralAltar extends Block implements EntityBlock {
    static final DeferredRegister<Block> BLOCKS=DeferredRegister.create(ForgeRegistries.BLOCKS,VoidMod.MOD_ID);
    static final DeferredRegister<SoundEvent> SOUNDS=DeferredRegister.create(ForgeRegistries.SOUND_EVENTS,VoidMod.MOD_ID);
    static final RegistryObject<Block> TABLE=BLOCKS.register("astral_altar",AstralAltar::new);
    static final RegistryObject<Item> ITEM=VoidMod.ITEMS.register("astral_altar",()->new BlockItem(TABLE.get(),new Item.Properties().rarity(Rarity.RARE)));
    static final RegistryObject<SoundEvent> TRACK=SOUNDS.register("final_boss",()->SoundEvent.createVariableRangeEvent(new ResourceLocation(VoidMod.MOD_ID,"final_boss")));
    static final RegistryObject<Item> DISC=VoidMod.ITEMS.register("final_boss",()->new RecordItem(14,TRACK,new Item.Properties().stacksTo(1).rarity(Rarity.EPIC),4601));
    static final DeferredRegister<BlockEntityType<?>> TYPES=DeferredRegister.create(ForgeRegistries.BLOCK_ENTITY_TYPES,VoidMod.MOD_ID);
    static final RegistryObject<BlockEntityType<Tome>> TOME=TYPES.register("astral_altar",()->BlockEntityType.Builder.of(Tome::new,TABLE.get()).build(null));
    static final class Tome extends BlockEntity {
        Tome(BlockPos pos,BlockState state){super(TOME.get(),pos,state);}
    }
    @Override public BlockEntity newBlockEntity(BlockPos pos,BlockState state){return new Tome(pos,state);}
    AstralAltar(){super(BlockBehaviour.Properties.copy(Blocks.ENCHANTING_TABLE).noOcclusion().lightLevel(s->10));}
    static Enchantment enchant(int i){
        return switch(i){case 0->Enchantments.SHARPNESS;case 1->Enchantments.UNBREAKING;default->Enchantments.MOB_LOOTING;};
    }
    static int kind(ItemStack s){
        for(int i=0;i<LegendaryForge.weapons.size();i++)if(s.is(LegendaryForge.weapons.get(i).get()))return i;
        return -1;
    }
    @Override public InteractionResult use(BlockState state,Level level,BlockPos pos,Player p,InteractionHand hand,BlockHitResult hit){
        if(hand!=InteractionHand.MAIN_HAND)return InteractionResult.PASS;
        if(level.isClientSide)DistExecutor.unsafeRunWhenOn(Dist.CLIENT,()->()->AltarScreen.open(pos));
        return InteractionResult.sidedSuccess(level.isClientSide);
    }
    static void apply(ServerPlayer p,BlockPos pos,int i){
        var lv=p.serverLevel();
        if(i<0||i>2||!p.isAlive()||p.isSpectator()||p.distanceToSqr(pos.getX()+.5,pos.getY()+.5,pos.getZ()+.5)>36
            ||!lv.hasChunkAt(pos)||!lv.getBlockState(pos).is(TABLE.get())||p.getCooldowns().isOnCooldown(ITEM.get()))return;
        ItemStack stack=p.getMainHandItem();
        int k=kind(stack);
        if(k<0)return;
        var ench=enchant(i);
        var map=EnchantmentHelper.getEnchantments(stack);
        int next=map.getOrDefault(ench,0)+1;
        if(next>ench.getMaxLevel()||map.keySet().stream().anyMatch(e->e!=ench&&!e.isCompatibleWith(ench))){
            p.displayClientMessage(Component.translatable("altar.invalid"),true);return;
        }
        var inv=p.getInventory();
        if(!p.isCreative()){
            if(p.experienceLevel<next*3||inv.countItem(Items.LAPIS_LAZULI)<next){
                p.displayClientMessage(Component.translatable("altar.cost",next*3,next),true);return;
            }
            int due=next;
            for(int j=0;j<inv.getContainerSize()&&due>0;j++){
                ItemStack s=inv.getItem(j);
                if(s.is(Items.LAPIS_LAZULI)){int take=Math.min(due,s.getCount());s.shrink(take);due-=take;}
            }
            p.giveExperienceLevels(-next*3);
        }
        map.put(ench,next);
        EnchantmentHelper.setEnchantments(map,stack);
        inv.setChanged();
        p.getCooldowns().addCooldown(ITEM.get(),80);
        p.displayClientMessage(ench.getFullname(next),true);
        lv.playSound(null,pos,SoundEvents.ENCHANTMENT_TABLE_USE,SoundSource.BLOCKS,1,.65f);
        ModNetwork.CHANNEL.send(PacketDistributor.NEAR.with(()->new PacketDistributor.TargetPoint(
            pos.getX(),pos.getY(),pos.getZ(),48,lv.dimension())),new ForgeCue(pos,k+6));
        Scheduler.later(68,()->{
            if(lv.hasChunkAt(pos)&&lv.getBlockState(pos).is(TABLE.get())){
                lv.sendParticles(net.minecraft.core.particles.ParticleTypes.END_ROD,pos.getX()+.5,pos.getY()+2,pos.getZ()+.5,50,.48,.48,.48,.14);
                lv.playSound(null,pos,SoundEvents.AMETHYST_BLOCK_CHIME,SoundSource.BLOCKS,1,1.3f);
            }
        });
    }
}
