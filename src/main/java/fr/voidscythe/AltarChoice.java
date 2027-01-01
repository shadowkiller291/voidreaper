package fr.voidscythe;
import net.minecraft.core.BlockPos;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraftforge.network.NetworkEvent;
import java.util.function.Supplier;

record AltarChoice(BlockPos pos,int index){
    static void encode(AltarChoice c,FriendlyByteBuf b){b.writeBlockPos(c.pos);b.writeByte(c.index);}
    static AltarChoice decode(FriendlyByteBuf b){return new AltarChoice(b.readBlockPos(),b.readUnsignedByte());}
    static void handle(AltarChoice c,Supplier<NetworkEvent.Context> ctx){
        var context=ctx.get();
        context.enqueueWork(()->{if(context.getSender()!=null)AstralAltar.apply(context.getSender(),c.pos,c.index);});
        context.setPacketHandled(true);
    }
}
