package fr.voidscythe;

import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.server.level.ServerPlayer;
import net.minecraftforge.network.NetworkEvent;

import java.util.function.Supplier;

/** Client -> serveur : clic souris avec la faux en main (0 = gauche, 1 = droit). */
public class ClickPacket {
    private final int button;

    public ClickPacket(int button) { this.button = button; }

    public static void encode(ClickPacket m, FriendlyByteBuf buf) { buf.writeByte(m.button); }

    public static ClickPacket decode(FriendlyByteBuf buf) { return new ClickPacket(buf.readByte()); }

    public static void handle(ClickPacket m, Supplier<NetworkEvent.Context> ctx) {
        ctx.get().enqueueWork(() -> {
            ServerPlayer p = ctx.get().getSender();
            if(p!=null && ChronoCombat.held(p)){ChronoCombat.input(p,m.button);return;}
            if (p != null && (m.button==2 || m.button==3)) {
                BerserkerGuard.input(p,m.button==2);
            } else if (p != null && (m.button==0 || m.button==1)) {
                if (GungnirSkills.held(p)) GungnirSkills.click(p,m.button);
                else VoidCombos.onClick(p,m.button);
            }
        });
        ctx.get().setPacketHandled(true);
    }
}
