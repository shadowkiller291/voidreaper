package fr.voidscythe;

import com.mojang.blaze3d.systems.RenderSystem;
import com.mojang.blaze3d.vertex.*;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.renderer.GameRenderer;
import net.minecraft.world.phys.Vec3;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.client.event.RenderLevelStageEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;
import org.joml.Matrix4f;
import java.util.ArrayDeque;

@Mod.EventBusSubscriber(modid=VoidMod.MOD_ID,value=Dist.CLIENT)
public final class ClientCuts {
    private record Stroke(CutPacket cut,long born){}
    private static final ArrayDeque<Stroke> strokes=new ArrayDeque<>();
    private static ClientLevel level;

    private static final java.util.Map<Integer,Long> hiddenUntil=new java.util.HashMap<>();
    private static boolean hidden(net.minecraft.world.entity.Entity entity){
        return entity!=null && entity.level()==level && level!=null
            && hiddenUntil.getOrDefault(entity.getId(),Long.MIN_VALUE)>level.getGameTime()
            && entity instanceof net.minecraft.world.entity.player.Player player && player.isAlive()
            && player.getMainHandItem().getItem() instanceof KatanaItem;
    }
    @SubscribeEvent(priority=net.minecraftforge.eventbus.api.EventPriority.HIGHEST)
    public static void player(net.minecraftforge.client.event.RenderPlayerEvent.Pre e){
        if(hidden(e.getEntity()))e.setCanceled(true);
    }
    @SubscribeEvent(priority=net.minecraftforge.eventbus.api.EventPriority.HIGHEST)
    public static void living(net.minecraftforge.client.event.RenderLivingEvent.Pre<?,?> e){
        if(hidden(e.getEntity()))e.setCanceled(true);
    }
    @SubscribeEvent(priority=net.minecraftforge.eventbus.api.EventPriority.HIGHEST)
    public static void hand(net.minecraftforge.client.event.RenderHandEvent e){
        if(hidden(Minecraft.getInstance().player))e.setCanceled(true);
    }
    static void add(CutPacket cut){
        var current=Minecraft.getInstance().level;
        if(current!=level){strokes.clear();hiddenUntil.clear();level=current;}
        if(level==null)return;
        if(cut.vanishId()>=0){
            ZankaiEcho.add(cut);
            if(Minecraft.getInstance().player!=null && cut.vanishId()==Minecraft.getInstance().player.getId())
                ZankaiScreen.strike(cut.heavy());
            long now=level.getGameTime();
            hiddenUntil.values().removeIf(t->t<=now);
            hiddenUntil.put(cut.vanishId(),now+(cut.heavy()?3:5));
        }
        if(strokes.size()>=64)strokes.removeFirst();
        strokes.addLast(new Stroke(cut,level.getGameTime()));
    }
    @SubscribeEvent public static void unload(net.minecraftforge.event.level.LevelEvent.Unload event){
        if(event.getLevel()==level){strokes.clear();hiddenUntil.clear();level=null;}
    }
    @SubscribeEvent public static void draw(RenderLevelStageEvent e){
        if(e.getStage()!=RenderLevelStageEvent.Stage.AFTER_PARTICLES || strokes.isEmpty()
                || Minecraft.getInstance().level!=level)return;
        long now=level.getGameTime();
        strokes.removeIf(s->now-s.born>=(s.cut.vanishId()==-3?4:s.cut.vanishId()==-4?7:s.cut.vanishId()==-2?3:9) || now<s.born);
        if(strokes.isEmpty())return;
        Matrix4f pose=e.getPoseStack().last().pose();
        Vec3 eye=e.getCamera().getPosition();
        RenderSystem.enableBlend();
        RenderSystem.defaultBlendFunc();
        RenderSystem.depthMask(false);
        RenderSystem.disableCull();
        RenderSystem.setShader(GameRenderer::getPositionColorShader);
        try{
            BufferBuilder out=Tesselator.getInstance().getBuilder();
            out.begin(VertexFormat.Mode.QUADS,DefaultVertexFormat.POSITION_COLOR);
            for(Stroke s:strokes){
                float age=now-s.born+e.getPartialTick();
                double fade=Math.min(1,(9-age)/6);
                Vec3 a=s.cut.start().subtract(eye), b=s.cut.end().subtract(eye);
                if(s.cut.vanishId()==-3||s.cut.vanishId()==-4){
                    twin(out,pose,a,b,age,s.cut.heavy(),s.cut.vanishId()==-3);
                    continue;
                }
                if(s.cut.vanishId()==-2){
                    wave(out,pose,a,b,age);
                    continue;
                }
                // +200% about the midpoint, in render space only.
                Vec3 half=b.subtract(a).scale(1.5);
                Vec3 center=a.lerp(b,.5);
                a=center.subtract(half);
                b=center.add(half);
                Vec3 normal=a.cross(b).normalize();
                Vec3 side=normal.scale((s.cut.heavy()?.57:.33)*fade);
                if(s.cut.vanishId()>=0 || s.cut.heavy())
                    fracture(out,pose,center,half.normalize(),normal,fade,s.cut.heavy());
                Vec3 tip=a.lerp(b,Math.min(1,.55+age*.55));
                Vec3 mid=a.lerp(tip,.5);
                ribbon(out,pose,a,tip,mid,side,0x126ad9,(int)(180*fade));
                ribbon(out,pose,a,tip,mid,side.scale(.59),0x38ddff,(int)(255*fade));
                ribbon(out,pose,a,tip,mid,side.scale(.32),0xfaffff,(int)(255*fade));
            }
            BufferUploader.drawWithShader(out.end());
        }finally{
            RenderSystem.enableCull();
            RenderSystem.depthMask(true);
            RenderSystem.disableBlend();
        }
    }
    // Model-space strokes for the twins. Gameplay collisions are evaluated separately by Finality.
    private static void twin(BufferBuilder out,Matrix4f pose,Vec3 a,Vec3 b,float age,boolean heavy,boolean beam){
        Vec3 axis=b.subtract(a).normalize(),mid=a.lerp(b,.5);
        Vec3 side=axis.cross(mid).normalize();
        if(side.lengthSqr()<.001)side=axis.cross(Math.abs(axis.y)>.9?new Vec3(1,0,0):new Vec3(0,1,0)).normalize();
        Vec3 depth=axis.cross(side).normalize();
        double alpha=Math.max(0,1-age/(beam?4:7));
        if(alpha<=0)return;
        if(beam){
            for(int i=0;i<6;i++){
                double angle=i*Math.PI/3+age*.21;
                Vec3 rim=side.scale(Math.cos(angle)).add(depth.scale(Math.sin(angle)));
                Vec3 next=side.scale(Math.cos(angle+Math.PI/3)).add(depth.scale(Math.sin(angle+Math.PI/3)));
                for(int layer=0;layer<2;layer++){
                    double r=(heavy?.11:.056)*(layer==0?1:.36)*alpha;
                    Vec3 l=rim.scale(r),h=next.scale(r);
                    quad(out,pose,a.add(l),b.add(l),b.add(h),a.add(h),layer==0?(heavy?0xe871ff:0x79cfff):0xfffaff,
                        (int)(alpha*(layer==0?88:245)));
                }
            }
            return;
        }
        double length=Math.min(2.5,a.distanceTo(b)*.76);
        double sweep=Math.min(1,(age+1)/2.5);
        for(int i=0;i<20;i++){
            double u=i*.1*sweep-1,v=(i+1)*.1*sweep-1;
            Vec3 from=mid.add(axis.scale(length*u)).add(depth.scale(.53*u*u)).add(side.scale(.36*u*u));
            Vec3 to=mid.add(axis.scale(length*v)).add(depth.scale(.53*v*v)).add(side.scale(.36*v*v));
            for(int j=0;j<3;j++){
                double width=(heavy?.43:.29)*(j==0?1:j==1?.44:.15)*alpha;
                Vec3 l=side.scale(width*(1-u*u)),r=side.scale(width*(1-v*v));
                quad(out,pose,from.subtract(l),from.add(l),to.add(r),to.subtract(r),
                    j==0?0x9b58ef:j==1?0xf9bdff:0xfffbe4,(int)(alpha*(j==0?116:245)));
            }
        }
        if(heavy)fracture(out,pose,mid,axis,side,alpha*.65,true);
    }
    private static void quad(BufferBuilder out,Matrix4f pose,Vec3 a,Vec3 b,Vec3 c,Vec3 d,int color,int alpha){
        for(Vec3 v:new Vec3[]{a,b,c,d})
            out.vertex(pose,(float)v.x,(float)v.y,(float)v.z).color(color>>16,(color>>8)&255,color&255,alpha).endVertex();
    }
    private static void wave(BufferBuilder out,Matrix4f pose,Vec3 a,Vec3 b,float age){
        Vec3 forward=b.subtract(a).normalize();
        Vec3 side=forward.cross(new Vec3(0,1,0)).normalize();
        if(side.lengthSqr()<.01)side=new Vec3(1,0,0);
        Vec3 up=side.cross(forward);
        Vec3 axis=side.scale(.82).add(up.scale(.57));
        Vec3 edge=up.scale(.82).subtract(side.scale(.57));
        Vec3 center=a.lerp(b,Math.min(1,age));
        double fade=Math.max(0,1-age/3);
        if(fade==0)return;
        for(int i=0;i<24;i++){
            double u=i/12.0-1,v=(i+1)/12.0-1;
            Vec3 from=center.add(axis.scale(2.1*u)).subtract(forward.scale(1.48*u*u));
            Vec3 to=center.add(axis.scale(2.1*v)).subtract(forward.scale(1.48*v*v));
            for(int layer=0;layer<3;layer++){
                int color=layer==0?0x1260ff:layer==1?0x49ffdd:0xf6ffff;
                double width=(layer==0?.32:layer==1?.135:.052)*fade;
                Vec3 rim=edge.add(forward.scale(.45));
                Vec3 l=rim.scale(width*(1-u*u)),r=rim.scale(width*(1-v*v));
                for(Vec3 q:new Vec3[]{from.subtract(l),from.add(l),to.add(r),to.subtract(r)})
                    out.vertex(pose,(float)q.x,(float)q.y,(float)q.z)
                        .color(color>>16,(color>>8)&255,color&255,(int)(fade*(layer==0?100:255))).endVertex();
            }
        }
    }
    // Angular branches with a dark core and a cyan lip, anchored to the cut plane.
    private static void fracture(BufferBuilder out,Matrix4f pose,Vec3 center,Vec3 axis,Vec3 normal,double fade,boolean heavy){
        for(int i=0;i<(heavy?8:4);i++){
            double angle=i*2.39996+.62;
            Vec3 dir=axis.scale(Math.cos(angle)).add(normal.scale(Math.sin(angle)));
            Vec3 across=axis.scale(-Math.sin(angle)).add(normal.scale(Math.cos(angle)));
            Vec3 a=center.add(axis.scale((i%3-1)*.52));
            for(int j=0;j<4;j++){
                double step=(heavy?1.06:.68)*(1-j*.12);
                Vec3 b=a.add(dir.scale(step)).add(across.scale(((i+j)%2==0?.34:-.22)*step));
                Vec3 mid=a.lerp(b,.5);
                Vec3 rim=across.scale((.095-j*.017)*fade);
                ribbon(out,pose,a,b,mid,rim,0x68edff,(int)(244*fade));
                ribbon(out,pose,a,b,mid,rim.scale(.62),0x100829,(int)(255*fade));
                a=b;
            }
        }
    }
    private static void ribbon(BufferBuilder out,Matrix4f pose,Vec3 a,Vec3 b,Vec3 mid,Vec3 side,int rgb,int alpha){
        for(Vec3 v:new Vec3[]{a,mid.add(side),b,mid.subtract(side)})
            out.vertex(pose,(float)v.x,(float)v.y,(float)v.z).color(rgb>>16,(rgb>>8)&255,rgb&255,alpha).endVertex();
    }
}
