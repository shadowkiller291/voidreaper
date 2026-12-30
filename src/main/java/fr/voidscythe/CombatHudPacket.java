package fr.voidscythe;

import net.minecraft.network.FriendlyByteBuf;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.fml.DistExecutor;
import net.minecraftforge.network.NetworkEvent;
import java.util.function.Supplier;

/** Server-to-client only, fixed-size state (no arbitrary lists or client damage claims). */
record CombatHudPacket(boolean spear,int level,int stacks,int max,int resource,int capacity,int[] cooldowns) {
    static void encode(CombatHudPacket msg,FriendlyByteBuf b){
        b.writeBoolean(msg.spear);b.writeVarInt(msg.level);b.writeVarInt(msg.stacks);b.writeVarInt(msg.max);
        b.writeVarInt(msg.resource);b.writeVarInt(msg.capacity);
        for(int ticks:msg.cooldowns)b.writeVarInt(ticks);
    }
    static CombatHudPacket decode(FriendlyByteBuf b){
        boolean spear=b.readBoolean();int level=b.readVarInt(),stacks=b.readVarInt(),max=b.readVarInt();
        int resource=b.readVarInt(),capacity=b.readVarInt();int[] cd=new int[spear?8:4];
        for(int i=0;i<cd.length;i++)cd[i]=Math.max(0,Math.min(1200,b.readVarInt()));
        return new CombatHudPacket(spear,level,stacks,max,resource,capacity,cd);
    }
    static void handle(CombatHudPacket packet,Supplier<NetworkEvent.Context> context){
        context.get().enqueueWork(()->DistExecutor.unsafeRunWhenOn(Dist.CLIENT,()->()->ClientCombatHud.accept(packet)));
        context.get().setPacketHandled(true);
    }
}
