package fr.voidscythe;

import com.mojang.blaze3d.vertex.VertexConsumer;
import net.minecraft.client.Camera;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.particle.ParticleRenderType;
import net.minecraft.client.particle.SpriteSet;
import net.minecraft.client.particle.TextureSheetParticle;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.phys.Vec3;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.client.event.RegisterParticleProvidersEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;

@Mod.EventBusSubscriber(modid=VoidMod.MOD_ID,bus=Mod.EventBusSubscriber.Bus.MOD,value=Dist.CLIENT)
public final class ClientAstralSeal {
    private ClientAstralSeal() {}

    @SubscribeEvent public static void register(RegisterParticleProvidersEvent e) {
        e.registerSpriteSet(VoidParticles.SEAL.get(), sprites -> (type,level,x,y,z,r,style,id) ->
            r > 0 && r <= 14 && style >= 0 && style < 4 && ClientFxBudget.spawn(1,x,y,z,r)
                ? new Seal(level,x,y,z,(float)r,(int)style,(int)id,sprites) : null);
    }

    private static final class Seal extends TextureSheetParticle {
        private final float radius;
        private final int owner;
        private final boolean fault;
        private final float spin;

        Seal(ClientLevel level,double x,double y,double z,float radius,int style,int owner,SpriteSet sprites) {
            super(level,x,y,z);
            this.owner=owner;
            this.radius=radius;
            fault=style==AstralSeal.FAULT.ordinal();
            spin=fault?0:style==0?-.75f:style==1?.95f:.38f;
            lifetime=owner==0?16:21;
            hasPhysics=false;
            xd=yd=zd=0;
            setSprite(sprites.get(style,3));
            setSize(radius*2.3f,.35f);
        }

        @Override public ParticleRenderType getRenderType(){return ParticleRenderType.PARTICLE_SHEET_TRANSLUCENT;}

        @Override public void tick(){
            super.tick();
            if(owner==0)return;
            Entity target=level.getEntity(owner);
            if(target==null || !target.isAlive() || target.isInvisible()){remove();return;}
            setPos(target.getX(),target.getY()+.08,target.getZ());
        }

        @Override public void render(VertexConsumer out,Camera cam,float partial) {
            Vec3 eye=cam.getPosition();
            double cx=Mth.lerp((double)partial,xo,x)-eye.x;
            double cy=Mth.lerp((double)partial,yo,y)-eye.y;
            double cz=Mth.lerp((double)partial,zo,z)-eye.z;
            if(!ClientFxBudget.draw(1,cx*cx+cy*cy+cz*cz,radius))return;
            float t=Mth.clamp((age+partial)/lifetime,0f,1f);
            float sweep=Math.min(1,t*2);
            float scale=owner==0?1-(1-sweep)*(1-sweep):.92f+.08f*Mth.sin(t*3.1415927f);
            float angle=spin*t;
            alpha=owner==0?Math.min(1,(1-t)*1.6f):.68f*Mth.sin(t*3.1415927f);
            // The outside stroke sits at 91% of the sprite's half-width.
            float size=radius*scale/.91f;
            float c=Mth.cos(angle)*size,s=Mth.sin(angle)*size;
            plane(out,(float)cx,(float)cy,(float)cz,c,s);
            if(!fault && owner==0 && ClientFxBudget.tier()==0){
                alpha*=.48f;
                plane(out,(float)cx,(float)cy+.04f+.55f*t,(float)cz,c*.66f,-s*.66f);
            }
        }

        private void plane(VertexConsumer v,float x,float y,float z,float c,float s){
            float flip=y>0?-1:1;
            corner(v,x-c+s*flip,y,z-s-c*flip,getU0(),getV0());
            corner(v,x-c-s*flip,y,z-s+c*flip,getU0(),getV1());
            corner(v,x+c-s*flip,y,z+s+c*flip,getU1(),getV1());
            corner(v,x+c+s*flip,y,z+s-c*flip,getU1(),getV0());
        }

        private void corner(VertexConsumer v,float x,float y,float z,float u,float w){
            v.vertex(x,y,z).uv(u,w).color(1f,1f,1f,alpha).uv2(0xF000F0).endVertex();
        }
    }
}
