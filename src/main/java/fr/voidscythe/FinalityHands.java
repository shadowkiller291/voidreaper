package fr.voidscythe;

import com.mojang.math.Axis;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.world.item.ItemDisplayContext;
import net.minecraft.world.InteractionHand;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.client.event.RenderHandEvent;
import net.minecraftforge.eventbus.api.*;
import net.minecraftforge.fml.common.Mod;

@Mod.EventBusSubscriber(modid=VoidMod.MOD_ID,value=Dist.CLIENT)
public final class FinalityHands {
    private static MotionCue cue;
    private static int start,mode;
    static void begin(MotionCue value){
        var player=Minecraft.getInstance().player;
        if(player==null)return;
        start=player.tickCount;mode=Finality.mode(player);cue=value;
    }
    @SubscribeEvent(priority=EventPriority.HIGHEST)
    public static void hand(RenderHandEvent e){
        var mc=Minecraft.getInstance();var p=mc.player;
        if(cue==null||p==null||Finality.mode(p)!=mode)return;
        float t=(p.tickCount-start+e.getPartialTick())/cue.duration();
        if(t<0||t>=1){cue=null;return;}
        var stack=e.getItemStack();
        boolean gun=stack.is(VoidMod.GUN.get());
        if(!gun&&!stack.is(VoidMod.BLADE.get()))return;
        int id=cue.move();
        boolean left=(e.getHand()==InteractionHand.OFF_HAND)^(p.getMainArm()==net.minecraft.world.entity.HumanoidArm.LEFT);
        float side=left?-1:1;
        float angle=TwinView.at(id,t,2);
        float pitch=TwinView.at(id,t,3);
        float lift=TwinView.at(id,t,5);
        float extension=TwinView.at(id,t,6);
        float recoil=TwinView.at(id,t,7);
        float bank=TwinView.at(id,t,10);
        float depth=TwinView.at(id,t,4);
        float drop=TwinView.at(id,t,8);
        float blend=id==32||id==33?1f:id==35?1-t:Math.min(1,Math.min(t,1-t)*9);
        e.setCanceled(true);
        var pose=e.getPoseStack();
        pose.pushPose();
        try{
            if(gun){
                pose.translate(side*(.4-.21*extension),-.34+.12*extension+.07*recoil,-.62-.21*extension+.12*recoil);
                pose.mulPose(Axis.YP.rotationDegrees(side*(69+18*extension)));
                pose.mulPose(Axis.XP.rotationDegrees(19*recoil-9*(1-extension)));
                pose.mulPose(Axis.ZP.rotationDegrees(side*(6+bank*.35f)));
            }else{
                pose.translate(side*(.37+blend*(angle-68)*.0021),-.32+.39*lift-.32*drop,-.72-depth*.48);
                pose.mulPose(Axis.YP.rotationDegrees(side*(9+blend*angle*.29f)));
                pose.mulPose(Axis.ZP.rotationDegrees(side*(-26+blend*(56-.8f*angle+bank))));
                pose.mulPose(Axis.XP.rotationDegrees(-43+blend*(pitch*.58f-21)));
            }
            float size=gun?.63f:.57f;
            pose.scale(size,size,size);
            mc.getItemRenderer().renderStatic(stack,ItemDisplayContext.NONE,e.getPackedLight(),OverlayTexture.NO_OVERLAY,pose,e.getMultiBufferSource(),mc.level,p.getId());
        }finally{pose.popPose();}
    }
}
