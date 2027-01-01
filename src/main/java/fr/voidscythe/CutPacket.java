package fr.voidscythe;

import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.phys.Vec3;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.fml.DistExecutor;
import net.minecraftforge.network.NetworkEvent;
import net.minecraftforge.network.PacketDistributor;
import java.util.function.Supplier;

record CutPacket(Vec3 start, Vec3 end, boolean heavy, int vanishId) {
    static void send(ServerPlayer p, Vec3 a, Vec3 b, boolean heavy) {
        send(p,a,b,heavy,-1);
    }
    static void send(ServerPlayer p, Vec3 a, Vec3 b, boolean heavy,int vanishId) {
        if(a.distanceToSqr(b)<.01)return;
        ModNetwork.CHANNEL.send(PacketDistributor.TRACKING_ENTITY_AND_SELF.with(()->p),new CutPacket(a,b,heavy,vanishId));
    }
    static void encode(CutPacket m,FriendlyByteBuf b){
        for(Vec3 v:new Vec3[]{m.start,m.end})b.writeDouble(v.x).writeDouble(v.y).writeDouble(v.z);
        b.writeBoolean(m.heavy);
        b.writeVarInt(m.vanishId);
    }
    private static Vec3 point(FriendlyByteBuf b){return new Vec3(b.readDouble(),b.readDouble(),b.readDouble());}
    static CutPacket decode(FriendlyByteBuf b){return new CutPacket(point(b),point(b),b.readBoolean(),b.readVarInt());}
    static void handle(CutPacket m,Supplier<NetworkEvent.Context> ctx){
        ctx.get().enqueueWork(()->DistExecutor.unsafeRunWhenOn(Dist.CLIENT,()->()->ClientCuts.add(m)));
        ctx.get().setPacketHandled(true);
    }
}
