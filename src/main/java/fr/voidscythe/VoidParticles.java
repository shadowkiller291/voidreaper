package fr.voidscythe;

import net.minecraft.core.particles.ParticleType;
import net.minecraft.core.particles.SimpleParticleType;
import net.minecraftforge.registries.DeferredRegister;
import net.minecraftforge.registries.ForgeRegistries;
import net.minecraftforge.registries.RegistryObject;

final class VoidParticles {
    static final DeferredRegister<ParticleType<?>> TYPES =
            DeferredRegister.create(ForgeRegistries.PARTICLE_TYPES, VoidMod.MOD_ID);
    static final RegistryObject<SimpleParticleType> SPARK = TYPES.register("void_spark", () -> new SimpleParticleType(false));
    static final RegistryObject<SimpleParticleType> RING = TYPES.register("void_ring", () -> new SimpleParticleType(false));
    static final RegistryObject<SimpleParticleType> RIFT = TYPES.register("void_rift", () -> new SimpleParticleType(false));
    static final RegistryObject<SimpleParticleType> GUNGNIR_FRACTURE = TYPES.register("gungnir_fracture", () -> new SimpleParticleType(false));
    static final RegistryObject<SimpleParticleType> SEAL = TYPES.register("astral_seal", () -> new SimpleParticleType(false));
    private VoidParticles() {}
}
