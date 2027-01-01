package fr.voidscythe;

import com.mojang.blaze3d.systems.RenderSystem;
import com.mojang.blaze3d.vertex.*;
import com.mojang.math.Axis;
import net.minecraft.client.renderer.GameRenderer;
import net.minecraft.world.phys.Vec3;
import org.joml.Matrix4f;

final class RitualSeal {
    static final int[] colors={0xc58aff,0xffdc65,0xff435f,0x68efff};
    private final BufferBuilder out=Tesselator.getInstance().getBuilder();
    private Matrix4f m;
    private int color,alpha;
    private void vertex(double x,double z,int rgb,int a){
        out.vertex(m,(float)x,0,(float)z).color(rgb>>16,(rgb>>8)&255,rgb&255,a).endVertex();
    }
    private void line(double a,double r,double b,double s,double width){
        double x=r*Math.cos(a),z=r*Math.sin(a),u=s*Math.cos(b),v=s*Math.sin(b);
        double norm=Math.max(.0001,Math.hypot(u-x,v-z));
        double dx=(z-v)*width/norm,dz=(u-x)*width/norm;
        for(int i=0;i<2;i++){
            int c=i==0?color:0xffffff,opacity=i==0?alpha*2/3:alpha;
            double f=i==0?2.8:.62;
            vertex(x-dx*f,z-dz*f,c,opacity);vertex(x+dx*f,z+dz*f,c,opacity);
            vertex(u+dx*f,v+dz*f,c,opacity);vertex(u-dx*f,v-dz*f,c,opacity);
        }
    }
    private void ring(double radius){
        for(int i=0;i<72;i++)line(i*Math.PI/36,radius,(i+1)*Math.PI/36,radius,.009);
    }
    private void glyph(int k,float t,int layer){
        ring(1);ring(.955);ring(.76);
        int points=k==2?5:k==1?8:k==0?7:12;
        for(int i=0;i<points;i++){
            double a=2*Math.PI*i/points;
            line(a,.735,a+2*Math.PI*(k==2?2:3)/points,.735,.012);
        }
        for(int i=0;i<32;i++){
            double a=i*Math.PI/16;
            line(a,.79,a,.916,.009);
            line(a,.91,a+.054,.85,.009);
            if((i+layer)%3!=0)line(a,.81,a-.058,.875,.009);
            if(i%4==0)line(a,.97,a,1.12,.018);
        }
        if(k==3){
            double clock=-Math.min(155,t)*.15;
            line(0,0,clock,.89,.018);line(0,0,clock/12,.55,.022);
        }
    }
    static void draw(PoseStack pose,Vec3 p,float t,int k){
        var s=new RitualSeal();
        s.color=colors[k];
        s.alpha=(int)(245*Math.min(1,Math.min(t/20,(240-t)/25)));
        RenderSystem.enableBlend();RenderSystem.defaultBlendFunc();
        RenderSystem.depthMask(false);RenderSystem.disableCull();
        RenderSystem.setShader(GameRenderer::getPositionColorShader);
        try{
            s.out.begin(VertexFormat.Mode.QUADS,DefaultVertexFormat.POSITION_COLOR);
            for(int j=0;j<3;j++){
                pose.pushPose();
                double height=k==1?-1+j*1.52:k==2?-1.08+j*.08:j==0?-1.04:0;
                pose.translate(p.x,p.y+height,p.z);
                if(j>0 && (k==0||k==3)){
                    pose.mulPose(Axis.YP.rotation(t*.014f+j*1.57f));
                    pose.mulPose(Axis.XP.rotation(k==3?1.57f:1.04f));
                }
                pose.mulPose(Axis.YP.rotation((j==1?-1:1)*(k==3?Math.min(t,155):t)*(.018f+j*.013f)));
                float r=(2.05f-.33f*j)*Math.max(.001f,Math.min(1,(t-j*12)/32));
                if(k==0 && t>130)r*=Math.max(.025f,(185-t)/55);
                if(k==2)r*=1+.066f*(float)Math.sin(t*.524);
                if(t>185&&k!=0)r*=1+(t-185)*.016f;
                pose.scale(r,r,r);
                s.m=pose.last().pose();s.glyph(k,t,j);
                pose.popPose();
            }
            BufferUploader.drawWithShader(s.out.end());
        }finally{RenderSystem.enableCull();RenderSystem.depthMask(true);RenderSystem.disableBlend();}
    }
}
