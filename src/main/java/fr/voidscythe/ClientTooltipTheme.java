package fr.voidscythe;

import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.client.event.RenderTooltipEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;

/** A static, low-cost cosmic tooltip. Applies only to our two scythe items. */
@Mod.EventBusSubscriber(modid=VoidMod.MOD_ID,value=Dist.CLIENT)
public final class ClientTooltipTheme {
    private ClientTooltipTheme() {}

    @SubscribeEvent public static void colors(RenderTooltipEvent.Color event) {
        if (event.getItemStack().getItem() instanceof GungnirItem){
            event.setBackgroundStart(0xF6100D08);event.setBackgroundEnd(0xF61E160B);
            event.setBorderStart(0xFFFFD16A);event.setBorderEnd(0xFF745020);return;
        }
        if (!(event.getItemStack().getItem() instanceof VoidScytheItem)) return;
        event.setBackgroundStart(0xF6090612);
        event.setBackgroundEnd(0xF6140B23);
        event.setBorderStart(0xFFBD88FF);
        event.setBorderEnd(0xFF442479);
    }
}
