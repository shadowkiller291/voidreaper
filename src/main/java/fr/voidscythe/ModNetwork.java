package fr.voidscythe;

import net.minecraft.resources.ResourceLocation;
import net.minecraftforge.network.NetworkRegistry;
import net.minecraftforge.network.simple.SimpleChannel;

public final class ModNetwork {
    private static final String PROTOCOL = "16";

    public static final SimpleChannel CHANNEL = NetworkRegistry.newSimpleChannel(
            new ResourceLocation(VoidMod.MOD_ID, "main"), () -> PROTOCOL, PROTOCOL::equals, PROTOCOL::equals);

    private ModNetwork() {}

    public static void register() {
        CHANNEL.registerMessage(9,TwinPress.class,TwinPress::encode,TwinPress::decode,TwinPress::handle,java.util.Optional.of(net.minecraftforge.network.NetworkDirection.PLAY_TO_SERVER));
        CHANNEL.registerMessage(10,TwinStatus.class,TwinStatus::encode,TwinStatus::decode,TwinStatus::handle,java.util.Optional.of(net.minecraftforge.network.NetworkDirection.PLAY_TO_CLIENT));
        CHANNEL.registerMessage(8,MotionCue.class,MotionCue::encode,MotionCue::decode,MotionCue::handle,java.util.Optional.of(net.minecraftforge.network.NetworkDirection.PLAY_TO_CLIENT));
        CHANNEL.registerMessage(4,CutPacket.class,CutPacket::encode,CutPacket::decode,CutPacket::handle,java.util.Optional.of(net.minecraftforge.network.NetworkDirection.PLAY_TO_CLIENT));
        CHANNEL.registerMessage(7,AltarChoice.class,AltarChoice::encode,AltarChoice::decode,AltarChoice::handle,java.util.Optional.of(net.minecraftforge.network.NetworkDirection.PLAY_TO_SERVER));
        CHANNEL.registerMessage(6,CodexSpark.class,CodexSpark::encode,CodexSpark::decode,CodexSpark::handle,java.util.Optional.of(net.minecraftforge.network.NetworkDirection.PLAY_TO_CLIENT));
        CHANNEL.registerMessage(5,ForgeCue.class,ForgeCue::encode,ForgeCue::decode,ForgeCue::handle,java.util.Optional.of(net.minecraftforge.network.NetworkDirection.PLAY_TO_CLIENT));
        CHANNEL.registerMessage(3,ChronoPacket.class,ChronoPacket::encode,ChronoPacket::decode,ChronoPacket::handle,java.util.Optional.of(net.minecraftforge.network.NetworkDirection.PLAY_TO_CLIENT));
        CHANNEL.registerMessage(0, SkillPacket.class, SkillPacket::encode, SkillPacket::decode, SkillPacket::handle);
        CHANNEL.registerMessage(1, ClickPacket.class, ClickPacket::encode, ClickPacket::decode, ClickPacket::handle);
        CHANNEL.registerMessage(2, CombatHudPacket.class, CombatHudPacket::encode, CombatHudPacket::decode, CombatHudPacket::handle,
                java.util.Optional.of(net.minecraftforge.network.NetworkDirection.PLAY_TO_CLIENT));
    }
}
