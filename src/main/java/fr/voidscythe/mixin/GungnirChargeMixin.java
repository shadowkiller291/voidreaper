package fr.voidscythe.mixin;

import fr.voidscythe.EpicFightCombatHooks;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** EF 20.15.5: this callback does nothing except add basic attack damage to innate consumption. */
@Pseudo
@Mixin(targets="yesman.epicfight.world.capabilities.entitypatch.player.ServerPlayerPatch",remap=false)
public abstract class GungnirChargeMixin {
    @Inject(method="lambda$onJoinWorld$0(Lyesman/epicfight/world/entity/eventlistener/DealDamageEvent$Damage;)V",
            at=@At("HEAD"),cancellable=true,remap=false,require=0)
    private void astral$killOnlyCharge(CallbackInfo ci){
        if(EpicFightCombatHooks.suppressSpearDamageCharge(this))ci.cancel();
    }
}
