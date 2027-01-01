package fr.voidscythe;

import com.mojang.logging.LogUtils;
import java.lang.reflect.Method;
import java.util.List;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.LivingEntity;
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
    private static final String MOUNT="epicfight:biped/combat/spear_mount_attack";
    private static boolean sharedSpear(String id){return id.startsWith("wom:biped/combat/napoleon_auto_")||id.equals(MOUNT);}
    private static boolean sharedAxe(String id){return id.startsWith("wom:biped/combat/torment_auto_")||id.equals("wom:biped/combat/torment_dash")||id.equals("wom:biped/combat/torment_airslam");}
    private static boolean sharedScythe(String id){return id.startsWith("wom:biped/combat/agony_")||id.equals(MOUNT);}
    public static int strikeLimit(Object animation,Object patch,Object phase){
        try{
            Api a=api;if(a==null)a=initialize();
            Player p=mainHandOwner(a,patch,phase);
            if(p==null)return 0;
            String id=String.valueOf(a.name.invoke(animation));
            boolean scythe=p.getMainHandItem().getItem() instanceof VoidScytheItem && sharedScythe(id);
            boolean spear=p.getMainHandItem().getItem() instanceof GungnirItem
                    && (sharedSpear(id)||id.startsWith("voidscythe:biped/combat/gungnir_"));
            // Never enable the zero-damage native Serment phase.
            if(p.getMainHandItem().getItem() instanceof BerserkerItem && sharedAxe(id))return 6;
            return CombatPolicy.sharedStrikeLimit(scythe,spear);
        }catch(ReflectiveOperationException|RuntimeException ex){warn(ex);return 0;}
    }
    private static List<Entity> removeProtected(Player owner,List<Entity> hits){
        if(hits==null||!(owner instanceof ServerPlayer p))return hits;
        return new java.util.ArrayList<>(hits.stream().filter(e->!(e instanceof LivingEntity living)||CombatTargets.direct(p,living)).toList());
    }
    public static List<Entity> sharedCollision(Object phase,Object patch,Object animation,float from,float to,float speed){
        try{
            Api a=api;if(a==null)a=initialize();
            Player p=mainHandOwner(a,patch,phase);
            if(p==null)return null;
            if(p instanceof ServerPlayer caster && Finality.mode(caster)>0 &&
                    (VoidMod.MOD_ID+":"+KatanaEpic.CONVERGENCE).equals(String.valueOf(a.name.invoke(animation))))
                return ChronoCombat.zankaiTargets(caster);
            if(p instanceof ServerPlayer owner && ChronoCombat.held(owner)
                    && (animation==KatanaEpic.zankaiAnimation ||
                        (VoidMod.MOD_ID+":"+KatanaEpic.INNATE).equals(String.valueOf(a.name.invoke(animation)))))
                return ChronoCombat.zankaiTargets(owner);
            String id=String.valueOf(a.name.invoke(animation));
            if(Finality.mode(p)>0 && FinalityMotion.shared(id))return new java.util.ArrayList<>();
            if(p.getMainHandItem().getItem() instanceof VoidScytheItem && sharedScythe(id))
                return removeProtected(p,ScytheBlade.collide(patch,animation,from,to,speed));
            if(p.getMainHandItem().getItem() instanceof GungnirItem && sharedSpear(id))
                return removeProtected(p,SpearBlade.collide(patch,animation,from,to,speed));
            if(p.getMainHandItem().getItem() instanceof BerserkerItem && sharedAxe(id))
                return removeProtected(p,BerserkerBlade.collide(patch,animation,from,to,speed));
            return null;
        }catch(ReflectiveOperationException|RuntimeException ex){warn(ex);return null;}
    }
    public static List<Entity> filterNative(Object phase,Object patch,List<Entity> hits){
        try{
            Api a=api;if(a==null)a=initialize();
            Player p=mainHandOwner(a,patch,phase);
            if(p==null||(!(p.getMainHandItem().getItem() instanceof VoidScytheItem)
                    && !(p.getMainHandItem().getItem() instanceof GungnirItem) && !(p.getMainHandItem().getItem() instanceof BerserkerItem)))return hits;
            return removeProtected(p,hits);
        }catch(ReflectiveOperationException|RuntimeException ex){warn(ex);return hits;}
    }
    /** Skip only Epic Fight's native damage-to-innate-resource listener, for Gungnir alone. */
    public static boolean suppressSpearDamageCharge(Object patch){
        try{
            Api a=api;if(a==null)a=initialize();
            return a.owner.invoke(patch) instanceof ServerPlayer p && (GungnirSkills.held(p) || ChronoCombat.held(p) || Finality.mode(p)>0);
        }catch(ReflectiveOperationException|RuntimeException ex){warn(ex);return false;}
    }
    private EpicFightCombatHooks(){}
}
