package fr.voidscythe.mixin;

import fr.voidscythe.EpicFightCombatHooks;
import java.util.List;
import net.minecraft.world.entity.Entity;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Coerce;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/** Only the two Astral Paradox scythe items, when using a shared external swing. */
@Pseudo
@Mixin(targets="yesman.epicfight.api.animation.types.AttackAnimation$Phase",remap=false)
public abstract class AttackPhaseMixin {
    @Inject(method="getCollidingEntities",at=@At("HEAD"),cancellable=true,remap=false,require=0)
    private void astral$blade(@Coerce Object patch,@Coerce Object animation,float from,float to,float speed,
                             CallbackInfoReturnable<List<Entity>> cir){
        List<Entity> hits=EpicFightCombatHooks.sharedScythe(this,patch,animation,from,to,speed);
        if(hits!=null)cir.setReturnValue(hits);
    }
}
