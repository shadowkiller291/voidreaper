package fr.voidscythe;

import net.minecraft.network.FriendlyByteBuf;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.fml.DistExecutor;
import net.minecraftforge.network.NetworkEvent;
import java.util.function.Supplier;

record CodexSpark(){
    static void encode(CodexSpark msg,FriendlyByteBuf b){}
    static CodexSpark decode(FriendlyByteBuf b){return new CodexSpark();}
    static void handle(CodexSpark msg,Supplier<NetworkEvent.Context> context){
        context.get().enqueueWork(()->DistExecutor.unsafeRunWhenOn(Dist.CLIENT,()->CodexMagic::start));
        context.get().setPacketHandled(true);
    }
}
