package fr.voidscythe;

import net.minecraft.server.level.ServerPlayer;
import net.minecraftforge.fml.ModList;
import com.mojang.logging.LogUtils;

/** Play authored clips with the same timing on every installation. */
final class FinalityMotion {
    private static final String EF="yesman.epicfight.";
    static boolean play(ServerPlayer p,int id){
        if(!ModList.get().isLoaded("epicfight"))return false;
        try{
            Class<?> type=Class.forName(EF+"world.capabilities.entitypatch.player.ServerPlayerPatch");
            Object patch=Class.forName(EF+"world.capabilities.EpicFightCapabilities")
                .getMethod("getEntityPatch",net.minecraft.world.entity.Entity.class,Class.class).invoke(null,p,type);
            if(patch==null)return false;
            var lookup=Class.forName(EF+"api.animation.AnimationManager").getMethod("byKey",String.class);
            Object clip=lookup.invoke(null,"voidscythe:biped/skill/finality_"+id);
            if(clip==null)return false;
            type.getMethod("playAnimationSynchronized",Class.forName(EF+"api.asset.AssetAccessor"),float.class)
                .invoke(patch,clip,0f);
            return true;
        }catch(ReflectiveOperationException|RuntimeException|LinkageError ex){
            LogUtils.getLogger().warn("Failed to start Finality move {}",id,ex);
            return false;
        }
    }
}
