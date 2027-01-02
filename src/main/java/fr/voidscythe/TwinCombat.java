package fr.voidscythe;

import net.minecraft.world.entity.player.Player;
import net.minecraft.world.InteractionHand;
import yesman.epicfight.world.capabilities.EpicFightCapabilities;
import yesman.epicfight.world.capabilities.entitypatch.player.PlayerPatch;
import yesman.epicfight.world.capabilities.item.CapabilityItem;

final class TwinCombat {
    static boolean active(Player player){
        if(player==null||Finality.mode(player)!=3||!player.isAlive()||player.isSpectator()||player.isPassenger())return false;
        PlayerPatch<?> patch=EpicFightCapabilities.getEntityPatch(player,PlayerPatch.class);
        return patch!=null&&patch.isEpicFightMode();
    }
    static boolean linked(Player player){
        PlayerPatch<?> patch=EpicFightCapabilities.getEntityPatch(player,PlayerPatch.class);
        if(patch==null)return false;
        var main=patch.getHoldingItemCapability(InteractionHand.MAIN_HAND);
        return main.getStyle(patch)==CapabilityItem.Styles.TWO_HAND&&main.checkOffhandValid(patch);
    }
}
