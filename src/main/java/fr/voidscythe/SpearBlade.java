package fr.voidscythe;

import java.util.List;
import net.minecraft.world.entity.Entity;

/** Three overlapping blade volumes matching the rotated, 0.9-scale OBJ head.
 * The shaft behind the hand is not an attack collider. */
final class SpearBlade {
    // Half extents and center, Tool_R coordinates: head base, widest blade, tip.
    private static final double[][] BOXES={
        {.15,.105,.34, 0,0,-.22},
        {.16,.105,.34, 0,0,-.77},
        {.115,.070,.29, 0,0,-1.25}
    };
    private static final ThreadLocal<Object[]> SWEEP=new ThreadLocal<>();
    private SpearBlade(){}
    static void attach(Object phases,Object tool) throws ReflectiveOperationException {
        ScytheBlade.attach(phases,tool,BOXES);
    }
    static List<Entity> collide(Object patch,Object animation,float from,float to,float speed) throws ReflectiveOperationException{
        return ScytheBlade.collide(patch,animation,from,to,speed,BOXES,SWEEP);
    }
}
