package fr.voidscythe;

import com.mojang.blaze3d.systems.RenderSystem;
import com.mojang.blaze3d.vertex.*;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.renderer.GameRenderer;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.phys.Vec3;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.client.event.RenderLevelStageEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;
import org.joml.Matrix4f;
import java.lang.reflect.Field;
import java.util.ArrayList;
import java.util.WeakHashMap;

/** Short additive light splashes. Geometry is sampled once per cue, never per frame. */
@Mod.EventBusSubscriber(modid=VoidMod.MOD_ID,value=Dist.CLIENT)
public final class ClientTrailLight {
    private static final WeakHashMap<Object,Integer> COLORS=new WeakHashMap<>();
    private static final ArrayList<Flash> FLASHES=new ArrayList<>();
    private static final Direction[] SIDES=Direction.values();
    private static ClientLevel world;
    @SubscribeEvent public static void unload(net.minecraftforge.event.level.LevelEvent.Unload e){
        if(e.getLevel()==world){FLASHES.clear();COLORS.clear();world=null;}
    }
    private static long tick;
    private static int used;
    private record Flash(long time,int rgb,ArrayList<float[]> faces,BlockPos at){}
    private ClientTrailLight(){}

    // Resolve only the installed Epic Fight trail, once per particle. Other mods keep their own lighting.
    private static int color(Object emitter){
        try {
            Class<?> type=emitter.getClass();
            while(type!=null && !type.getName().endsWith(".AbstractTrailParticle")) type=type.getSuperclass();
            if(type==null)return 0;
            Field field=type.getDeclaredField("trailInfo");
            field.setAccessible(true);
            Object info=field.get(emitter);
            return switch(info.getClass().getMethod("texturePath").invoke(info).toString()){
                case "voidscythe:textures/particle/astral_berserker.png" -> 0xff1634;
                case "voidscythe:textures/particle/astral_jiku.png" -> 0x46ddff;
                case "voidscythe:textures/particle/astral_gungnir.png" -> 0xffb52c;
                case "voidscythe:textures/particle/astral_void_scythe.png" -> 0x953aff;
                case "voidscythe:textures/particle/astral_void_scythe_eclipse.png" -> 0xe161ff;
                default -> 0;
            };
        }catch(ReflectiveOperationException | RuntimeException ignored){return 0;}
    }

    public static void sample(Object emitter,Vec3 start,Vec3 end){
        Minecraft mc=Minecraft.getInstance();
        ClientLevel level=mc.level;
        if(level==null)return;
        if(level!=world){FLASHES.clear();COLORS.clear();world=level;used=0;}
        long now=level.getGameTime();
        if(tick!=now){tick=now;used=0;}
        int tier=ClientFxBudget.tier();
        if(used>=3-tier)return;
        int rgb=COLORS.computeIfAbsent(emitter,ClientTrailLight::color);
        if(rgb==0)return;
        Vec3 pos=start.lerp(end,.5);
        if(mc.gameRenderer.getMainCamera().getPosition().distanceToSqr(pos)>256/(tier+1))return;
        used++;
        BlockPos at=BlockPos.containing(pos);
        if(level.getBlockState(at).isSolidRender(level,at))return;
        ArrayList<float[]> faces=new ArrayList<>();
        // Stop at the first opaque surface along each axis. Only sample a small patch of that plane.
        for(Direction side:SIDES){
            for(int step=1;step<=3;step++){
                BlockPos hit=at.relative(side,step);
                if(!level.getBlockState(hit).isSolidRender(level,hit))continue;
                Direction normal=side.getOpposite();
                Direction u=side.getAxis()==Direction.Axis.X?Direction.SOUTH:Direction.EAST;
                Direction v=side.getAxis()==Direction.Axis.Y?Direction.SOUTH:Direction.UP;
                int width=tier==0?2:1;
                for(int i=-width;i<=width;i++)for(int j=-width;j<=width;j++){
                    BlockPos cell=hit.relative(u,i).relative(v,j);
                    BlockPos outside=cell.relative(normal);
                    if(!level.getBlockState(cell).isSolidRender(level,cell)
                            || level.getBlockState(outside).isSolidRender(level,outside))continue;
                    float[] face=new float[16];
                    for(int k=0;k<4;k++){
                        double a=k==1||k==2?.5:-.5,b=k>=2?.5:-.5;
                        double x=cell.getX()+.5+normal.getStepX()*.503+a*u.getStepX();
                        double y=cell.getY()+.5+normal.getStepY()*.503+b*v.getStepY();
                        double z=cell.getZ()+.5+normal.getStepZ()*.503+a*u.getStepZ()+b*v.getStepZ();
                        double f=Math.max(0,1-pos.distanceToSqr(x,y,z)/8);
                        face[k*4]=(float)(x-at.getX());face[k*4+1]=(float)(y-at.getY());
                        face[k*4+2]=(float)(z-at.getZ());face[k*4+3]=(float)(f*f);
                    }
                    faces.add(face);
                }
                break;
            }
        }
        if(!faces.isEmpty()){
            if(FLASHES.size()>=12)FLASHES.remove(0);
            FLASHES.add(new Flash(now,rgb,faces,at));
        }
    }

    @SubscribeEvent public static void draw(RenderLevelStageEvent event){
        if(event.getStage()!=RenderLevelStageEvent.Stage.AFTER_PARTICLES || FLASHES.isEmpty())return;
        if(Minecraft.getInstance().level!=world){FLASHES.clear();world=null;return;}
        long now=world.getGameTime();
        FLASHES.removeIf(f->now-f.time>=4 || now<f.time);
        if(FLASHES.isEmpty())return;
        Vec3 eye=event.getCamera().getPosition();
        Matrix4f matrix=event.getPoseStack().last().pose();
        RenderSystem.enableBlend();
        RenderSystem.blendFunc(com.mojang.blaze3d.platform.GlStateManager.SourceFactor.SRC_ALPHA,
                com.mojang.blaze3d.platform.GlStateManager.DestFactor.ONE);
        RenderSystem.depthMask(false);
        RenderSystem.disableCull();
        RenderSystem.setShader(GameRenderer::getPositionColorShader);
        try{
            BufferBuilder out=Tesselator.getInstance().getBuilder();
            out.begin(VertexFormat.Mode.QUADS,DefaultVertexFormat.POSITION_COLOR);
            for(Flash f:FLASHES){
                float fade=.34f*(1-(now-f.time+event.getPartialTick())/4f);
                float x=(float)(f.at.getX()-eye.x),y=(float)(f.at.getY()-eye.y),z=(float)(f.at.getZ()-eye.z);
                for(float[] q:f.faces)for(int k=0;k<16;k+=4)
                    out.vertex(matrix,x+q[k],y+q[k+1],z+q[k+2])
                       .color(f.rgb>>16,(f.rgb>>8)&255,f.rgb&255,(int)(255*fade*q[k+3])).endVertex();
            }
            BufferUploader.drawWithShader(out.end());
        }finally{
            RenderSystem.enableCull();
            RenderSystem.depthMask(true);
            RenderSystem.defaultBlendFunc();
            RenderSystem.disableBlend();
        }
    }
}
