package fr.voidscythe;
import net.minecraft.core.particles.DustParticleOptions;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.phys.Vec3;
import org.joml.Vector3f;
import java.util.WeakHashMap;

/** Short-lived red/white impact effects, bounded globally per dimension. */
final class BerserkerFx {
    private static final DustParticleOptions CRIMSON=new DustParticleOptions(new Vector3f(.83f,.015f,.065f),.95f);
    private static final DustParticleOptions CORE=new DustParticleOptions(new Vector3f(1f,.32f,.38f),.55f);
    private static final WeakHashMap<ServerLevel,long[]> BUDGET=new WeakHashMap<>();
    private static int reserve(ServerLevel lv,int n){
        long[] s=BUDGET.computeIfAbsent(lv,k->new long[2]);
        if(s[0]!=lv.getGameTime()){s[0]=lv.getGameTime();s[1]=0;}
        n=(int)Math.min(n,40-s[1]);s[1]+=Math.max(0,n);return Math.max(0,n);
    }
    static void sparks(ServerLevel lv,Vec3 at,int count,double spread){
        int n=reserve(lv,count);if(n==0)return;
        lv.sendParticles(CRIMSON,at.x,at.y,at.z,n,spread,spread*.65,spread,.025);
    }
    static void impact(ServerLevel lv,Vec3 at,boolean heavy){
        sparks(lv,at,heavy?9:4,heavy?.36:.15);
        int n=reserve(lv,heavy?4:2);if(n>0)lv.sendParticles(CORE,at.x,at.y,at.z,n,.13,.16,.13,.05);
    }
    static void arc(ServerPlayer p,boolean heavy,boolean vertical){
        ServerLevel lv=p.serverLevel();Vec3 look=p.getLookAngle();Vec3 f=new Vec3(look.x,0,look.z).normalize();
        Vec3 right=new Vec3(f.z,0,-f.x);Vec3 origin=p.position().add(0,1.05,0);
        int n=reserve(lv,heavy?13:8);if(n<2)return;
        for(int i=0;i<n;i++){
            double a=-1.05+2.10*i/(n-1),r=heavy?1.65:1.15;
            Vec3 q=vertical?origin.add(f.scale(Math.cos(a)*r)).add(0,Math.sin(a)*r*.67,0)
                :origin.add(f.scale(Math.cos(a)*r)).add(right.scale(Math.sin(a)*r)).add(0,.15*Math.sin(a),0);
            lv.sendParticles(i%3==0?CORE:CRIMSON,q.x,q.y,q.z,1,0,0,0,0);
        }
    }
    static void ring(ServerPlayer p,boolean rage){
        ServerLevel lv=p.serverLevel();int n=reserve(lv,rage?16:10);if(n<3)return;
        Vec3 c=p.position().add(0,rage?.15:1.05,0);
        for(int i=0;i<n;i++){
            double a=i*Math.PI*2/n,r=rage?1.4:.75;
            lv.sendParticles(i%3==0?CORE:CRIMSON,c.x+Math.cos(a)*r,c.y,c.z+Math.sin(a)*r,1,0,0,0,0);
        }
    }
    private BerserkerFx(){}
}
