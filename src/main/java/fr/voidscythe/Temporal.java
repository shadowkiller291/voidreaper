package fr.voidscythe;

import net.minecraft.server.level.ServerPlayer;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.world.phys.Vec3;
import net.minecraft.nbt.CompoundTag;
import net.minecraftforge.event.entity.living.LivingHurtEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;

@Mod.EventBusSubscriber(modid=VoidMod.MOD_ID)
public final class Temporal {
    private static final String POINT="AstralTimePoint", STACK="AstralTimeCharge";
    static int charges(ServerPlayer p){return Math.max(0,Math.min(5,p.getPersistentData().getInt(STACK)));}
    static void gain(ServerPlayer p){p.getPersistentData().putInt(STACK,Math.min(5,charges(p)+1));}
    static void spend(ServerPlayer p){p.getPersistentData().remove(STACK);}
    @SubscribeEvent public static void bonus(LivingHurtEvent e){
        float factor=1;
        if(e.getSource().getDirectEntity() instanceof ServerPlayer p && ChronoCombat.held(p))factor+=.02f*charges(p);
        if(e.getEntity() instanceof ServerPlayer p && ChronoCombat.held(p))factor*=1-.02f*charges(p);
        if(factor!=1)e.setAmount(e.getAmount()*factor);
    }
    static boolean saved(ServerPlayer p){
        return p.level().dimension().location().toString().equals(p.getPersistentData().getCompound(POINT).getString("dim"));
    }
    static void save(ServerPlayer p){
        if(!safe(p,p.position())){
            p.displayClientMessage(Component.translatable("tooltip.voidscythe.jiku.unsafe"),true);return;
        }
        CompoundTag tag=new CompoundTag();
        tag.putString("dim",p.level().dimension().location().toString());
        tag.putDouble("x",p.getX());tag.putDouble("y",p.getY());tag.putDouble("z",p.getZ());
        tag.putFloat("yaw",p.getYRot());tag.putFloat("pitch",p.getXRot());tag.putFloat("hp",p.getHealth());
        p.getPersistentData().put(POINT,tag);
        p.displayClientMessage(Component.translatable("tooltip.voidscythe.jiku.saved"),true);
    }
    private static boolean safe(ServerPlayer p,Vec3 at){
        var lv=p.serverLevel();
        var box=p.getBoundingBox().move(at.subtract(p.position()));
        return lv.hasChunkAt(BlockPos.containing(at)) && lv.getWorldBorder().isWithinBounds(box)
            && lv.noCollision(p,box) && !lv.containsAnyLiquid(box) && !lv.noCollision(p,box.move(0,-.08,0));
    }
    static boolean load(ServerPlayer p){
        if(!saved(p))return false;
        var tag=p.getPersistentData().getCompound(POINT);
        Vec3 at=new Vec3(tag.getDouble("x"),tag.getDouble("y"),tag.getDouble("z"));
        var pos=BlockPos.containing(at);
        if(!p.serverLevel().getWorldBorder().isWithinBounds(pos))return false;
        p.serverLevel().getChunkAt(pos);
        if(!safe(p,at))return false;
        p.connection.teleport(at.x,at.y,at.z,tag.getFloat("yaw"),tag.getFloat("pitch"));
        p.setDeltaMovement(Vec3.ZERO);p.hurtMarked=true;p.fallDistance=0;
        p.setHealth(Math.min(p.getMaxHealth(),tag.getFloat("hp")));
        return true;
    }
}
