package fr.voidscythe;

import com.mojang.math.Axis;
import java.util.ArrayDeque;
import net.minecraft.client.Minecraft;
import net.minecraft.client.model.PlayerModel;
import net.minecraft.client.model.geom.ModelLayers;
import net.minecraft.client.player.AbstractClientPlayer;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.world.item.ItemDisplayContext;
import net.minecraft.world.phys.Vec3;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.client.event.RenderLevelStageEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;

@Mod.EventBusSubscriber(modid=VoidMod.MOD_ID,value=Dist.CLIENT)
public final class ZankaiEcho {
    private record Echo(int player,Vec3 center,Vec3 radial,long start,boolean finish){}
    private static final ArrayDeque<Echo> echoes=new ArrayDeque<>();
    private static PlayerModel<AbstractClientPlayer> model;
    static void add(CutPacket c){
        var lv=Minecraft.getInstance().level;
        if(!(lv.getEntity(c.vanishId()) instanceof AbstractClientPlayer p))return;
        Vec3 center=c.start().lerp(c.end(),.5);
        Vec3 blade=c.end().subtract(c.start()).normalize();
        Vec3 dir=center.subtract(p.position()).multiply(1,0,1).normalize();
        double angle=blade.y*2.7+(blade.dot(dir.cross(new Vec3(0,1,0)))<0?2:0);
        Vec3 radial=dir.yRot((float)angle);
        if(echoes.size()>=24)echoes.removeFirst();
        echoes.add(new Echo(p.getId(),center,radial,lv.getGameTime(),c.heavy()));
    }
    @SubscribeEvent public static void leave(net.minecraftforge.event.level.LevelEvent.Unload e){
        if(e.getLevel().isClientSide()){echoes.clear();model=null;}
    }
    @SubscribeEvent public static void draw(RenderLevelStageEvent e){
        if(e.getStage()!=RenderLevelStageEvent.Stage.AFTER_PARTICLES || echoes.isEmpty())return;
        var mc=Minecraft.getInstance();var lv=mc.level;
        long now=lv.getGameTime();
        echoes.removeIf(x->now-x.start>=6);
        if(model==null)model=new PlayerModel<>(mc.getEntityModels().bakeLayer(ModelLayers.PLAYER),false);
        var pose=e.getPoseStack();var buffers=mc.renderBuffers().bufferSource();
        for(Echo x:echoes){
            if(!(lv.getEntity(x.player) instanceof AbstractClientPlayer p))continue;
            float t=(now-x.start+e.getPartialTick())/6;
            Vec3 d=x.radial;
            Vec3 q=x.center.add(d.scale(1.95-1.6*t)).add(0,.35+(x.finish?1.2*(1-t):.32*Math.sin(t*3)),0)
                .subtract(e.getCamera().getPosition());
            if(q.lengthSqr()<.6)continue;
            pose.pushPose();
            pose.translate(q.x,q.y,q.z);
            pose.mulPose(Axis.YP.rotation((float)Math.atan2(d.x,d.z)));
            pose.scale(-1,-1,1);
            pose.mulPose(Axis.XP.rotation(.42f));
            model.setupAnim(p,1,1,p.tickCount,0,-12);
            model.body.yRot=t*1.6f-.8f;
            model.rightArm.xRot=-2.7f+t*2.1f;
            model.rightArm.yRot=-1.25f+t*2.5f;
            model.leftArm.xRot=.88f;
            model.rightLeg.xRot=-.93f;
            model.leftLeg.xRot=.97f;
            model.renderToBuffer(pose,buffers.getBuffer(RenderType.entityTranslucent(p.getSkinTextureLocation())),
                15728880,OverlayTexture.NO_OVERLAY,.43f,.78f,1,.48f*(1-t));
            if(t<.48f){
                model.rightArm.translateAndRotate(pose);
                pose.translate(0,.61,0);
                pose.mulPose(Axis.XP.rotation(-1.57f));
                mc.getItemRenderer().renderStatic(p.getMainHandItem(),ItemDisplayContext.THIRD_PERSON_RIGHT_HAND,
                    15728880,OverlayTexture.NO_OVERLAY,pose,buffers,lv,p.getId());
            }
            pose.popPose();
        }
        buffers.endBatch();
    }
}
