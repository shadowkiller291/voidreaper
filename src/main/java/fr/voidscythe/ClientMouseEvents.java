package fr.voidscythe;

import net.minecraft.client.Minecraft;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.client.event.InputEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;
import org.lwjgl.glfw.GLFW;

@Mod.EventBusSubscriber(modid = VoidMod.MOD_ID, value = Dist.CLIENT)
public final class ClientMouseEvents {
    private ClientMouseEvents() {}

    @SubscribeEvent
    public static void onMouse(InputEvent.MouseButton.Pre e) {
        Minecraft mc = Minecraft.getInstance();
        if (mc.player == null || mc.screen != null || e.getAction() != GLFW.GLFW_PRESS) return;
        if (!(mc.player.getMainHandItem().getItem() instanceof VoidScytheItem) && !(mc.player.getMainHandItem().getItem() instanceof GungnirItem)) return;
        int b = e.getButton();
        if (b == GLFW.GLFW_MOUSE_BUTTON_LEFT) ModNetwork.CHANNEL.sendToServer(new ClickPacket(0));
        else if (b == GLFW.GLFW_MOUSE_BUTTON_RIGHT) ModNetwork.CHANNEL.sendToServer(new ClickPacket(1));
    }
}
