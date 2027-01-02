package fr.voidscythe;

import com.mojang.blaze3d.systems.RenderSystem;
import com.mojang.blaze3d.vertex.*;
import com.mojang.math.Axis;
import net.minecraft.client.renderer.GameRenderer;
import net.minecraft.world.phys.Vec3;
import org.joml.Matrix4f;

final class RitualSeal {
    static final int[] colors={0xc58aff,0xffdc65,0xff435f,0x68efff,0xff963a,0xff91ef};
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
    private void arc(double a,double span,double radius,int steps,double width){
        for(int i=0;i<steps;i++)
            line(a+span*i/steps,radius,a+span*(i+1)/steps,radius,width);
    }
    private void chamber(double a,double radius,double size){
        double x=radius*Math.cos(a),z=radius*Math.sin(a);
        for(int i=0;i<16;i++){
            double b=a+i*Math.PI/8,c=b+Math.PI/8;
            double u=x+size*Math.cos(b),v=z+size*Math.sin(b);
            double p=x+size*Math.cos(c),q=z+size*Math.sin(c);
            line(Math.atan2(v,u),Math.hypot(u,v),Math.atan2(q,p),Math.hypot(p,q),.009);
        }
    }
    private void twilight(float t,int layer){
        double turn=Math.PI*2;
        if(layer==0){
            // Six chambers light up in succession, then fire together.
            ring(.98);ring(.89);ring(.28);
            for(int i=0;i<6;i++){
                double a=i*turn/6;
                color=t>=32+i*22?0x84faff:0x9d68ff;
                chamber(a,.59,.185);
                arc(a-.37,.74,.825,10,.014);
                if(t>=32+i*22){
                    double charge=Math.min(1,(t-32-i*22)/15);
                    chamber(a,.59,.095*charge);
                    line(a,.32,a,.39,.018);
                }
                color=colors[5];
                line(a+.43,.89,a+.52,1.08,.014);
                line(a+.52,1.08,a+.61,.89,.014);
            }
        }else if(layer==1){
            color=0xd29aff;
            for(int i=0;i<4;i++){
                double a=i*turn/4;
                arc(a+.11,1.35,.93,21,.012);
                arc(a+.28,1.01,.83,14,.009);
                for(int j=-3;j<=3;j++)line(a+j*.055,.97,a+j*.055,j==0?1.13:1.04,.008);
                line(a-.19,.72,a,.49,.017);
                line(a,.49,a+.19,.72,.017);
            }
        }else{
            color=0x70edff;
            double gap=.16+.48*Math.max(0,Math.min(1,(185-t)/70));
            for(int i=0;i<4;i++){
                double a=i*turn/4;
                line(a,gap,a,.84,.014);
                arc(a-.47,.94,.71,14,.013);
                arc(a-.19,.38,gap,8,.01);
            }
            color=0xff91ef;
            ring(.12);
            if(t>=185)arc(0,turn,.12+(t-185)*.034,64,.014);
        }
    }
    private void glyph(int k,float t,int layer,boolean pistol){
        if(pistol){twilight(t,layer);return;}
        ring(1);ring(.955);ring(.76);
        if(k==5){
            ring(.44);ring(.19);
            for(int i=0;i<8;i++){double a=i*Math.PI/4;line(a,.48,a,.71,.016);line(a-.17,.58,a+.17,.58,.012);}
            return;
        }
        if(k==4){
            for(int i=0;i<6;i++){double a=i*Math.PI/3;line(a,.12,a+.52,.71,.016);line(a+.52,.71,a+.88,.37,.012);}
            ring(k==4?.31:.49);return;
        }
        if(k==0){
            for(int sign:new int[]{-1,1})for(int i=0;i<40;i++){
                double x=(i-20)*.036,y=x+.036;
                double z=sign*.39*(1-x*x/.5184),w=sign*.39*(1-y*y/.5184);
                line(Math.atan2(z,x),Math.hypot(x,z),Math.atan2(w,y),Math.hypot(y,w),.013);
            }
            ring(.27);ring(.22);line(1.57,.18,-1.57,.18,.035);
        }else if(k==1){
            ring(.34);ring(.42);
            for(int i=0;i<12;i++){
                double a=i*Math.PI/6;
                line(a-.15,.42,a,.735,.012);line(a,.735,a+.15,.42,.012);
                line(a,.19,a,.32,.018);
            }
        }else if(k==2){
            for(int sign:new int[]{-1,1}){
                double a=sign*1.57;
                line(a,.7,a+.82,.46,.025);line(a,.7,a-.82,.46,.025);
                line(a+.82,.46,a+.35,.32,.018);line(a-.82,.46,a-.35,.32,.018);
                line(a,.53,a,.11,.025);
                line(a+1.57,.69,a+1.05,.51,.025);
                line(a+1.57,.69,a+2.09,.51,.025);
            }
            ring(.15);
        }else{
            ring(.68);ring(.56);
            for(int i=0;i<12;i++)line(i*Math.PI/6,.56,i*Math.PI/6,.71,i%3==0?.025:.01);
            line(.8,.74,1.3,.32,.014);line(1.3,.32,.7,.21,.014);line(.7,.21,-2.4,.74,.014);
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
        draw(pose,p,t,k,false);
    }
    static void draw(PoseStack pose,Vec3 p,float t,int k,boolean forging){
        boolean pistol=forging && k==5;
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
                if(pistol){
                    float remaining=Math.max(0,185-t);
                    if(j>0){
                        pose.mulPose(Axis.YP.rotation(.68f));
                        pose.mulPose(Axis.XP.rotation(1.5707964f+(j==1?1:-1)*Math.min(.88f,remaining*.014f)));
                    }
                    pose.mulPose(Axis.YP.rotation((j==1?-1:1)*remaining*remaining*.00014f));
                }else pose.mulPose(Axis.YP.rotation((j==1?-1:1)*(k==3?Math.min(t,155):t)*(.018f+j*.013f)));
                float r=(2.05f-.33f*j)*Math.max(.001f,Math.min(1,(t-j*12)/32));
                if(k==0 && t>130)r*=Math.max(.025f,(185-t)/55);
                if(k==2)r*=1+.066f*(float)Math.sin(t*.524);
                if(t>185&&k!=0)r*=1+(t-185)*.016f;
                pose.scale(r,r,r);
                s.m=pose.last().pose();s.glyph(k,t,j,pistol);
                pose.popPose();
            }
            BufferUploader.drawWithShader(s.out.end());
        }finally{RenderSystem.enableCull();RenderSystem.depthMask(true);RenderSystem.disableBlend();}
    }
}
