package fr.voidscythe;

import net.minecraftforge.event.entity.player.PlayerEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;

/** Releases transient per-player combat state when a player leaves the server. */
@Mod.EventBusSubscriber(modid = VoidMod.MOD_ID)
public final class VoidPlayerCleanup {
    private VoidPlayerCleanup() {}

    @SubscribeEvent
    public static void onLogout(PlayerEvent.PlayerLoggedOutEvent event) {
        var playerId = event.getEntity().getUUID();
        if(event.getEntity() instanceof net.minecraft.server.level.ServerPlayer p)EchoFinisher.clearPlayer(p);
        VoidCombos.clearPlayer(playerId);
        VoidSkills.clearPlayer(playerId);
    }
}
