package fr.voidscythe;

import net.minecraft.server.level.ServerPlayer;
import net.minecraftforge.event.TickEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;
import net.minecraftforge.network.PacketDistributor;

/** Small, periodic authoritative HUD snapshot; zero packets when neither weapon is held. */
@Mod.EventBusSubscriber(modid=VoidMod.MOD_ID)
public final class CombatHud {
    private CombatHud(){}
    @SubscribeEvent public static void tick(TickEvent.PlayerTickEvent event){
        if(event.phase!=TickEvent.Phase.END || !(event.player instanceof ServerPlayer p)
                || !p.isAlive() || p.isSpectator() || p.tickCount%5!=0)return;
        var stack=p.getMainHandItem();
        boolean spear=stack.getItem() instanceof GungnirItem;
        if(stack.getItem() instanceof BerserkerItem){
            var charge=EchoFinisher.hudCharge(p,2);
            if(charge==null)charge=new EchoFinisher.HudCharge(-1,1,0,BerserkerRules.INNATE_CHARGE);
            ModNetwork.CHANNEL.send(PacketDistributor.PLAYER.with(()->p),new CombatHudPacket(2,p.experienceLevel,charge.stacks(),charge.max(),charge.resource(),charge.capacity(),BerserkerSkills.remaining(p)));
            return;
        }
        if(!spear&&!(stack.getItem() instanceof VoidScytheItem))return;
        var charge=EchoFinisher.hudCharge(p,spear);
        if(charge==null)charge=new EchoFinisher.HudCharge(-1,spear?1:10,0,spear?GungnirRules.INNATE_CHARGE:20);
        ModNetwork.CHANNEL.send(PacketDistributor.PLAYER.with(()->p),new CombatHudPacket(spear,
            spear?0:VoidScytheItem.getLevel(stack),charge.stacks(),charge.max(),charge.resource(),charge.capacity(),
            spear?GungnirSkills.remaining(p):VoidSkills.remaining(p)));
    }
}
