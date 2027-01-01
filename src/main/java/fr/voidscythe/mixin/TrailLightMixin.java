package fr.voidscythe.mixin;

import fr.voidscythe.ClientTrailLight;
import net.minecraft.world.phys.Vec3;
import org.spongepowered.asm.mixin.*;
import org.spongepowered.asm.mixin.injection.*;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import java.util.List;

@Pseudo
@Mixin(targets="yesman.epicfight.client.particle.AbstractTrailParticle",remap=false)
public abstract class TrailLightMixin {
    @Shadow @Final protected List<?> trailEdges;
    @Inject(method="makeTrailEdges",at=@At("RETURN"),remap=false,require=0)
    private void astral$light(List<Vec3> start,List<Vec3> end,List<?> output,CallbackInfo ci){
        if(output==trailEdges && !start.isEmpty() && start.size()==end.size())
            ClientTrailLight.sample(this,start.get(start.size()-1),end.get(end.size()-1));
    }
}
