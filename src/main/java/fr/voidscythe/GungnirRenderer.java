package fr.voidscythe;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Axis;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.entity.EntityRenderer;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.client.renderer.entity.ItemRenderer;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.client.renderer.texture.TextureAtlas;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.Mth;
import net.minecraft.world.item.ItemDisplayContext;
import net.minecraft.world.item.ItemStack;

/** Render the same lightweight lance mesh along its flight direction. */
public final class GungnirRenderer extends EntityRenderer<GungnirProjectile> {
    private final ItemRenderer items;
    private ItemStack visual;
    public GungnirRenderer(EntityRendererProvider.Context ctx){super(ctx);items=ctx.getItemRenderer();shadowRadius=0;}
    @Override public void render(GungnirProjectile spear,float yaw,float partial,PoseStack pose,MultiBufferSource buffers,int light){
        if(visual==null)visual=new ItemStack(VoidMod.GUNGNIR.get());
        pose.pushPose();
        pose.mulPose(Axis.YP.rotationDegrees(Mth.lerp(partial,spear.yRotO,spear.getYRot())-90));
        pose.mulPose(Axis.ZP.rotationDegrees(Mth.lerp(partial,spear.xRotO,spear.getXRot())-90));
        pose.scale(.8f,.8f,.8f);
        items.renderStatic(visual,ItemDisplayContext.NONE,light,OverlayTexture.NO_OVERLAY,pose,buffers,spear.level(),spear.getId());
        pose.popPose();
        super.render(spear,yaw,partial,pose,buffers,light);
    }
    @Override public ResourceLocation getTextureLocation(GungnirProjectile spear){return TextureAtlas.LOCATION_BLOCKS;}
}
