package fr.voidscythe.mixin;

import fr.voidscythe.EpicFightCombatHooks;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Coerce;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/** Epic Fight 20.15.5: WoM phases can override the weapon's max_strikes attribute. */
@Pseudo
@Mixin(targets="yesman.epicfight.api.animation.types.AttackAnimation",remap=false)
public abstract class AttackAnimationMixin {
    @Inject(method="getMaxStrikes",at=@At("HEAD"),cancellable=true,remap=false,require=0)
    private void astral$gungnirTargets(@Coerce Object patch,@Coerce Object phase,CallbackInfoReturnable<Integer> cir){
        if(EpicFightCombatHooks.unlimitedSpear(this,patch,phase))cir.setReturnValue(Integer.MAX_VALUE);
    }
}
