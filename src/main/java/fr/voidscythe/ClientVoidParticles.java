package fr.voidscythe;

import com.mojang.blaze3d.vertex.VertexConsumer;
import net.minecraft.client.Camera;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.particle.Particle;
import net.minecraft.client.particle.ParticleRenderType;
import net.minecraft.client.particle.SpriteSet;
import net.minecraft.client.particle.TextureSheetParticle;
import net.minecraft.util.Mth;
import net.minecraft.world.phys.Vec3;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.client.event.RegisterParticleProvidersEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;

@Mod.EventBusSubscriber(modid=VoidMod.MOD_ID,bus=Mod.EventBusSubscriber.Bus.MOD,value=Dist.CLIENT)
public final class ClientVoidParticles {
    private ClientVoidParticles() {}

    @SubscribeEvent public static void register(RegisterParticleProvidersEvent e) {
        e.registerSpriteSet(VoidParticles.SPARK.get(), sprites -> (type, level,x,y,z,dx,dy,dz) ->
                ClientFxBudget.spawn(0,x,y,z,dx) ? new Effect(level,x,y,z,dx,dy,dz,sprites,0) : null);
        e.registerSpriteSet(VoidParticles.RING.get(), sprites -> (type, level,x,y,z,dx,dy,dz) ->
                ClientFxBudget.spawn(1,x,y,z,dx) ? new Effect(level,x,y,z,dx,dy,dz,sprites,1) : null);
        e.registerSpriteSet(VoidParticles.RIFT.get(), sprites -> (type, level,x,y,z,dx,dy,dz) ->
                ClientFxBudget.spawn(2,x,y,z,dx) ? new Effect(level,x,y,z,dx,dy,dz,sprites,2) : null);
    }

    private static final class Effect extends TextureSheetParticle {
        private final int kind;
        private final float initial;
        Effect(ClientLevel level,double x,double y,double z,double dx,double dy,double dz,SpriteSet sprites,int kind) {
            super(level,x,y,z);
            this.kind=kind;
            hasPhysics=false;
            gravity=0;
            lifetime=ClientFxBudget.lifetime(kind);
            if(kind==0){
                initial=.065f+random.nextFloat()*.035f;
                xd=dx*.20;yd=dy*.20+.015;zd=dz*.20;
            }else{
                // Count-zero packets encode radius in X speed. No actual movement.
                initial=(float)Mth.clamp(Math.abs(dx),.18,14.0);
                xd=yd=zd=0;
            }
            quadSize=initial;
            setSprite(sprites.get(0,1));
            alpha=kind==1?.72f:.94f;
        }
        @Override public ParticleRenderType getRenderType(){return ParticleRenderType.PARTICLE_SHEET_TRANSLUCENT;}
        @Override public int getLightColor(float partial){return 0xF000F0;}
        @Override public void tick(){
            super.tick();
            float t=(float)age/lifetime;
            alpha=(1-t)*(1-t)*(kind==1?.72f:.94f);
            quadSize=initial*(kind==1?.46f+.66f*t:kind==2?.85f+.15f*t:1-.32f*t);
        }
        @Override public void render(VertexConsumer consumer, Camera camera,float partial){
            Vec3 cam=camera.getPosition();
            double px=Mth.lerp((double)partial,xo,x)-cam.x;
            double py=Mth.lerp((double)partial,yo,y)-cam.y;
            double pz=Mth.lerp((double)partial,zo,z)-cam.z;
            double dist=px*px+py*py+pz*pz;
            // Keep nearby first-person view clear and skip distant tiny effects.
            if(!ClientFxBudget.draw(kind,dist,kind==1?initial:0)) return;
            if(kind!=1){super.render(consumer,camera,partial);return;}
            float r=getQuadSize(partial);
            // One camera-facing winding: no duplicate translucent quad or double blending.
            float a=(float)px,b=(float)py,c=(float)pz;
            if(py<=0){
                vertex(consumer,a-r,b,c-r,getU0(),getV0());
                vertex(consumer,a-r,b,c+r,getU0(),getV1());
                vertex(consumer,a+r,b,c+r,getU1(),getV1());
                vertex(consumer,a+r,b,c-r,getU1(),getV0());
            }else{
                vertex(consumer,a+r,b,c-r,getU1(),getV0());
                vertex(consumer,a+r,b,c+r,getU1(),getV1());
                vertex(consumer,a-r,b,c+r,getU0(),getV1());
                vertex(consumer,a-r,b,c-r,getU0(),getV0());
            }
        }
        private void vertex(VertexConsumer out,float x,float y,float z,float u,float v){
            out.vertex(x,y,z).uv(u,v).color(1f,1f,1f,alpha).uv2(0xF000F0).endVertex();
        }
    }
}
