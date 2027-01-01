package fr.voidscythe;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Axis;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.blockentity.BlockEntityRenderer;
import net.minecraft.world.item.*;

final class TomeRenderer implements BlockEntityRenderer<AstralAltar.Tome>{
    private final ItemStack book=new ItemStack(VoidMod.GUIDE.get());
    @Override public void render(AstralAltar.Tome tome,float partial,PoseStack pose,MultiBufferSource buffers,int light,int overlay){
        var level=tome.getLevel();
        if(level==null)return;
        float t=level.getGameTime()%6283+partial;
        pose.pushPose();
        pose.translate(.5,1.31+.075*Math.sin(t*.1),.5);
        pose.mulPose(Axis.YP.rotation(t*.03f));
        pose.mulPose(Axis.XP.rotation(-.49f));
        pose.scale(.87f,.87f,.87f);
        Minecraft.getInstance().getItemRenderer().renderStatic(book,ItemDisplayContext.FIXED,15728880,overlay,pose,buffers,level,0);
        pose.popPose();
    }
}
