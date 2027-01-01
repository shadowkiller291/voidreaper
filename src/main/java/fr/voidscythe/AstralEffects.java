package fr.voidscythe;

import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.effect.*;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.ai.attributes.AttributeModifier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraftforge.registries.*;

/** All applications run on the server. Reapplication refreshes a single instance. */
final class AstralEffects {
    static final DeferredRegister<MobEffect> TYPES=DeferredRegister.create(ForgeRegistries.MOB_EFFECTS,VoidMod.MOD_ID);
    static final RegistryObject<MobEffect> STATIC_LOCK=TYPES.register("static_lock",()->
        new Curse(0xffcc48).addAttributeModifier(Attributes.MOVEMENT_SPEED,
            "2cf3f71d-09a2-4c35-8501-cff74460e1d1",-1,AttributeModifier.Operation.MULTIPLY_TOTAL));
    static final RegistryObject<MobEffect> SUNDER=TYPES.register("sunder",()->
        new Curse(0xda3850).addAttributeModifier(Attributes.ARMOR,
            "37fd73ab-eb6c-4970-9655-3dd7705b2bf3",-.2,AttributeModifier.Operation.MULTIPLY_TOTAL));
    static final RegistryObject<MobEffect> BLEED=TYPES.register("bleed",()->new Curse(0xb31c3d){
        @Override public boolean isDurationEffectTick(int duration,int amplifier){return duration%20==1;}
        @Override public void applyEffectTick(LivingEntity target,int amplifier){
            if(!target.level().isClientSide && target.isAlive())target.hurt(target.damageSources().magic(),1f);
        }
    });
    private static class Curse extends MobEffect {
        Curse(int color){super(MobEffectCategory.HARMFUL,color);}
    }

    private static void give(LivingEntity target,MobEffect effect,int ticks,int rank){
        if(!target.isAlive())return;
        target.addEffect(new MobEffectInstance(effect,ticks,rank-1,false,false,true));
    }
    static void eclipse(ServerPlayer p){
        give(p,MobEffects.MOVEMENT_SPEED,EclipseForm.DURATION,3);
        give(p,MobEffects.DAMAGE_BOOST,EclipseForm.DURATION,2);
        give(p,MobEffects.SLOW_FALLING,EclipseForm.DURATION,1);
    }
    static void wrath(ServerPlayer p){
        give(p,MobEffects.MOVEMENT_SPEED,180,2);
        give(p,MobEffects.DIG_SPEED,180,3);
    }
    static void blessing(ServerPlayer p){give(p,MobEffects.ABSORPTION,160,2);}
    static void vow(ServerPlayer p){
        int ticks=BerserkerRules.VOW_DURATION;
        give(p,MobEffects.DAMAGE_BOOST,ticks,3);
        give(p,MobEffects.DAMAGE_RESISTANCE,ticks,2);
        give(p,MobEffects.REGENERATION,ticks,1);
    }
    static void discharge(LivingEntity target){
        give(target,MobEffects.WEAKNESS,60,1);
        give(target,STATIC_LOCK.get(),target instanceof ServerPlayer?6:12,1);
    }
    static void wound(LivingEntity target){
        give(target,BLEED.get(),80,1);
        give(target,SUNDER.get(),80,1);
    }
    private AstralEffects(){}
}
