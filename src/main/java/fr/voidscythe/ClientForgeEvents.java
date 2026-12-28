package fr.voidscythe;

import net.minecraft.client.Minecraft;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.event.TickEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;

@Mod.EventBusSubscriber(modid = VoidMod.MOD_ID, value = Dist.CLIENT)
public final class ClientForgeEvents {
    private ClientForgeEvents() {}

    @SubscribeEvent
    public static void onClientTick(TickEvent.ClientTickEvent e) {
        if (e.phase != TickEvent.Phase.END || Minecraft.getInstance().player == null) return;
        for (int i = 0; i < ClientModEvents.KEYS.length; i++) {
            while (ClientModEvents.KEYS[i].consumeClick()) {
                boolean spear=Minecraft.getInstance().player.getMainHandItem().getItem() instanceof GungnirItem;
                int skill=i+(spear && Minecraft.getInstance().player.isShiftKeyDown()?4:0);
                ModNetwork.CHANNEL.sendToServer(new SkillPacket(skill));
            }
        }
    }
}
