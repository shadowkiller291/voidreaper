package fr.voidscythe;

import com.mojang.blaze3d.systems.RenderSystem;
import com.mojang.blaze3d.vertex.*;
import com.mojang.blaze3d.platform.TextureUtil;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.GameRenderer;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.client.event.RenderGuiEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;
import org.joml.Matrix4f;
import org.lwjgl.opengl.GL11;

@Mod.EventBusSubscriber(modid=VoidMod.MOD_ID,value=Dist.CLIENT)
public final class ZankaiScreen {
    private static final float[] angles={-.49f,.31f,-1.23f,.09f,.95f,-.21f,1.51f,-.82f,.55f,-.14f,1.19f,-.68f,.18f,-1.46f,.74f,-.36f,.42f};
    private static final double[] hits=new double[7];
    private static int count,texture=-1,width,height;
    private static boolean broken;
    private static double clock(){
        Minecraft mc=Minecraft.getInstance();
        return (double)mc.level.getGameTime()+mc.getFrameTime();
    }
    static void strike(boolean last){
        double now=clock();
        if(broken || count==7 || (count>0 && now-hits[count-1]>9))count=0;
        hits[count++]=now;
        broken=last;
    }
    @SubscribeEvent public static void leave(net.minecraftforge.event.level.LevelEvent.Unload event){
        if(!event.getLevel().isClientSide())return;
        count=0;
        if(texture!=-1){
            int id=texture;
            texture=-1;
            RenderSystem.recordRenderCall(()->TextureUtil.releaseTextureId(id));
        }
    }
    @SubscribeEvent public static void draw(RenderGuiEvent.Pre event){
        Minecraft mc=Minecraft.getInstance();
        if(count==0 || mc.level==null)return;
        double now=clock();
        float age=(float)(now-hits[count-1]);
        if(age<0 || age>=10 || mc.player==null || !mc.player.isAlive()
                || !(mc.player.getMainHandItem().getItem() instanceof KatanaItem)){count=0;return;}
        if(mc.screen!=null)return;
        var gui=event.getGuiGraphics();
        gui.flush();
        float w=gui.guiWidth(),h=gui.guiHeight(),r=(float)Math.hypot(w,h);
        float fade=Math.min(1,(10-age)/6);
        Matrix4f pose=gui.pose().last().pose();
        BufferBuilder buf=Tesselator.getInstance().getBuilder();
        RenderSystem.disableDepthTest();
        RenderSystem.enableBlend();
        RenderSystem.defaultBlendFunc();
        RenderSystem.disableCull();
        try{
            if(broken)shatter(buf,pose,w,h,age,fade);
            RenderSystem.setShader(GameRenderer::getPositionColorShader);
            buf.begin(VertexFormat.Mode.QUADS,DefaultVertexFormat.POSITION_COLOR);
            strip(buf,pose,w*.5f,h*.5f,1,0,w,h,0x080932,fade*(.09f+.035f*count));
            int total=broken?angles.length:count*2;
            for(int i=0;i<total;i++){
                float t=(float)(now-hits[Math.min(count-1,i/2)])-(i%2)*.55f;
                if(t<0)continue;
                float dx=(float)Math.cos(angles[i]),dy=(float)Math.sin(angles[i]);
                float offset=h*((i*7%17)-8)*.047f;
                float x=w*.5f-dy*offset,y=h*.5f+dx*offset;
                float progress=Math.min(1,.18f+t*.88f);
                float slide=(progress-1)*r*(i%2==0?1:-1);
                x+=dx*slide;y+=dy*slide;
                float core=Math.max(.48f,h*.0026f)*(1+2*Math.max(0,1-t/2));
                float a=fade*Math.max(.45f,1-t*.032f);
                strip(buf,pose,x,y,dx,dy,r*progress,core*11,0x5835ff,.14f*a);
                strip(buf,pose,x,y,dx,dy,r*progress,core*4,0x226bff,.64f*a);
                strip(buf,pose,x,y,dx,dy,r*progress,core*2,0x56eaff,.88f*a);
                strip(buf,pose,x,y,dx,dy,r*progress,core,0xf2ffff,a);
            }
            BufferUploader.drawWithShader(buf.end());
        }finally{
            RenderSystem.enableCull();
            RenderSystem.enableDepthTest();
            RenderSystem.disableBlend();
        }
    }
    private static void strip(BufferBuilder b,Matrix4f m,float x,float y,float dx,float dy,float len,float thick,int rgb,float alpha){
        for(int i=0;i<4;i++){
            float u=i<2?-len:len,v=i==0||i==3?-thick:thick;
            b.vertex(m,x+dx*u-dy*v,y+dy*u+dx*v,0).color(rgb>>16,(rgb>>8)&255,rgb&255,(int)(255*alpha)).endVertex();
        }
    }
    // Sample one frozen world frame. Fragments move independently without copying the HUD.
    private static double captured=Double.NEGATIVE_INFINITY;
    private static void shatter(BufferBuilder b,Matrix4f m,float w,float h,float age,float fade){
        var target=Minecraft.getInstance().getMainRenderTarget();
        int tw=target.viewWidth,th=target.viewHeight;
        if(tw<1 || th<1)return;
        if(texture==-1 || width!=tw || height!=th){
            if(texture==-1)texture=TextureUtil.generateTextureId();
            TextureUtil.prepareImage(texture,tw,th);
            GL11.glTexParameteri(GL11.GL_TEXTURE_2D,GL11.GL_TEXTURE_MIN_FILTER,GL11.GL_LINEAR);
            GL11.glTexParameteri(GL11.GL_TEXTURE_2D,GL11.GL_TEXTURE_MAG_FILTER,GL11.GL_LINEAR);
            width=tw;height=th;
            captured=Double.NEGATIVE_INFINITY;
        }
        if(captured!=hits[count-1]){
            RenderSystem.bindTexture(texture);
            GL11.glCopyTexSubImage2D(GL11.GL_TEXTURE_2D,0,0,0,0,0,tw,th);
            captured=hits[count-1];
        }
        RenderSystem.setShaderTexture(0,texture);
        RenderSystem.setShader(GameRenderer::getPositionTexColorShader);
        b.begin(VertexFormat.Mode.TRIANGLES,DefaultVertexFormat.POSITION_TEX_COLOR);
        // A shared jittered grid keeps adjacent edges joined at the instant of impact.
        for(int row=0;row<5;row++)for(int col=0;col<8;col++)for(int tri=0;tri<2;tri++){
            int id=(row*8+col)*2+tri;
            float seed=(float)Math.sin(id*75.17);
            float cx=w*(col+.5f)/8,cy=h*(row+.5f)/5;
            float travel=(.006f+.0022f*age*age)*(1.3f+seed*.65f);
            float angle=seed*age*.026f;
            float cos=(float)Math.cos(angle),sin=(float)Math.sin(angle);
            for(int k=0;k<3;k++){
                int ix=col+(tri==0?(k==1?1:0):(k==1?0:1));
                int iy=row+(tri==0?(k==2?1:0):(k==2?0:1));
                float u=(ix+(ix==0||ix==8?0:.32f*(float)Math.sin(ix*31+iy*17)))/8;
                float v=(iy+(iy==0||iy==5?0:.31f*(float)Math.cos(ix*23+iy*51)))/5;
                float x=u*w-cx,y=v*h-cy;
                float tx=cx+x*cos-y*sin+(cx-w*.5f)*travel;
                float ty=cy+x*sin+y*cos+(cy-h*.5f)*travel+age*age*.00044f*h;
                b.vertex(m,tx,ty,0).uv(u,1-v).color(188+id%4*20,220,255,(int)(230*fade)).endVertex();
            }
        }
        BufferUploader.drawWithShader(b.end());
    }
}
