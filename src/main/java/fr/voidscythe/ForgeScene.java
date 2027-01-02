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
    final boolean enchanting;
    int tick;
    ForgeScene(ForgeCue c){
        at=Vec3.atCenterOf(c.pos()).add(0,1.65,0);
        enchanting=c.type()>=6;kind=c.type()%6;
        for(int i=0;i<3;i++)visuals[i]=new ItemStack(LegendaryForge.parts.get(kind*4+i).get());
        visuals[3]=new ItemStack(LegendaryForge.weapons.get(kind).get());
        dust=new DustParticleOptions(switch(kind){
            case 0->new Vector3f(.56f,.06f,1);
            case 1->new Vector3f(1,.83f,.18f);
            case 2->new Vector3f(.91f,.025f,.08f);
            case 4->new Vector3f(1,.46f,.15f);
            case 5->new Vector3f(.94f,.48f,1);
            default->new Vector3f(.2f,.85f,1);
        },.86f);
    }
    static void begin(ForgeCue c){
        if(c.type()>=12)return;
        if(scenes.size()>=8)scenes.remove(0);
        scenes.add(new ForgeScene(c));
    }
    @SubscribeEvent public static void leave(net.minecraftforge.event.level.LevelEvent.Unload e){
        if(e.getLevel().isClientSide())scenes.clear();
    }
    @SubscribeEvent public static void update(TickEvent.ClientTickEvent e){
        var mc=Minecraft.getInstance();
        if(e.phase!=TickEvent.Phase.END || mc.level==null || mc.isPaused())return;
        scenes.removeIf(s->++s.tick>(s.enchanting?80:340));
        for(var s:scenes)s.emit();
    }
    void emit(){
        var mc=Minecraft.getInstance();var lv=mc.level;
        if(enchanting){
            for(int i=0;i<5;i++){
                double a=tick*.2+i*1.257,r=1.45*Math.max(0,1-tick/68.);
                lv.addParticle(dust,at.x+r*Math.cos(a),at.y-.9+tick*.014,at.z+r*Math.sin(a),0,0,0);
            }
            return;
        }
        if(tick>240)return;
        int n=mc.getFps()<40 || scenes.size()>2?5:14;
        if(tick==60 || tick==120 || tick==186 || (kind==2 && tick<180 && tick%12==1))
            lv.playLocalSound(at.x,at.y,at.z,kind==0?SoundEvents.ENDERMAN_TELEPORT:kind==1?SoundEvents.BEACON_POWER_SELECT:kind==3?SoundEvents.GLASS_BREAK:tick==186?SoundEvents.ANVIL_LAND:SoundEvents.WARDEN_HEARTBEAT,SoundSource.BLOCKS,.65f,.7f+kind*.14f,false);
        if(tick==185 && (kind==3 || kind==0))
            lv.addParticle(VoidParticles.GUNGNIR_FRACTURE.get(),at.x,at.y,at.z,1,4,0);
        for(int i=0;i<n;i++){
            double a=6.283*i/n+tick*.19,u=i/(double)n;
            double radius=tick<185?1.8*(1-tick/185.):.15+(tick-185)*.08;
            double x=Math.cos(a)*radius,z=Math.sin(a)*radius,y=.24*Math.sin(a*3);
            switch(kind){
                case 0->{y=z*Math.cos(tick*.12);z*=Math.sin(tick*.12);}
                case 1->{if(i%2==0){x*=.1;z*=.1;y=u*6-1;}else y=Math.sin(tick*.14);}
                case 2->{y=tick<185?u*1.7-1:-1.1;x*=1+.22*Math.sin(tick*.5);z*=1+.22*Math.sin(tick*.5);}
                case 4->{x*=.5;y=u*3-1;z*=.5;}
                case 5->{y=z;z=Math.sin(tick*.12)*.28;}
                default->{double angle=Math.floor(tick/7.)*2.4;x=(u-.5)*4*Math.cos(angle);y=(u-.5)*4*Math.sin(angle);z*=.3;}
            }
            lv.addParticle(tick==186?ParticleTypes.END_ROD:dust,at.x+x,at.y+y,at.z+z,0,0,0);
        }
    }
    @SubscribeEvent public static void draw(RenderLevelStageEvent e){
        if(e.getStage()!=RenderLevelStageEvent.Stage.AFTER_PARTICLES||scenes.isEmpty())return;
        var mc=Minecraft.getInstance();var pose=e.getPoseStack();
        var buffers=mc.renderBuffers().bufferSource();
        for(var s:scenes){
            Vec3 p=s.at.subtract(e.getCamera().getPosition());
            float t=s.tick+e.getPartialTick();
            if(s.enchanting){
                RitualSeal.draw(pose,p,t*3,s.kind);
                pose.pushPose();
                pose.translate(p.x,p.y+.13*Math.sin(t*.15),p.z);
                pose.mulPose(Axis.YP.rotation(t*.095f));
                pose.mulPose(Axis.ZP.rotation(-.78f));
                float scale=Math.max(.01f,Math.min(1.6f,Math.min(t,80-t)*.13f));
                pose.scale(scale,scale,scale);
                mc.getItemRenderer().renderStatic(s.visuals[3],ItemDisplayContext.FIXED,15728880,OverlayTexture.NO_OVERLAY,pose,buffers,mc.level,3);
                pose.popPose();
                continue;
            }
            if(t>=240)continue;
            RitualSeal.draw(pose,p,t,s.kind,true);
            for(int i=t<185?0:3;i<(t<185?3:4);i++){
                float a=i*2.0944f+t*t*.00084f;
                double r=i==3?0:1.55*(1-t/185);
                double y=i<3?.42*Math.sin(2*a):switch(s.kind){
                    case 1->Math.max(0,2-(t-185)*.12);
                    case 2->Math.max(-.5,1.5-(t-185)*.27);
                    default->.2*Math.sin(t*.16);
                };
                float size=i<3?.65f:Math.max(.01f,Math.min(2,Math.min((t-185)*.29f,(241-t)*.22f)));
                pose.pushPose();
                pose.translate(p.x+r*Math.cos(a),p.y+y,p.z+r*Math.sin(a));
                pose.mulPose(Axis.YP.rotation(i==3?t*.067f:a));
                pose.mulPose(Axis.ZP.rotation(i==3?-.52f:a*.4f));
                pose.scale(size,size,size);
                mc.getItemRenderer().renderStatic(s.visuals[i],ItemDisplayContext.FIXED,15728880,OverlayTexture.NO_OVERLAY,pose,buffers,mc.level,i);
                pose.popPose();
            }
        }
        buffers.endBatch();
    }
    @SubscribeEvent public static void words(net.minecraftforge.client.event.RenderGuiEvent.Post event){
        var mc=Minecraft.getInstance();
        if(mc.player==null||scenes.isEmpty()||mc.screen!=null)return;
        ForgeScene chosen=null;
        double best=24*24;
        for(var scene:scenes){
            if(scene.enchanting)continue;
            double dist=mc.player.position().distanceToSqr(scene.at);
            if(dist<=best){chosen=scene;best=dist;}
        }
        if(chosen==null)return;
        var gui=event.getGuiGraphics();
        var font=mc.font;
        int t=chosen.tick,stage=Math.min(4,t/60);
        float time=t-stage*60+mc.getFrameTime();
        float fade=Math.min(1,Math.min(time/6,((stage==4?100:60)-time)/8));
        if(fade<.03)return;
        String id=LegendaryForge.weapons.get(chosen.kind).getId().getPath();
        var msg=net.minecraft.network.chat.Component.translatable(stage==4?"forge.quote."+id:"forge.verse."+id+"."+stage);
        int color=RitualSeal.colors[chosen.kind]|((int)(fade*255)<<24);
        int x=gui.guiWidth()/2,y=gui.guiHeight()/2+(stage==4?0:gui.guiHeight()/5);
        var lines=font.split(msg,Math.min(310,gui.guiWidth()-34));
        int w=lines.stream().mapToInt(line->font.width(line)).max().orElse(0)/2+10;
        gui.fill(x-w,y-5,x+w,y+lines.size()*11+3,(int)(fade*155)<<24);
        gui.fill(x-w,y-6,x+w,y-5,color);
        if(stage>=3){
            var pose=gui.pose();
            pose.pushPose();pose.translate(x,y-26,0);pose.scale(1.55f,1.55f,1);
            gui.drawCenteredString(font,chosen.visuals[3].getHoverName(),0,0,color);
            pose.popPose();
        }
        for(var line:lines){
            gui.drawString(font,line,x-font.width(line)/2,y,color,true);
            y+=11;
        }
    }
}
