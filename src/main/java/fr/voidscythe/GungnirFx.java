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
    private static final class Budget{long time=Long.MIN_VALUE,lastThunder=Long.MIN_VALUE/2;int count,large,bolts;}
    private static int reserve(ServerLevel lv,int count){
        Budget b=BUDGETS.computeIfAbsent(lv,k->new Budget());
        if(b.time!=lv.getGameTime()){b.time=lv.getGameTime();b.count=0;b.large=0;b.bolts=0;}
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
    private static boolean composite(ServerLevel lv,Vec3 at,Vec3 direction,double radius,int style){
        Budget b=BUDGETS.computeIfAbsent(lv,k->new Budget());
        if(b.time!=lv.getGameTime()){b.time=lv.getGameTime();b.count=0;b.large=0;b.bolts=0;}
        if(b.large>=4)return false;
        b.large++;
        // Positive dy retains the fracture packet; negative dy is a bounded visual-only glyph code.
        double payload=style==0?4.0+direction.y*.5:-(style*8+Math.max(.5,Math.min(6,radius)));
        lv.sendParticles(VoidParticles.GUNGNIR_FRACTURE.get(),at.x,at.y,at.z,0,
            direction.x,payload,direction.z,1);
        return true;
    }
    /** One directional sky-to-target bolt, no vanilla LightningBolt, no ambient damage/fire.
     * The owner never receives damage since actual damage is resolved only on selected enemies. */
    static void lightning(ServerLevel lv,Vec3 at,boolean strong){
        Budget b=BUDGETS.computeIfAbsent(lv,k->new Budget());
        if(b.time!=lv.getGameTime()){b.time=lv.getGameTime();b.count=0;b.large=0;b.bolts=0;}
        if(b.bolts>=16)return; // visual-only ceiling; does not limit actual strikes
        b.bolts++;
        if(strong&&lv.getGameTime()-b.lastThunder>=4){
            b.lastThunder=lv.getGameTime();
            lv.playSound(null,at.x,at.y,at.z,net.minecraft.sounds.SoundEvents.LIGHTNING_BOLT_IMPACT,
                net.minecraft.sounds.SoundSource.PLAYERS,.55f,1.35f);
        }
        lv.sendParticles(VoidParticles.GUNGNIR_FRACTURE.get(),at.x,at.y,at.z,0,
            0,-(40+(strong?5.5:2.6)),0,1);
    }
    static void fracture(ServerLevel lv,Vec3 at,Vec3 direction,double radius){
        if(composite(lv,at,direction,radius,0))shock(lv,at,5);
    }
    // One composite per cue, shared server budget; never create damage or lightning entities.
    static void ring(ServerLevel lv,Vec3 at,Vec3 direction,double radius){
        composite(lv,at,direction,radius,1);
    }
    static void streak(ServerLevel lv,Vec3 at,Vec3 direction,double radius){
        composite(lv,at,direction,radius,2);
    }
    static void sigil(ServerLevel lv,Vec3 at,Vec3 direction,double radius){
        composite(lv,at,direction,radius,3);
    }
    static void spiral(ServerLevel lv,Vec3 at,Vec3 direction,double radius){
        composite(lv,at,direction,radius,4);
    }
    private GungnirFx(){}
}
