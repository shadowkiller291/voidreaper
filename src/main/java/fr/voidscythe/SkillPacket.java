package fr.voidscythe;

import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.server.level.ServerPlayer;
import net.minecraftforge.network.NetworkEvent;

import java.util.function.Supplier;

/** Client -> serveur : le joueur appuie sur une touche de compétence (0 à 3). */
public class SkillPacket {
    private final int skill;

    public SkillPacket(int skill) { this.skill = skill; }

    public static void encode(SkillPacket m, FriendlyByteBuf buf) { buf.writeByte(m.skill); }

    public static SkillPacket decode(FriendlyByteBuf buf) { return new SkillPacket(buf.readByte()); }

    public static void handle(SkillPacket m, Supplier<NetworkEvent.Context> ctx) {
        ctx.get().enqueueWork(() -> {
            ServerPlayer p = ctx.get().getSender();
            if (p != null) {
                if(m.skill==10||m.skill==11){Finality.guard(p,m.skill==10);return;}
                if(Finality.twin(p.getMainHandItem())){Finality.cast(p,m.skill);return;}
                if(ChronoCombat.held(p)){if(m.skill==3)ChronoCombat.toggle(p);return;}
                if (BerserkerSkills.held(p)) BerserkerSkills.cast(p,m.skill);
                else if (GungnirSkills.held(p)) GungnirSkills.cast(p,m.skill);
                else VoidSkills.cast(p,m.skill);
            }
        });
        ctx.get().setPacketHandled(true);
    }
}
