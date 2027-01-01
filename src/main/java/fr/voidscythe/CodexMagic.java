package fr.voidscythe;

import com.mojang.math.Axis;
import net.minecraft.Util;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.world.item.ItemStack;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.client.event.RenderGuiEvent;
import net.minecraftforge.client.event.ScreenEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;

@Mod.EventBusSubscriber(modid=VoidMod.MOD_ID,value=Dist.CLIENT)
public final class CodexMagic {
    private static long born=-5000;
    static void start(){born=Util.getMillis();}
    @SubscribeEvent public static void inventory(ScreenEvent.Render.Post e){
        if(!(e.getScreen() instanceof CodexScreen))draw(e.getGuiGraphics());
    }
    @SubscribeEvent public static void hud(RenderGuiEvent.Post e){
        if(Minecraft.getInstance().screen==null)draw(e.getGuiGraphics());
    }
    private static void draw(GuiGraphics g){
        float t=(Util.getMillis()-born)/2100f;
        if(t<0||t>=1)return;
        var pose=g.pose();
        pose.pushPose();
        pose.translate(g.guiWidth()/2f,g.guiHeight()/2f,420);
        float zoom=Math.min(1,Math.min(t*5,(1-t)*6));
        pose.scale(zoom,zoom,1);
        for(int ring=0;ring<2;ring++){
            pose.pushPose();
            pose.mulPose(Axis.ZP.rotation(t*(ring==0?3:-5)));
            for(int i=0;i<48;i++){
                pose.mulPose(Axis.ZP.rotation((float)Math.PI/24));
                int y=ring==0?-50:-39;
                g.fill(-4,y,4,y+1,0xffcb93ff);
                if(i%4==0){
                    g.fill(-1,y-4,1,y+5,0xffffdf93);
                    g.fill(-3,y-3,3,y-2,0xfff5e1ff);
                }
            }
            pose.popPose();
        }
        cover(g,3.8f,t*6.283f);
        pose.popPose();
    }
    static void cover(GuiGraphics g,float size,float spin){
        var pose=g.pose();pose.pushPose();
        pose.mulPose(Axis.YP.rotation(spin));
        pose.scale(size,size,1);
        g.renderItem(new ItemStack(VoidMod.GUIDE.get()),-8,-8);
        pose.popPose();
    }
}
