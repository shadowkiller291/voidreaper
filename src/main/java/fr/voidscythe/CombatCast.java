package fr.voidscythe;

import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.item.ItemStack;
import net.minecraftforge.event.TickEvent;
import net.minecraftforge.event.entity.player.PlayerEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;
import java.util.WeakHashMap;
import java.lang.ref.WeakReference;

/** One cast lock across both weapons. Delayed effects belong to a specific hand, world and wielding epoch. */
@Mod.EventBusSubscriber(modid=VoidMod.MOD_ID)
public final class CombatCast {
    private static final WeakHashMap<ServerPlayer,State> STATES=new WeakHashMap<>();
    private static final class State {
        ItemStack held;
        ServerLevel level;
        long epoch, busyUntil;
        boolean live;
    }
    static final class Token {
        final WeakReference<ServerPlayer> owner;
        final State state;
        final long epoch;
        Token(ServerPlayer p,State s){owner=new WeakReference<>(p);state=s;epoch=s.epoch;}
        boolean valid(){
            ServerPlayer player=owner.get();
            if(player==null || !live(player))return false;
            State current=STATES.get(player);
            return current==state && observe(player).epoch==epoch;
        }
    }
    private CombatCast(){}
    private static boolean live(ServerPlayer p) {
        return p.isAlive() && !p.isSpectator() && p.getServer()!=null
                && p.getServer().getPlayerList().getPlayer(p.getUUID())==p;
    }
    static long now(ServerPlayer p){return p.serverLevel().getServer().overworld().getGameTime();}
    private static State observe(ServerPlayer p){
        State s=STATES.computeIfAbsent(p,k->new State());
        ItemStack held=p.getMainHandItem();
        if(s.held!=held || s.level!=p.serverLevel() || s.live!=live(p)){
            s.held=held;s.level=p.serverLevel();s.live=live(p);s.epoch++;
        }
        return s;
    }
    static boolean busy(ServerPlayer p){return now(p)<observe(p).busyUntil;}
    static Token start(ServerPlayer p,int ticks){
        if(!live(p))return null;
        State s=observe(p);
        long now=now(p);
        if(now<s.busyUntil)return null;
        s.busyUntil=now+Math.max(1,ticks);
        return new Token(p,s);
    }
    static Token capture(ServerPlayer p){return live(p)?new Token(p,observe(p)):null;}
    // Capturing after a deliberate item transformation creates a new, distinct epoch.
    @SubscribeEvent public static void tick(TickEvent.PlayerTickEvent event){
        if(event.phase==TickEvent.Phase.END && event.player instanceof ServerPlayer p && STATES.containsKey(p))observe(p);
    }
    @SubscribeEvent public static void logout(PlayerEvent.PlayerLoggedOutEvent event){
        if(event.getEntity() instanceof ServerPlayer p)STATES.remove(p);
    }
    @SubscribeEvent public static void dimension(PlayerEvent.PlayerChangedDimensionEvent event){
        if(event.getEntity() instanceof ServerPlayer p && STATES.containsKey(p))observe(p);
    }
}
