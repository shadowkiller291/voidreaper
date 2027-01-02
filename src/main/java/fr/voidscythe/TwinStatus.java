package fr.voidscythe;

import java.util.function.Supplier;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.fml.DistExecutor;
import net.minecraftforge.network.NetworkEvent;

record TwinStatus(int stance,int count,int waves,int energy,int innate,int charge,int route,int index,int serial,int remaining,int grade,int dodge,int parry,int streak,int powered){
    static void encode(TwinStatus s,FriendlyByteBuf b){
        for(int x:new int[]{s.stance,s.count,s.waves,s.energy,s.innate,s.charge,s.route,s.index,s.serial,s.remaining,s.grade,s.dodge,s.parry,s.streak,s.powered})b.writeVarInt(x);
    }
    static TwinStatus decode(FriendlyByteBuf b){
        return new TwinStatus(b.readVarInt(),b.readVarInt(),b.readVarInt(),b.readVarInt(),b.readVarInt(),b.readVarInt(),b.readVarInt(),b.readVarInt(),b.readVarInt(),b.readVarInt(),b.readVarInt(),b.readVarInt(),b.readVarInt(),b.readVarInt(),b.readVarInt());
    }
    static void handle(TwinStatus m,Supplier<NetworkEvent.Context> ctx){
        ctx.get().enqueueWork(()->DistExecutor.unsafeRunWhenOn(Dist.CLIENT,()->()->TwinClient.accept(m)));
        ctx.get().setPacketHandled(true);
    }
}
