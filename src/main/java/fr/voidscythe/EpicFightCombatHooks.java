package fr.voidscythe;

import com.mojang.logging.LogUtils;
import java.lang.reflect.Method;
import java.util.List;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.player.Player;
import org.slf4j.Logger;

/** Per-item bridge for shared WoM animations. No global edits to their phases, damage or assets. */
public final class EpicFightCombatHooks {
    private static final Logger LOG=LogUtils.getLogger();
    private static final String EF="yesman.epicfight.";
    private static final class Api {
        final Method owner=Class.forName(EF+"world.capabilities.entitypatch.EntityPatch").getMethod("getOriginal");
        final Method hand=Class.forName(EF+"api.animation.types.AttackAnimation$Phase").getMethod("getHand");
        final Method name=Class.forName(EF+"api.animation.types.StaticAnimation").getMethod("getRegistryName");
        Api() throws ReflectiveOperationException {}
    }
    private static volatile Api api;
    private static volatile boolean warned;
    private static synchronized Api initialize() throws ReflectiveOperationException {
        if(api==null)api=new Api();
        return api;
    }
    private static void warn(Exception ex){
        if(!warned){warned=true;LOG.warn("Astral Paradox combat bridge unavailable; native capability remains active",ex);}
    }
    private static Player mainHandOwner(Api a,Object patch,Object phase) throws ReflectiveOperationException {
        if(a.hand.invoke(phase)!=InteractionHand.MAIN_HAND)return null;
        Object owner=a.owner.invoke(patch);
        return owner instanceof Player p ? p:null;
    }
    public static boolean unlimitedSpear(Object animation,Object patch,Object phase){
        try{
            Api a=api;if(a==null)a=initialize();
            Player p=mainHandOwner(a,patch,phase);
            if(p==null||!(p.getMainHandItem().getItem() instanceof GungnirItem))return false;
            String id=String.valueOf(a.name.invoke(animation));
            // Never enable the zero-damage native Serment phase; its aggregate damage is handled once at contact.
            return id.startsWith("wom:biped/combat/napoleon_auto_")
                ||id.startsWith("voidscythe:biped/combat/gungnir_")
                ||id.equals("epicfight:biped/combat/spear_mount_attack");
        }catch(ReflectiveOperationException|RuntimeException ex){warn(ex);return false;}
    }
    public static List<Entity> sharedScythe(Object phase,Object patch,Object animation,float from,float to,float speed){
        try{
            Api a=api;if(a==null)a=initialize();
            Player p=mainHandOwner(a,patch,phase);
            if(p==null||!(p.getMainHandItem().getItem() instanceof VoidScytheItem))return null;
            String id=String.valueOf(a.name.invoke(animation));
            if(!id.startsWith("wom:biped/combat/agony_")&&!id.equals("epicfight:biped/combat/spear_mount_attack"))return null;
            return ScytheBlade.collide(patch,animation,from,to,speed);
        }catch(ReflectiveOperationException|RuntimeException ex){warn(ex);return null;}
    }
    private EpicFightCombatHooks(){}
}
