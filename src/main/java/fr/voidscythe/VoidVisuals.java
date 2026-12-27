package fr.voidscythe;

import net.minecraft.core.particles.DustParticleOptions;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.phys.Vec3;
import net.minecraftforge.event.TickEvent;
import net.minecraftforge.event.entity.living.LivingDamageEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;
import org.joml.Vector3f;
import java.util.WeakHashMap;

/** Sparse server-synchronized effects, with exact blade trails supplied by Epic Fight. */
@Mod.EventBusSubscriber(modid = VoidMod.MOD_ID)
public final class VoidVisuals {
    static final DustParticleOptions DARK = new DustParticleOptions(new Vector3f(.09f,.015f,.16f), 1.15f);
    static final DustParticleOptions VIOLET = new DustParticleOptions(new Vector3f(.57f,.17f,.96f), .85f);
    static final DustParticleOptions LIGHT = new DustParticleOptions(new Vector3f(.91f,.72f,1f), .7f);
    private static final WeakHashMap<ServerPlayer, Long> IMPACT = new WeakHashMap<>();
    private VoidVisuals() {}

    static void point(ServerLevel lv, double x, double y, double z, int i) {
        lv.sendParticles(i % 5 == 0 ? LIGHT : i % 2 == 0 ? VIOLET : DARK, x,y,z,1,0,0,0,0);
    }
    static void ring(ServerLevel lv, Vec3 c, double r, double y, double angle, int count) {
        int n = Math.min(32, Math.max(4,count));
        for (int i=0;i<n;i++) {
            double a=angle+i*2*Math.PI/n;
            point(lv,c.x+r*Math.cos(a),c.y+y,c.z+r*Math.sin(a),i);
        }
    }
    static void rift(ServerPlayer p, Vec3 dir, int tick) {
        ServerLevel lv=p.serverLevel();
        Vec3 center=p.position().add(0,1.05,0);
        Vec3 side=new Vec3(-dir.z,0,dir.x);
        for(int i=0;i<12;i++) {
            double t=i/11.0;
            Vec3 q=center.add(side.scale((t-.5)*3.1)).add(dir.scale(.6+Math.sin(t*Math.PI)*.8)).add(0,(t-.5)*1.5,0);
            point(lv,q.x,q.y,q.z,i+tick);
        }
    }
    static void vortex(ServerLevel lv, Vec3 c, int tick, double r) {
        for(int i=0;i<18;i++) {
            double f=i/17.0, a=tick*.31+f*4*Math.PI;
            double radius=r*(.18+.82*f);
            point(lv,c.x+Math.cos(a)*radius,c.y+.22*Math.sin(a*2),c.z+Math.sin(a)*radius,i);
        }
    }
    @SubscribeEvent public static void onDamage(LivingDamageEvent e) {
        if (!(e.getSource().getDirectEntity() instanceof ServerPlayer p)
                || !(p.getMainHandItem().getItem() instanceof VoidScytheItem) || e.getAmount()<=0) return;
        long now=p.serverLevel().getGameTime();
        if (IMPACT.getOrDefault(p,-100L)+2>now) return;
        IMPACT.put(p,now);
        var target=e.getEntity(); Vec3 c=target.position().add(0,target.getBbHeight()*.6,0);
        p.serverLevel().sendParticles(VIOLET,c.x,c.y,c.z,8,.27,.25,.27,.02);
        p.serverLevel().sendParticles(LIGHT,c.x,c.y,c.z,4,.18,.18,.18,.02);
        p.serverLevel().sendParticles(ParticleTypes.REVERSE_PORTAL,c.x,c.y,c.z,3,.18,.18,.18,.03);
    }
    @SubscribeEvent public static void onTick(TickEvent.PlayerTickEvent e) {
        if(e.phase!=TickEvent.Phase.END || !(e.player instanceof ServerPlayer p)
                || !(p.getMainHandItem().getItem() instanceof VoidScytheItem)) return;
        ServerLevel lv=p.serverLevel(); double t=p.tickCount*.29;
        boolean form=EclipseForm.active(p);
        if(p.tickCount%3==0) {
            int n=form?8:2+EchoFinisher.charges(p)/3;
            for(int i=0;i<n;i++) {
                double a=t+i*Math.PI*2/n;
                point(lv,p.getX()+Math.cos(a)*.78,p.getY()+.95+.55*Math.sin(a+t),p.getZ()+Math.sin(a)*.78,i);
            }
            if(form && p.tickCount%6==0) ring(lv,p.position(),1.15,.12,t,14);
        }
        if(p.isUsingItem() && p.getUseItem().getItem() instanceof VoidScytheItem && p.tickCount%2==0) {
            Vec3 f=p.getLookAngle().multiply(1,0,1).normalize();
            Vec3 s=new Vec3(-f.z,0,f.x);
            Vec3 c=p.position().add(f.scale(1.05)).add(0,1.12,0);
            for(int i=0;i<12;i++){
                double a=i*Math.PI/6+t,r=form?1.18:.97;
                Vec3 q=c.add(s.scale(Math.cos(a)*r)).add(0,Math.sin(a)*r,0);
                point(lv,q.x,q.y,q.z,i);
            }
        }
        if(p.isSprinting() && p.tickCount%4==0)
            lv.sendParticles(DARK,p.getX(),p.getY()+.15,p.getZ(),3,.2,.05,.2,.01);
    }
}
