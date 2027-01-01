package fr.voidscythe;

import net.minecraft.network.FriendlyByteBuf;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.fml.DistExecutor;
import net.minecraftforge.network.NetworkEvent;
import java.util.function.Supplier;

record MotionCue(int move,int duration){
    static void encode(MotionCue m,FriendlyByteBuf b){b.writeByte(m.move);b.writeByte(m.duration);}
    static MotionCue decode(FriendlyByteBuf b){return new MotionCue(b.readUnsignedByte(),b.readUnsignedByte());}
    static void handle(MotionCue m,Supplier<NetworkEvent.Context> ctx){
        ctx.get().enqueueWork(()->DistExecutor.unsafeRunWhenOn(Dist.CLIENT,()->()->FinalityHands.begin(m)));
        ctx.get().setPacketHandled(true);
    }
}
