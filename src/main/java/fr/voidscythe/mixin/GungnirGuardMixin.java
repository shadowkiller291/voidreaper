package fr.voidscythe.mixin;

import fr.voidscythe.GungnirGuard;
import fr.voidscythe.BerserkerGuard;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Coerce;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/** Epic Fight 20.15.5's native guard skill, rather than vanilla item use. */
@Pseudo
@Mixin(targets="yesman.epicfight.skill.guard.GuardSkill",remap=false)
public abstract class GungnirGuardMixin {
    @Inject(method="isHoldingWeaponAvailable(Lyesman/epicfight/world/capabilities/entitypatch/player/PlayerPatch;Lyesman/epicfight/world/capabilities/item/CapabilityItem;Lyesman/epicfight/skill/guard/GuardSkill$BlockType;)Z",
            at=@At("HEAD"),cancellable=true,remap=false,require=0)
    private void astral$independentAxeGuard(@Coerce Object patch,@Coerce Object capability,@Coerce Object blockType,CallbackInfoReturnable<Boolean> ci){
        if(BerserkerGuard.usesCustomGuard(patch))ci.setReturnValue(false);
    }

    @Inject(method="getGuardMotion(Lyesman/epicfight/skill/SkillContainer;Lyesman/epicfight/world/capabilities/entitypatch/player/PlayerPatch;Lyesman/epicfight/world/capabilities/item/CapabilityItem;Lyesman/epicfight/skill/guard/GuardSkill$BlockType;)Lyesman/epicfight/api/animation/AnimationManager$AnimationAccessor;",
            at=@At("HEAD"),remap=false,require=0)
    private void astral$guardResult(@Coerce Object container,@Coerce Object patch,@Coerce Object capability,@Coerce Object blockType,CallbackInfoReturnable<Object> ci){
        GungnirGuard.nativeMotion(this,container,patch,blockType);
    }
    @Inject(method="dealEvent(Lyesman/epicfight/world/capabilities/entitypatch/player/PlayerPatch;Lyesman/epicfight/world/entity/eventlistener/TakeDamageEvent$Attack;Z)V",
            at=@At("TAIL"),remap=false,require=0)
    private void astral$guardContact(@Coerce Object patch,@Coerce Object event,boolean advanced,CallbackInfo ci){
        GungnirGuard.nativeParry(this,patch,event);
    }
}
