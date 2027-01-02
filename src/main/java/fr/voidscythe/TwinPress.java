package fr.voidscythe;

import net.minecraft.network.FriendlyByteBuf;
import net.minecraftforge.network.NetworkEvent;
import java.util.function.Supplier;

record TwinPress(int button,boolean down,int token){
    static void encode(TwinPress a,FriendlyByteBuf b){b.writeByte(a.button).writeBoolean(a.down);b.writeVarInt(a.token);}
    static TwinPress decode(FriendlyByteBuf b){return new TwinPress(b.readUnsignedByte(),b.readBoolean(),b.readVarInt());}
    static void handle(TwinPress a,Supplier<NetworkEvent.Context> context){
        var c=context.get();var p=c.getSender();
        if(p!=null&&a.button<=2)c.enqueueWork(()->Finality.input(p,a));
        c.setPacketHandled(true);
    }
}
