package fr.voidscythe;

import net.minecraft.core.particles.DustParticleOptions;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.phys.Vec3;
import org.joml.Vector3f;
import java.util.WeakHashMap;

/** Sparse auric effects, no lightning entities, no permanent aura or per-frame scans. */
final class GungnirFx {
    private static final DustParticleOptions GOLD=new DustParticleOptions(new Vector3f(1f,.68f,.13f),.65f);
    private static final WeakHashMap<ServerLevel,Budget> BUDGETS=new WeakHashMap<>();
    private static final class Budget{long time=Long.MIN_VALUE;int count;}
    private static int reserve(ServerLevel lv,int count){
        Budget b=BUDGETS.computeIfAbsent(lv,k->new Budget());
        if(b.time!=lv.getGameTime()){b.time=lv.getGameTime();b.count=0;}
        count=Math.min(count,32-b.count);
        if(count<=0)return 0;
        b.count+=count;return count;
    }
    static void sparks(ServerLevel lv,Vec3 at,int count,double spread){
        count=reserve(lv,count);if(count<=0)return;
        lv.sendParticles(GOLD,at.x,at.y,at.z,count,spread,spread*.55,spread,.01);
    }
    static void shock(ServerLevel lv,Vec3 at,int count){
        sparks(lv,at,count,.65);
        // Gold dust carries the visual; one small electric packet for the impact.
        int electric=reserve(lv,3);if(electric>0)lv.sendParticles(ParticleTypes.ELECTRIC_SPARK,at.x,at.y,at.z,electric,.18,.22,.18,.03);
    }
    private GungnirFx(){}
}
