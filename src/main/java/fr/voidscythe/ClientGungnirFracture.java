package fr.voidscythe;

import com.mojang.blaze3d.vertex.VertexConsumer;
import net.minecraft.client.Camera;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.particle.ParticleRenderType;
import net.minecraft.client.particle.SpriteSet;
import net.minecraft.client.particle.TextureSheetParticle;
import net.minecraft.util.Mth;
import net.minecraft.world.phys.Vec3;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.client.event.RegisterParticleProvidersEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;

/** One transient particle draws the entire rupture. No screen shader or spawned entities. */
@Mod.EventBusSubscriber(modid=VoidMod.MOD_ID,bus=Mod.EventBusSubscriber.Bus.MOD,value=Dist.CLIENT)
public final class ClientGungnirFracture {
    private ClientGungnirFracture(){}
    @SubscribeEvent public static void register(RegisterParticleProvidersEvent e){
        e.registerSpriteSet(VoidParticles.GUNGNIR_FRACTURE.get(),sprites->(type,level,x,y,z,dx,dy,dz)->
            ClientFxBudget.spawn(dy<=-40?3:1,x,y,z,decodedRadius(dy))?new Fracture(level,x,y,z,dx,dy,dz,sprites):null);
    }
    private static double decodedRadius(double dy){return dy>=0?3.55:Math.abs(dy)%8;}
    private static final class Fracture extends TextureSheetParticle {
        final float[][] segments;
        final float radius;
        final int mode;
        final float forwardX,forwardZ;
        final float aimX,aimY,aimZ,upX,upY,upZ;
        Fracture(ClientLevel level,double x,double y,double z,double dx,double dy,double dz,SpriteSet sprites){
            super(level,x,y,z);
            mode=dy>=0?0:Math.min(5,Math.max(1,(int)(-dy/8)));
            segments=mode==0?new float[108][8]:mode==5?new float[18][8]:new float[0][];
            radius=(float)Mth.clamp(decodedRadius(dy),.5,6);
            double len=Math.sqrt(dx*dx+dz*dz);
            if(len<.001){dx=0;dz=1;len=1;}
            float fx=(float)(dx/len),fz=(float)(dz/len),sx=-fz,sz=fx;
            forwardX=fx;forwardZ=fz;
            aimY=mode==0?(float)Mth.clamp((dy-4.0)*2,-1,1):0;
            float horizontal=(float)Math.sqrt(Math.max(0,1-aimY*aimY));
            aimX=fx*horizontal;aimZ=fz*horizontal;
            upX=-fx*aimY;upY=horizontal;upZ=-fz*aimY;
            lifetime=mode==0?10:mode==3?12:mode==5?7:9;hasPhysics=false;gravity=0;xd=yd=zd=0;
            setSprite(sprites.get(0,1));quadSize=radius*2.7f;
            if(mode==5){buildBolt();return;}
            if(mode!=0)return;
            // Ten layers of ten alternating diagonal cuts along the aim cone.
            // One coherent golden fracture, not one particle system per victim.
            for(int i=0;i<100;i++){
                float depth=(i%10+.5f)/10f;
                float along=(depth-.5f)*6.7f;
                float spread=(.30f+depth*2.15f)*(float)Math.sqrt((i/10+.5)/10.0);
                float theta=(float)(i*2.39996323);
                float h=(float)Math.cos(theta)*spread,v=(float)Math.sin(theta)*spread;
                float cx=aimX*along+sx*h+upX*v,cy=aimY*along+upY*v,cz=aimZ*along+sz*h+upZ*v;
                float sign=i%2==0?1:-1;
                float sweep=.38f+.52f*depth, rise=sign*(.18f+.36f*(i%3)/2f), thrust=.48f+.18f*(i%5);
                float vx=aimX*thrust+sx*sweep+upX*rise;
                float vy=aimY*thrust+upY*rise;
                float vz=aimZ*thrust+sz*sweep+upZ*rise;
                float[] t=segments[i];
                t[0]=cx-vx;t[1]=cy-vy;t[2]=cz-vz;
                t[3]=cx+vx;t[4]=cy+vy;t[5]=cz+vz;
                t[6]=.012f+.012f*(i%4);t[7]=i%13==0?2:i%3==0?1:0;
            }
            // Four offset, angular seams radiating from a central split.
            for(int j=0;j<4;j++){
                double a=(j+.13)*Math.PI*.5;float u=(float)Math.cos(a),v=(float)Math.sin(a);
                float[] first=segments[100+2*j],second=segments[101+2*j];
                first[0]=sx*u*.35f+upX*v*.35f;first[1]=upY*v*.35f;first[2]=sz*u*.35f+upZ*v*.35f;
                first[3]=sx*(u+.22f)*1.5f+upX*(v-.18f)*1.5f;
                first[4]=upY*(v-.18f)*1.5f;first[5]=sz*(u+.22f)*1.5f+upZ*(v-.18f)*1.5f;
                first[6]=.048f;first[7]=3;
                second[0]=first[3];second[1]=first[4];second[2]=first[5];
                second[3]=sx*u*2.28f+upX*v*2.28f;second[4]=upY*v*2.28f;second[5]=sz*u*2.28f+upZ*v*2.28f;
                second[6]=.031f;second[7]=2;
            }
        }
        // A branched, luminous sky-to-impact bolt. Stable geometry for its whole short lifetime.
        private void buildBolt(){
            float height=5f+radius*2f;
            float ax=0,ay=0,az=0;
            for(int i=0;i<12;i++){
                float by=height*(i+1)/12f;
                float bx=(random.nextFloat()-.5f)*(.45f+i*.12f);
                float bz=(random.nextFloat()-.5f)*(.45f+i*.12f);
                float[] t=segments[i];
                t[0]=ax;t[1]=ay;t[2]=az;t[3]=bx;t[4]=by;t[5]=bz;
                t[6]=.050f+radius*.009f;t[7]=3;
                ax=bx;ay=by;az=bz;
            }
            // Six side branches originate from the main channel, not disconnected particles.
            for(int i=0;i<6;i++){
                float[] base=segments[2+i],b=segments[12+i];
                b[0]=base[3];b[1]=base[4];b[2]=base[5];
                b[3]=b[0]+(i%2==0?1:-1)*(.5f+random.nextFloat()*1.25f);
                b[4]=b[1]+.45f+random.nextFloat();
                b[5]=b[2]+(random.nextFloat()-.5f)*1.5f;b[6]=.018f;b[7]=1;
            }
        }
        private void bolt(VertexConsumer out,float px,float py,float pz,float alpha,int tier){
            // Preserve the entire primary channel at all quality levels; scale only secondary branches.
            for(int i=0;i<12;i++){
                float[] t=segments[i];float w=t[6];
                t[6]=w*2.7f;t[7]=0;ribbon(out,t,px,py,pz,alpha*.24f,0,0);
                t[6]=w;t[7]=3;ribbon(out,t,px,py,pz,alpha,0,0);
            }
            for(int i=12;i<12+(tier==0?6:tier==1?3:0);i++)ribbon(out,segments[i],px,py,pz,alpha*.8f,0,0);
        }
        @Override public ParticleRenderType getRenderType(){return ParticleRenderType.PARTICLE_SHEET_TRANSLUCENT;}
        @Override public int getLightColor(float partial){return 0xF000F0;}
        @Override public void render(VertexConsumer out,Camera camera,float partial){
            Vec3 cam=camera.getPosition();
            float px=(float)(x-cam.x),py=(float)(y-cam.y),pz=(float)(z-cam.z);
            double dist=px*px+py*py+pz*pz;
            if(!ClientFxBudget.draw(mode==5?3:1,dist,radius))return;
            int tier=ClientFxBudget.tier();
            int count=tier==0&&dist<196?100:tier==2?22:48;
            float progress=(age+partial)/lifetime;
            float alpha=(1-progress)*(1-progress);
            if(mode==5){bolt(out,px,py,pz,alpha,tier);return;}
            if(mode!=0){glyph(out,px,py,pz,alpha,progress,tier);return;}
            float glitch=(age%2==0?1:-1)*.065f*(1-progress);
            // At peak quality: 100 simultaneous cuts + 8 seams. Recovery exchanges cuts for a golden rune ring.
            int visible=progress<.40f?count:Math.max(12,(int)(count*(1-progress)));
            for(int i=0;i<visible;i++){
                int index=i*100/visible;
                ribbon(out,segments[index],px,py,pz,alpha,glitch,progress);
            }
            for(int i=100;i<108;i++)ribbon(out,segments[i],px,py,pz,alpha,glitch,progress);
            if(progress>=.40f)fractureRing(out,px,py,pz,alpha,progress,tier);
        }
        // A single transient mesh for each technique; lower quality keeps complete silhouettes.
        // Reuse a single segment buffer instead of allocating geometry each frame.
        private final float[] scratch=new float[8];
        private void line(VertexConsumer out,float px,float py,float pz,float a,
                          float ax,float ay,float az,float bx,float by,float bz,float width,int color){
            scratch[0]=ax;scratch[1]=ay;scratch[2]=az;scratch[3]=bx;scratch[4]=by;scratch[5]=bz;
            scratch[6]=width;scratch[7]=color;
            ribbon(out,scratch,px,py,pz,a,0,0);
        }
        private void fractureRing(VertexConsumer out,float px,float py,float pz,float alpha,float progress,int tier){
            int n=tier==0?20:tier==1?12:8;
            float r=1.38f+progress*.88f,sx=-forwardZ,sz=forwardX;
            for(int i=0;i<n;i++){
                double q=2*Math.PI*i/n+.25*progress,b=2*Math.PI*(i+1)/n+.25*progress;
                // Four gaps leave a broken runic seal rather than a solid disc.
                if(i%(Math.max(2,n/4))==0)continue;
                float h=(float)Math.cos(q)*r,v=(float)Math.sin(q)*r;
                float h2=(float)Math.cos(b)*r,v2=(float)Math.sin(b)*r;
                line(out,px,py,pz,alpha,sx*h+upX*v,upY*v,sz*h+upZ*v,
                    sx*h2+upX*v2,upY*v2,sz*h2+upZ*v2,.022f,i%3==0?1:0);
            }
        }
        private void glyph(VertexConsumer out,float px,float py,float pz,float alpha,float progress,int tier){
            int n=tier==0?32:tier==1?20:12;
            float radiusNow=radius*(.4f+.6f*progress);
            float sx=-forwardZ,sz=forwardX;
            if(mode==2){
                int rays=tier==0?12:tier==1?7:4;
                for(int i=0;i<rays;i++){
                    float a=(float)(i*Math.PI*2/rays);
                    float u=(float)Math.cos(a)*radius*.40f,v=(float)Math.sin(a)*radius*.40f;
                    line(out,px,py,pz,alpha,sx*u-forwardX*radius,v,sz*u-forwardZ*radius,
                         sx*u*.25f+forwardX*radius,v*.25f,sz*u*.25f+forwardZ*radius,.019f,i%3==0?1:0);
                }
                line(out,px,py,pz,alpha,-forwardX*radius*1.35f,0,-forwardZ*radius*1.35f,
                     forwardX*radius*1.35f,0,forwardZ*radius*1.35f,.036f,3);
                return;
            }
            int rings=mode==3?2:mode==4?2:1;
            for(int j=0;j<rings;j++){
                float r=mode==3?radius*(j==0?.93f:.68f):radiusNow*(j==0?1f:.77f);
                for(int i=0;i<n;i++){
                    float q=(float)(i*Math.PI*2/n+progress*.65f),b=(float)((i+1)*Math.PI*2/n+progress*.65f);
                    float ax=(float)Math.cos(q)*r,az=(float)Math.sin(q)*r,bx=(float)Math.cos(b)*r,bz=(float)Math.sin(b)*r;
                    if(mode==3)line(out,px,py,pz,alpha,sx*ax,az,sz*ax,sx*bx,bz,sz*bx,.017f,j==0?0:1);
                    else line(out,px,py,pz,alpha,ax,mode==4?(i/(float)n+j)*.5f:.02f,az,bx,mode==4?((i+1)/(float)n+j)*.5f:.02f,bz,.021f,j==0?0:1);
                }
            }
            int marks=tier==2?4:8;
            for(int i=0;i<marks;i++){
                float a=(float)(i*Math.PI*2/marks+progress*.65f);
                float r=mode==3?radius:radiusNow;
                float ux=(float)Math.cos(a)*r,uz=(float)Math.sin(a)*r;
                if(mode==3){
                    line(out,px,py,pz,alpha,sx*ux*.68f,uz*.68f,sz*ux*.68f,sx*ux*.93f,uz*.93f,sz*ux*.93f,.025f,1);
                }else{
                    line(out,px,py,pz,alpha,ux*.78f,.04f,uz*.78f,ux,.17f,uz,.018f,1);
                }
            }
        }
        private void ribbon(VertexConsumer out,float[] s,float px,float py,float pz,float a,float glitch,float progress){
            float expansion=1+progress*(mode==0?.045f:.21f);
            float ax=px+s[0]*expansion,ay=py+s[1]*expansion,az=pz+s[2]*expansion;
            float bx=px+s[3]*expansion,by=py+s[4]*expansion,bz=pz+s[5]*expansion;
            if(s[7]==2){ax+=glitch;bx+=glitch;}
            float vx=bx-ax,vy=by-ay,vz=bz-az;
            // Ribbon normal points toward the camera. One quad, no second backface.
            float nx=vy*pz-vz*py,ny=vz*px-vx*pz,nz=vx*py-vy*px;
            float norm=(float)Math.sqrt(nx*nx+ny*ny+nz*nz);
            if(norm<.0001f){nx=0;ny=1;nz=0;norm=1;}
            float w=s[6]/norm;
            nx*=w;ny*=w;nz*=w;
            float red=s[7]==2?.43f:1f,green=s[7]==2?.92f:s[7]==1?.95f:.64f,blue=s[7]==2?1f:s[7]==1?.70f:.13f;
            if(s[7]==3){red=.96f;green=.94f;blue=1f;}
            vertex(out,ax-nx,ay-ny,az-nz,getU0(),getV0(),red,green,blue,a);
            vertex(out,bx-nx,by-ny,bz-nz,getU1(),getV0(),red,green,blue,a);
            vertex(out,bx+nx,by+ny,bz+nz,getU1(),getV1(),red,green,blue,a);
            vertex(out,ax+nx,ay+ny,az+nz,getU0(),getV1(),red,green,blue,a);
        }
        private void vertex(VertexConsumer out,float x,float y,float z,float u,float v,float r,float g,float b,float a){
            out.vertex(x,y,z).uv(u,v).color(r,g,b,a).uv2(0xF000F0).endVertex();
        }
    }
}
