package org.taumc.celeritas.mixin.core;

//? if >=1.8 {
/*import net.minecraft.client.Minecraft;
import net.minecraft.client.render.GameRenderer;
import net.minecraft.entity.Entity;
import net.minecraft.world.dimension.Dimension;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Redirect;
import org.taumc.celeritas.impl.IoniumConfig;

// Vanilla multiplies the height of the camera with this factor and darkens the fog and the horizon while the
// result is below one, which is everywhere under y 32 in the overworld. Answering with a factor that always gives
// two keeps the colour the same at every height.
@Mixin(GameRenderer.class)
public class ConstantFogColorMixin {
    @Shadow
    private Minecraft minecraft;

    @Redirect(method = "setupFog", at = @At(value = "INVOKE", target = "Lnet/minecraft/world/dimension/Dimension;getFogSize()D"), require = 0)
    private double celeritas$constantFogColor(Dimension dimension, float tickDelta) {
        Entity camera = this.minecraft.getCamera();
        if (camera == null) {
            return dimension.getFogSize();
        }
        double y = camera.prevTickY + (camera.y - camera.prevTickY) * (double) tickDelta;
        if (y == 0.0) {
            return dimension.getFogSize();
        }
        if (!IoniumConfig.CONSTANT_SKY) {
            // The darkness starts at the bottom of the world, which a mod can have moved below y 0
            int bottom = org.taumc.celeritas.api.ExtraSections.minSection(camera.world) << 4;
            return bottom == 0 ? dimension.getFogSize() : dimension.getFogSize() * (y - bottom) / y;
        }
        return 2.0 / y;
    }
}
*///?}
