package fr.voidscythe;
import java.util.*;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.core.particles.*;
import net.minecraft.sounds.*;
import net.minecraft.world.item.*;
import net.minecraft.world.phys.Vec3;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.client.event.RenderLevelStageEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;
import net.minecraftforge.event.TickEvent;
import com.mojang.math.Axis;
import org.joml.Vector3f;

@Mod.EventBusSubscriber(modid=VoidMod.MOD_ID,value=Dist.CLIENT)
public final class ForgeScene {
    private static final List<ForgeScene> scenes=new ArrayList<>();
    final Vec3 at;
    final int kind;
    final ItemStack[] visuals=new ItemStack[4];
    final DustParticleOptions dust;
    int tick;
    ForgeScene(ForgeCue c){
        at=Vec3.atCenterOf(c.pos()).add(0,1.65,0);
        kind=c.type();
        for(int i=0;i<3;i++)visuals[i]=new ItemStack(LegendaryForge.parts.get(kind*4+i).get());
        visuals[3]=new ItemStack(LegendaryForge.weapons.get(kind).get());
        dust=new DustParticleOptions(switch(kind){
            case 0->new Vector3f(.56f,.06f,1);
            case 1->new Vector3f(1,.83f,.18f);
            case 2->new Vector3f(.91f,.025f,.08f);
            default->new Vector3f(.2f,.85f,1);
        },.86f);
    }
    static void begin(ForgeCue c){
        if(c.type()>=LegendaryForge.weapons.size())return;
        if(scenes.size()>=8)scenes.remove(0);
        scenes.add(new ForgeScene(c));
    }
    @SubscribeEvent public static void leave(net.minecraftforge.event.level.LevelEvent.Unload e){
        if(e.getLevel().isClientSide())scenes.clear();
    }
    @SubscribeEvent public static void update(TickEvent.ClientTickEvent e){
        var mc=Minecraft.getInstance();
        if(e.phase!=TickEvent.Phase.END || mc.level==null || mc.isPaused())return;
        scenes.removeIf(s->++s.tick>90);
        for(var s:scenes)s.emit();
    }
    void emit(){
        var mc=Minecraft.getInstance();var lv=mc.level;
        int n=mc.getFps()<40 || scenes.size()>2?5:14;
        if(tick==53 || (kind==2 && tick<50 && tick%12==1))
            lv.playLocalSound(at.x,at.y,at.z,tick==53?SoundEvents.ANVIL_LAND:SoundEvents.WARDEN_HEARTBEAT,SoundSource.BLOCKS,.65f,.7f+kind*.14f,false);
        if(tick==52 && (kind==3 || kind==0))
            lv.addParticle(VoidParticles.GUNGNIR_FRACTURE.get(),at.x,at.y,at.z,1,4,0);
        for(int i=0;i<n;i++){
            double a=6.283*i/n+tick*.19,u=i/(double)n;
            double radius=tick<52?1.8*(1-tick/52.):.15+(tick-52)*.08;
            double x=Math.cos(a)*radius,z=Math.sin(a)*radius,y=.24*Math.sin(a*3);
            switch(kind){
                case 0->{y=z*Math.cos(tick*.12);z*=Math.sin(tick*.12);}
                case 1->{if(i%2==0){x*=.1;z*=.1;y=u*6-1;}else y=Math.sin(tick*.14);}
                case 2->{y=tick<52?u*1.7-1:-1.1;x*=1+.22*Math.sin(tick*.5);z*=1+.22*Math.sin(tick*.5);}
                default->{double angle=Math.floor(tick/7.)*2.4;x=(u-.5)*4*Math.cos(angle);y=(u-.5)*4*Math.sin(angle);z*=.3;}
            }
            lv.addParticle(tick==53?ParticleTypes.END_ROD:dust,at.x+x,at.y+y,at.z+z,0,0,0);
        }
    }
    @SubscribeEvent public static void draw(RenderLevelStageEvent e){
        if(e.getStage()!=RenderLevelStageEvent.Stage.AFTER_PARTICLES||scenes.isEmpty())return;
        var mc=Minecraft.getInstance();var pose=e.getPoseStack();
        var buffers=mc.renderBuffers().bufferSource();
        for(var s:scenes){
            Vec3 p=s.at.subtract(e.getCamera().getPosition());
            float t=s.tick+e.getPartialTick();
            for(int i=t<52?0:3;i<(t<52?3:4);i++){
                float a=i*2.0944f+t*t*.004f;
                double r=i==3?0:1.55*(1-t/52);
                double y=i<3?.42*Math.sin(2*a):switch(s.kind){
                    case 1->Math.max(0,2-(t-52)*.12);
                    case 2->Math.max(-.5,1.5-(t-52)*.27);
                    default->.2*Math.sin(t*.16);
                };
                float size=i<3?.65f:Math.max(.01f,Math.min(2,Math.min((t-52)*.29f,(91-t)*.22f)));
                pose.pushPose();
                pose.translate(p.x+r*Math.cos(a),p.y+y,p.z+r*Math.sin(a));
                pose.mulPose(Axis.YP.rotation(i==3?t*.105f:a));
                pose.mulPose(Axis.ZP.rotation(i==3?-.52f:a*.4f));
                pose.scale(size,size,size);
                mc.getItemRenderer().renderStatic(s.visuals[i],ItemDisplayContext.FIXED,15728880,OverlayTexture.NO_OVERLAY,pose,buffers,mc.level,i);
                pose.popPose();
            }
        }
        buffers.endBatch();
    }
}
