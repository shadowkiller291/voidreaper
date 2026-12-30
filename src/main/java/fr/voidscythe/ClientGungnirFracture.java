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
            ClientFxBudget.spawn(1,x,y,z,dy)?new Fracture(level,x,y,z,dx,dy,dz,sprites):null);
    }
    private static final class Fracture extends TextureSheetParticle {
        final float[][] segments=new float[108][8];
        final float radius;
        Fracture(ClientLevel level,double x,double y,double z,double dx,double dy,double dz,SpriteSet sprites){
            super(level,x,y,z);
            radius=(float)Mth.clamp(Math.abs(dy),.65,2.2);
            double len=Math.sqrt(dx*dx+dz*dz);
            if(len<.001){dx=0;dz=1;len=1;}
            float fx=(float)(dx/len),fz=(float)(dz/len),sx=-fz,sz=fx;
            lifetime=6;hasPhysics=false;gravity=0;xd=yd=zd=0;
            setSprite(sprites.get(0,1));quadSize=radius*2.7f;
            for(int i=0;i<100;i++){
                float spread=(float)Math.sqrt(random.nextFloat())*radius;
                float theta=(float)(random.nextFloat()*Math.PI*2);
                float horizontal=(float)Math.cos(theta)*spread,vertical=(float)Math.sin(theta)*spread;
                float along=(random.nextFloat()-.5f)*radius*.7f;
                float length=radius*(.75f+random.nextFloat()*1.8f);
                float skew=(random.nextFloat()-.5f)*.9f;
                float tilt=(random.nextFloat()-.5f)*.65f;
                float cx=sx*horizontal+fx*along, cz=sz*horizontal+fz*along;
                float vx=fx+sx*skew,vz=fz+sz*skew;
                float[] t=segments[i];
                t[0]=cx-vx*length;t[1]=vertical-tilt*length;t[2]=cz-vz*length;
                t[3]=cx+vx*length;t[4]=vertical+tilt*length;t[5]=cz+vz*length;
                t[6]=.012f+random.nextFloat()*.016f;t[7]=i%11==0?2:i%3==0?1:0;
            }
            // Four broken seams, each in two angular parts, offset in space like a visual glitch.
            for(int j=0;j<4;j++){
                double a=(j+.13)*Math.PI*.5;float u=(float)Math.cos(a),v=(float)Math.sin(a);
                float[] first=segments[100+2*j],second=segments[101+2*j];
                first[0]=sx*u*radius*.25f;first[1]=v*radius*.25f;first[2]=sz*u*radius*.25f;
                first[3]=sx*(u+.22f)*radius;first[4]=(v-.18f)*radius;first[5]=sz*(u+.22f)*radius;
                first[6]=.048f;first[7]=3;
                second[0]=first[3];second[1]=first[4];second[2]=first[5];
                second[3]=sx*u*radius*1.65f;second[4]=v*radius*1.65f;second[5]=sz*u*radius*1.65f;
                second[6]=.034f;second[7]=2;
            }
        }
        @Override public ParticleRenderType getRenderType(){return ParticleRenderType.PARTICLE_SHEET_TRANSLUCENT;}
        @Override public int getLightColor(float partial){return 0xF000F0;}
        @Override public void render(VertexConsumer out,Camera camera,float partial){
            Vec3 cam=camera.getPosition();
            float px=(float)(x-cam.x),py=(float)(y-cam.y),pz=(float)(z-cam.z);
            double dist=px*px+py*py+pz*pz;
            if(!ClientFxBudget.draw(1,dist,radius))return;
            int tier=ClientFxBudget.tier();
            int count=tier==0&&dist<196?100:tier==2?22:48;
            float progress=(age+partial)/lifetime;
            float alpha=(1-progress)*(1-progress);
            float glitch=(age%2==0?1:-1)*.025f*(1-progress);
            for(int i=0;i<count;i++)ribbon(out,segments[i],px,py,pz,alpha,glitch,progress);
            for(int i=100;i<108;i++)ribbon(out,segments[i],px,py,pz,alpha,glitch,progress);
        }
        private void ribbon(VertexConsumer out,float[] s,float px,float py,float pz,float a,float glitch,float progress){
            float expansion=1+progress*.21f;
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
