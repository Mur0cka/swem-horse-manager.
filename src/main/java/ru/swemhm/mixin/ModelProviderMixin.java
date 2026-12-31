package ru.swemhm.mixin;

import net.minecraft.resources.ResourceLocation;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Coerce;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;
import ru.swemhm.client.Models;

@Mixin(targets = "com.evangelix.swemaddendum.abstract_steed.AbstractSteedModelProvider", remap = false)
public abstract class ModelProviderMixin {
    @Inject(method = "getModelLocation(Lcom/alaharranhonor/swem/forge/entities/horse/SWEMHorseEntity;)Lnet/minecraft/resources/ResourceLocation;",
            at = @At("HEAD"), cancellable = true, remap = false)
    private void swemhm$customModel(@Coerce Object horse, CallbackInfoReturnable<ResourceLocation> cir) {
        ResourceLocation model = Models.override(horse);
        if (model != null) cir.setReturnValue(model);
    }
}
