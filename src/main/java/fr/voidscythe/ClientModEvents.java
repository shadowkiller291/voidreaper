package fr.voidscythe;

import net.minecraft.client.KeyMapping;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.client.event.RegisterKeyMappingsEvent;
import net.minecraftforge.client.event.EntityRenderersEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;
import org.lwjgl.glfw.GLFW;

@Mod.EventBusSubscriber(modid = VoidMod.MOD_ID, bus = Mod.EventBusSubscriber.Bus.MOD, value = Dist.CLIENT)
public final class ClientModEvents {
    public static final KeyMapping TWIN_GUARD=new KeyMapping("key.voidscythe.twin_guard",GLFW.GLFW_KEY_G,"key.categories.voidscythe");
    public static final KeyMapping[] KEYS = new KeyMapping[4];

    static {
        int[] codes = {GLFW.GLFW_KEY_Z, GLFW.GLFW_KEY_X, GLFW.GLFW_KEY_C, GLFW.GLFW_KEY_V};
        for (int i = 0; i < 4; i++) {
            KEYS[i] = new KeyMapping("key.voidscythe.skill" + i, codes[i], "key.categories.voidscythe");
        }
    }

    private ClientModEvents() {}
    @SubscribeEvent public static void registerEntityRenderers(EntityRenderersEvent.RegisterRenderers e){
        e.registerEntityRenderer(VoidMod.GUNGNIR_PROJECTILE.get(),GungnirRenderer::new);
        e.registerBlockEntityRenderer(AstralAltar.TOME.get(),ctx->new TomeRenderer());
    }

    @SubscribeEvent
    public static void registerKeys(RegisterKeyMappingsEvent e) {
        e.register(TWIN_GUARD);
        for (KeyMapping k : KEYS) e.register(k);
    }
}
