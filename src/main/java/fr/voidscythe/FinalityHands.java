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
        double lift=Math.sin(Math.PI*t);
        int beats=switch(id){case 23,28,29->4;case 26,33,36,38->3;case 24,34->2;default->1;};
        double sweep=Math.sin(2*Math.PI*beats*t)*lift;
        double recoil=Math.pow(Math.max(0,Math.sin(2*Math.PI*beats*t-.75)),3)*lift;
        if(id==37||id==27)recoil=Math.exp(-150*Math.pow(t-(id==37?.68:.49),2));
        e.setCanceled(true);
        var pose=e.getPoseStack();
        pose.pushPose();
        try{
            pose.translate(side*(.37-(gun?.18:.26)*lift),-.31+.09*lift+(gun?.08*recoil:.14*sweep),-.72+.12*recoil);
            pose.mulPose(Axis.YP.rotationDegrees((float)(side*(gun?76:12+46*sweep))));
            pose.mulPose(Axis.ZP.rotationDegrees((float)(gun?18*recoil:side*(-32+85*sweep+(id==33?360*t:0)))));
            pose.mulPose(Axis.XP.rotationDegrees(gun?0:-38));
            float size=gun?.63f:.57f;
            pose.scale(size,size,size);
            mc.getItemRenderer().renderStatic(stack,ItemDisplayContext.NONE,e.getPackedLight(),OverlayTexture.NO_OVERLAY,pose,e.getMultiBufferSource(),mc.level,p.getId());
        }finally{pose.popPose();}
    }
}
