package fr.voidscythe;

import java.nio.file.Files;
import java.util.*;
import net.minecraft.server.level.ServerPlayer;
import net.minecraftforge.fml.ModList;
import com.mojang.logging.LogUtils;

/** Resolve installed WoM combat clips without bundling its assets. */
final class FinalityMotion {
    private static final String EF="yesman.epicfight.";
    private static List<String> sword=List.of(),gun=List.of();
    private static boolean scanned;
    private static void scan(){
        scanned=true;
        var file=ModList.get().getModFileById("wom");
        if(file==null)return;
        var root=file.getFile().findResource("assets","wom","animmodels","animations","biped","combat");
        if(!Files.isDirectory(root))return;
        try(var stream=Files.walk(root)){
            var ids=stream.filter(Files::isRegularFile).map(root::relativize)
                .map(p->p.toString().replace('\\','/')).filter(x->x.endsWith(".json")&&!x.contains("data/"))
                .map(x->"wom:biped/combat/"+x.substring(0,x.length()-5)).sorted().toList();
            sword=ids.stream().filter(x->x.matches(".*herrscher.*auto_?[1-5]")).toList();
            gun=ids.stream().filter(x->x.matches(".*ender_?blaster.*(shoot|shot|auto)(_?[1-5])?")).toList();
            LogUtils.getLogger().info("Finality WoM moves: sword={}, pistol={}",sword,gun);
        }catch(Exception ex){LogUtils.getLogger().warn("WoM move discovery failed",ex);}
    }
    static boolean shared(String id){return sword.contains(id)||gun.contains(id);}
    static boolean play(ServerPlayer p,int id){
        if(!ModList.get().isLoaded("epicfight"))return false;
        try{
            if(!scanned)scan();
            Class<?> type=Class.forName(EF+"world.capabilities.entitypatch.player.ServerPlayerPatch");
            Object patch=Class.forName(EF+"world.capabilities.EpicFightCapabilities")
                .getMethod("getEntityPatch",net.minecraft.world.entity.Entity.class,Class.class).invoke(null,p,type);
            if(patch==null)return false;
            var lookup=Class.forName(EF+"api.animation.AnimationManager").getMethod("byKey",String.class);
            List<String> pool=id<5?sword:id>=10&&id<15?gun:List.of();
            Object clip=null;
            if(!pool.isEmpty())try{clip=lookup.invoke(null,pool.get(id%5%pool.size()));}
            catch(ReflectiveOperationException ignored){}
            if(clip==null)clip=lookup.invoke(null,"voidscythe:biped/skill/finality_"+id);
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
