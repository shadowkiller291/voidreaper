package fr.voidscythe;
import net.minecraft.core.BlockPos;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.fml.DistExecutor;
import net.minecraftforge.network.NetworkEvent;
import java.util.function.Supplier;

record ForgeCue(BlockPos pos,int type){
    static void encode(ForgeCue c,FriendlyByteBuf b){b.writeBlockPos(c.pos);b.writeByte(c.type);}
    static ForgeCue decode(FriendlyByteBuf b){return new ForgeCue(b.readBlockPos(),b.readUnsignedByte());}
    static void handle(ForgeCue c,Supplier<NetworkEvent.Context> ctx){
        ctx.get().enqueueWork(()->DistExecutor.unsafeRunWhenOn(Dist.CLIENT,()->()->ForgeScene.begin(c)));
        ctx.get().setPacketHandled(true);
    }
}
