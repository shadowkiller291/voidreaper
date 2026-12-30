package fr.voidscythe;

import net.minecraft.network.protocol.Packet;
import net.minecraft.network.protocol.game.ClientGamePacketListener;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.projectile.ThrowableItemProjectile;
import net.minecraft.world.item.Item;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;
import net.minecraftforge.network.NetworkHooks;

/** A real projectile with no pickup or extra item creation. The owner retains their stack. */
public final class GungnirProjectile extends ThrowableItemProjectile {
    private Vec3 origin;
    public GungnirProjectile(EntityType<? extends GungnirProjectile> type,Level level){super(type,level);}
    public GungnirProjectile(ServerLevel level,ServerPlayer owner){
        super(VoidMod.GUNGNIR_PROJECTILE.get(),owner,level);
        origin=position();
        setNoGravity(true);
    }
    @Override protected Item getDefaultItem(){return VoidMod.GUNGNIR.get();}
    @Override protected float getGravity(){return 0f;}
    @Override public Packet<ClientGamePacketListener> getAddEntityPacket(){return NetworkHooks.getEntitySpawningPacket(this);}
    @Override public void tick(){
        if(!level().isClientSide){
            if(!(getOwner() instanceof ServerPlayer owner)){discard();return;}
            if(!GungnirSkills.validFlight(owner,this)){GungnirSkills.endFlight(owner,this);discard();return;}
            if(origin==null)origin=position();
            Vec3 next=position().add(getDeltaMovement());
            if(tickCount>=80 || origin.distanceToSqr(next)>GungnirRules.RANGE*GungnirRules.RANGE
                 || !level().hasChunkAt(BlockPos.containing(next))){GungnirSkills.endFlight(owner,this);discard();return;}
        }
        super.tick();
        if(!isRemoved() && getDeltaMovement().lengthSqr()>.001) setDeltaMovement(getDeltaMovement().normalize().scale(3.2));
        if(!level().isClientSide && !isRemoved() && tickCount%4==0)
            GungnirFx.sparks((ServerLevel)level(),position(),2,.06);
    }
    @Override protected boolean canHitEntity(Entity entity){
        if(!super.canHitEntity(entity))return false;
        if(!level().isClientSide && getOwner() instanceof ServerPlayer owner)
            return entity instanceof LivingEntity living && CombatTargets.area(owner,living);
        return true;
    }
    @Override protected void onHit(HitResult result){
        if(!level().isClientSide && getOwner() instanceof ServerPlayer owner){
            if(GungnirSkills.validFlight(owner,this))GungnirSkills.land(owner,this,result);
            GungnirSkills.endFlight(owner,this);
            discard();
        }
    }
}
