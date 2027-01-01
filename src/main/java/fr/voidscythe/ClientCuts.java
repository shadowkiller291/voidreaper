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

    static void add(CutPacket cut){
        var current=Minecraft.getInstance().level;
        if(current!=level){strokes.clear();level=current;}
        if(level==null)return;
        if(strokes.size()>=64)strokes.removeFirst();
        strokes.addLast(new Stroke(cut,level.getGameTime()));
    }
    @SubscribeEvent public static void unload(net.minecraftforge.event.level.LevelEvent.Unload event){
        if(event.getLevel()==level){strokes.clear();level=null;}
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
                Vec3 side=a.cross(b).normalize().scale((s.cut.heavy()?.19:.11)*fade);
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
    private static void ribbon(BufferBuilder out,Matrix4f pose,Vec3 a,Vec3 b,Vec3 mid,Vec3 side,int rgb,int alpha){
        for(Vec3 v:new Vec3[]{a,mid.add(side),b,mid.subtract(side)})
            out.vertex(pose,(float)v.x,(float)v.y,(float)v.z).color(rgb>>16,(rgb>>8)&255,rgb&255,alpha).endVertex();
    }
}
