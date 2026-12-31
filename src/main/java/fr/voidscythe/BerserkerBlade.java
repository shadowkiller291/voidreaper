package fr.voidscythe;
import java.util.List;
import net.minecraft.world.entity.Entity;
/** Tool_R collision for the actual long Berserker blade, shared by native and local animations.
 * No global change to WoM animation phases, hit limits, or other weapons. */
final class BerserkerBlade {
    static final double[][] BOXES={{.29,.10,.26,.25,0,-1.639},{.17,.09,.24,.52,0,-1.479}};
    private static final ThreadLocal<Object[]> SWEEP=new ThreadLocal<>();
    static List<Entity> collide(Object patch,Object animation,float from,float to,float speed) throws ReflectiveOperationException {
        return ScytheBlade.collide(patch,animation,from,to,speed,BOXES,SWEEP);
    }
    private BerserkerBlade(){}
}
