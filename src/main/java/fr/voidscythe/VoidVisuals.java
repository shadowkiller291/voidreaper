package fr.voidscythe;

import net.minecraft.core.particles.SimpleParticleType;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.phys.Vec3;
import net.minecraftforge.event.TickEvent;
import net.minecraftforge.event.entity.living.LivingDamageEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;
import java.util.WeakHashMap;

/** Sparse server-synchronized effects, with exact blade trails supplied by Epic Fight. */
@Mod.EventBusSubscriber(modid = VoidMod.MOD_ID)
public final class VoidVisuals {
    static SimpleParticleType spark(){return VoidParticles.SPARK.get();}
    private static final WeakHashMap<ServerPlayer, Long> IMPACT = new WeakHashMap<>();
    private VoidVisuals() {}

    // Server-side cap per dimension/tick, shared by every VoidReaper emitter.
    // Large ability markers have a separate allowance; cosmetic sparks cannot consume it.
    private static final WeakHashMap<ServerLevel, PacketBudget> PACKETS = new WeakHashMap<>();
    private static final class PacketBudget {
        long tick=Long.MIN_VALUE;
        int sparks, large;
    }
    static void emit(ServerLevel level, SimpleParticleType type, double x,double y,double z,
                     int count,double dx,double dy,double dz,double speed) {
        PacketBudget budget=PACKETS.computeIfAbsent(level, key -> new PacketBudget());
        long now=level.getGameTime();
        if(budget.tick!=now){budget.tick=now;budget.sparks=budget.large=0;}
        if(type==spark()){
            int permitted=Math.min(Math.max(1,count),64-budget.sparks);
            if(permitted<=0)return;
            budget.sparks+=permitted;
            count=permitted;
        }else{
            if(budget.large>=24)return;
            budget.large++;
        }
        level.sendParticles(type,x,y,z,count,dx,dy,dz,speed);
    }

    static void point(ServerLevel lv, double x, double y, double z, int i) {
        emit(lv,spark(),x,y,z,1,0,0,0,0);
    }
    static void ring(ServerLevel lv, Vec3 c, double r, double y, double angle, int count) {
        emit(lv,VoidParticles.RING.get(),c.x,c.y+y,c.z,0,Math.min(14,r),0,0,1);
    }
    static void rift(ServerPlayer p, Vec3 dir, int tick) {
        if (tick%2!=0) return;
        ServerLevel lv=p.serverLevel();
        Vec3 q=p.position().add(0,1.12,0).add(dir.scale(1.7));
        emit(lv,VoidParticles.RIFT.get(),q.x,q.y,q.z,0,.92,0,0,1);
    }
    static void vortex(ServerLevel lv, Vec3 c, int tick, double r) {
        // One packet with three compact sprites, instead of five separate particle packets.
        emit(lv,spark(),c.x,c.y,c.z,3,Math.min(.6,r*.22),.12,Math.min(.6,r*.22),.015);
    }
    @SubscribeEvent public static void onDamage(LivingDamageEvent e) {
        if (!(e.getSource().getDirectEntity() instanceof ServerPlayer p)
                || !(p.getMainHandItem().getItem() instanceof VoidScytheItem) || e.getAmount()<=0) return;
        long now=p.serverLevel().getGameTime();
        if (IMPACT.getOrDefault(p,-100L)+3>now) return;
        IMPACT.put(p,now);
        var target=e.getEntity(); Vec3 c=target.position().add(0,target.getBbHeight()*.6,0);
        emit(p.serverLevel(),spark(),c.x,c.y,c.z,3,.18,.16,.18,.04);
    }
    @SubscribeEvent public static void onTick(TickEvent.PlayerTickEvent e) {
        if(e.phase!=TickEvent.Phase.END || !(e.player instanceof ServerPlayer p)
                || !(p.getMainHandItem().getItem() instanceof VoidScytheItem)) return;
        ServerLevel lv=p.serverLevel(); double t=p.tickCount*.29;
        boolean form=EclipseForm.active(p);
        if(form && p.tickCount%10==0) {
            for(int i=0;i<1;i++) {
                double a=t+i*Math.PI;
                point(lv,p.getX()+Math.cos(a)*.95,p.getY()+.28,p.getZ()+Math.sin(a)*.95,i);
            }
        }
        if(p.isUsingItem() && p.getUseItem().getItem() instanceof VoidScytheItem && p.tickCount%5==0) {
            Vec3 f=p.getLookAngle().multiply(1,0,1).normalize();
            Vec3 s=new Vec3(-f.z,0,f.x);
            Vec3 c=p.position().add(f.scale(1.05)).add(0,1.12,0);
            for(int i=0;i<2;i++){
                double a=i*Math.PI+t,r=form?1.18:.97;
                Vec3 q=c.add(s.scale(Math.cos(a)*r)).add(0,Math.sin(a)*r,0);
                point(lv,q.x,q.y,q.z,i);
            }
        }
        if(p.isSprinting() && p.tickCount%8==0)
            emit(lv,spark(),p.getX(),p.getY()+.15,p.getZ(),1,.2,.05,.2,.01);
    }
}
