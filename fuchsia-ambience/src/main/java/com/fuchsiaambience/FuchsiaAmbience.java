package com.fuchsiaambience;

import net.fabricmc.api.ModInitializer;
import net.fabricmc.fabric.api.particle.v1.FabricParticleTypes;
import net.minecraft.core.Registry;
import net.minecraft.core.particles.SimpleParticleType;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.Identifier;

public class FuchsiaAmbience implements ModInitializer {
    public static final String MOD_ID = "fuchsiaambience";

    // The custom fuchsia glow particle. Its look comes from:
    //   assets/fuchsiaambience/particles/fuchsia_glow.json
    //   assets/fuchsiaambience/textures/particle/fuchsia_glow.png
    public static final SimpleParticleType FUCHSIA_GLOW = FabricParticleTypes.simple();

    public static Identifier id(String path) {
        return Identifier.fromNamespaceAndPath(MOD_ID, path);
    }

    @Override
    public void onInitialize() {
        Registry.register(BuiltInRegistries.PARTICLE_TYPE, id("fuchsia_glow"), FUCHSIA_GLOW);
    }
}
