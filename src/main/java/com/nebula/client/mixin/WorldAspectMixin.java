package com.nebula.client.mixin;

import com.llamalad7.mixinextras.injector.ModifyExpressionValue;
import com.nebula.client.modules.visual.AspectRatioModule;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.EntityRenderer;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

@Mixin(EntityRenderer.class)
abstract class WorldAspectMixin {
    @ModifyExpressionValue(
        method = {"setupCameraTransform(FI)V", "renderHand(FI)V"},
        at = @At(value = "FIELD", target = "Lnet/minecraft/client/Minecraft;displayWidth:I", ordinal = 0),
        require = 2
    )
    private int nebula$projectionWidth(int nativeWidth) {
        int nativeHeight = Minecraft.getMinecraft().displayHeight;
        return AspectRatioModule.projectionWidth(nativeWidth, nativeHeight);
    }
}
