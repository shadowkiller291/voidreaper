package fr.voidscythe;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.server.level.ServerPlayer;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.fml.DistExecutor;
import net.minecraftforge.network.NetworkEvent;
import net.minecraftforge.network.PacketDistributor;
import java.util.function.Supplier;

record ChronoPacket(int mode,int bits,int index,int errors,int elapsed,String prefix,int[] cd){
    static void encode(ChronoPacket m,FriendlyByteBuf b){
        b.writeInt(m.mode);b.writeInt(m.bits);b.writeInt(m.index);b.writeInt(m.errors);
        b.writeInt(m.elapsed);b.writeUtf(m.prefix,8);
        for(int x:m.cd)b.writeInt(x);
    }
    static ChronoPacket decode(FriendlyByteBuf b){
        return new ChronoPacket(b.readInt(),b.readInt(),b.readInt(),b.readInt(),b.readInt(),b.readUtf(8),
            new int[]{b.readInt(),b.readInt(),b.readInt(),b.readInt()});
    }
    static void handle(ChronoPacket m,Supplier<NetworkEvent.Context> ctx){
        ctx.get().enqueueWork(()->DistExecutor.unsafeRunWhenOn(Dist.CLIENT,()->()->ChronoClient.accept(m)));
        ctx.get().setPacketHandled(true);
    }
    void send(ServerPlayer p){ModNetwork.CHANNEL.send(PacketDistributor.PLAYER.with(()->p),this);}
}
