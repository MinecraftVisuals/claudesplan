package com.fuchsiaambience.mixin;

import java.util.List;

import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

import net.minecraft.resources.Identifier;
import net.minecraft.server.packs.resources.MultiPackResourceManager;
import net.minecraft.server.packs.resources.Resource;

@Mixin(value = MultiPackResourceManager.class, priority = 2000)
public abstract class MultiPackResourceManagerMixin {
    @Inject(
            method = "getResourceStack",
            at = @At("RETURN"),
            cancellable = true,
            order = 20000
    )
    private void fuchsiaAmbience$preferVanillaItemTexture(
            Identifier id,
            CallbackInfoReturnable<List<Resource>> cir
    ) {
        if (!"minecraft".equals(id.getNamespace())
                || !id.getPath().startsWith("textures/item/")) {
            return;
        }

        for (Resource resource : cir.getReturnValue()) {
            if ("vanilla".equals(resource.sourcePackId())) {
                cir.setReturnValue(List.of(resource));
                return;
            }
        }
    }
}
