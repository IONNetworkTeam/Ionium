package org.taumc.celeritas.mixin.core;

//? if >=1.8 {
/*import net.minecraft.client.render.world.WorldRenderer;
import net.minecraft.client.world.ClientWorld;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Redirect;
import org.taumc.celeritas.impl.IoniumConfig;

// Below sea level 1.8 paints the lower half of the sky black, and above it a dark plane follows the player at the
// height of the horizon. On maps that float in the void this makes the sky change with every block of height. With
// the horizon moved out of reach neither is drawn and the sky looks the same everywhere.
@Mixin(WorldRenderer.class)
public class ConstantSkyMixin {
    @Redirect(method = "renderSky", at = @At(value = "INVOKE", target = "Lnet/minecraft/client/world/ClientWorld;getHorizonHeight()D"), require = 0)
    private double celeritas$constantHorizon(ClientWorld world) {
        return IoniumConfig.CONSTANT_SKY ? -1.0E6 : world.getHorizonHeight();
    }
}
*///?}
