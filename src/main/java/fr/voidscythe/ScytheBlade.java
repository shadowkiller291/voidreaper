package fr.voidscythe;

import java.lang.reflect.Array;
import java.lang.reflect.Method;
import java.lang.reflect.Constructor;
import java.util.ArrayList;
import java.util.LinkedHashSet;
import java.util.List;
import net.minecraft.world.entity.Entity;

/** Five overlapping OBBs, in the same Tool_R coordinates as the rendered blade.
 * Each MultiOBB samples three poses through the existing attack window, not three damage pulses. */
public final class ScytheBlade {
    private static final String EF="yesman.epicfight.";
    // Half extents (x,y,z), then center (x,y,z), in blocks. From the actual OBJ + held transforms.
    // Tip, curved hook, middle, blade root, rear cutting spur.
    private static final double[][] BOXES={
        {.10,.13,.31, 0,-1.185,-.685},
        {.10,.19,.31, 0,-1.015,-.935},
        {.11,.24,.23, 0,-.715,-1.165},
        {.14,.40,.40, 0,-.215,-1.36},
        {.11,.28,.24, 0,.325,-1.25}
    };
    private ScytheBlade(){}
    private static final class Api {
        final Class<?> joint=Class.forName(EF+"api.animation.Joint");
        final Class<?> collider=Class.forName(EF+"api.collider.Collider");
        final Class<?> pair=Class.forName(EF+"api.animation.types.AttackAnimation$JointColliderPair");
        final Class<?> patch=Class.forName(EF+"world.capabilities.entitypatch.LivingEntityPatch");
        final Class<?> animation=Class.forName(EF+"api.animation.types.AttackAnimation");
        final Constructor<?> constructor=Class.forName(EF+"api.collider.MultiOBBCollider").getConstructor(int.class,
            double.class,double.class,double.class,double.class,double.class,double.class);
        final Method of=pair.getMethod("of",joint,collider);
        final Method collide=collider.getMethod("updateAndSelectCollideEntity",patch,animation,float.class,float.class,joint,float.class);
        final Method armature=patch.getMethod("getArmature");
        final Method rightTool=Class.forName(EF+"model.armature.types.ToolHolderArmature").getMethod("rightToolJoint");
        Api() throws ReflectiveOperationException {}
        Object[] colliders(double[][] boxes) throws ReflectiveOperationException {
            Object[] result=new Object[boxes.length];
            for(int i=0;i<boxes.length;i++){
                double[] b=boxes[i];
                result[i]=constructor.newInstance(3,b[0],b[1],b[2],b[3],b[4],b[5]);
            }
            return result;
        }
    }
    private static volatile Api api;
    private static synchronized Api api() throws ReflectiveOperationException {
        if(api==null)api=new Api();
        return api;
    }
    /** Local moves use Epic Fight's native union of colliders and phase deduplication. */
    static void attach(Object phases,Object tool) throws ReflectiveOperationException {
        attach(phases,tool,BOXES);
    }
    static void attach(Object phases,Object tool,double[][] boxes) throws ReflectiveOperationException {
        Api a=api();
        var field=phases.getClass().getComponentType().getField("colliders");
        for(int p=0;p<Array.getLength(phases);p++){
            Object[] colliders=a.colliders(boxes);
            Object pairs=Array.newInstance(a.pair,colliders.length);
            for(int i=0;i<colliders.length;i++)Array.set(pairs,i,a.of.invoke(null,tool,colliders[i]));
            field.set(Array.get(phases,p),pairs);
        }
    }
    // WoM's shared animations stay unchanged: the bridge samples OUR blade only for our equipped scythe.
    // A cached sweep per thread avoids mutable native collider state crossing an integrated server/client boundary.
    private static final ThreadLocal<Object[]> SWEEP=new ThreadLocal<>();
    public static List<Entity> collide(Object patch,Object animation,float from,float to,float speed)
        throws ReflectiveOperationException {
        return collide(patch,animation,from,to,speed,BOXES,SWEEP);
    }
    static List<Entity> collide(Object patch,Object animation,float from,float to,float speed,double[][] boxes,ThreadLocal<Object[]> cache)
        throws ReflectiveOperationException {
        Api a=api;
        if(a==null)a=api();
        Object tool=a.rightTool.invoke(a.armature.invoke(patch));
        if(tool==null)return null;
        Object[] colliders=cache.get();
        if(colliders==null){colliders=a.colliders(boxes);cache.set(colliders);}
        LinkedHashSet<Entity> unique=new LinkedHashSet<>();
        for(Object collider:colliders){
            Object hits=a.collide.invoke(collider,patch,animation,from,to,tool,speed);
            if(hits instanceof List<?> list)for(Object hit:list)if(hit instanceof Entity e)unique.add(e);
        }
        return new ArrayList<>(unique);
    }
}
