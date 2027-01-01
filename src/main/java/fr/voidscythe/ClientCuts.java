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
        strokes.removeIf(s->now-s.born>=9 || now<s.born);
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
