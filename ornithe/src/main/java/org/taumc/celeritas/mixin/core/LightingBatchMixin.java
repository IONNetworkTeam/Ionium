package org.taumc.celeritas.mixin.core;

//? if >=1.8 {
/*import com.mojang.blaze3d.platform.Lighting;
import net.minecraft.util.math.Vec3d;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import org.taumc.celeritas.impl.render.entity.batch.EntityModelBatcher;

/^*
 * The light directions are set in eye space with the modelview current at the call, and item frames call this inside
 * their own transform. Entity models batched as vertices have to be drawn under the lights they were recorded with,
 * and boxes batched as instances need to know the directions to work out their lighting.
 ^/
@Mixin(Lighting.class)
public class LightingBatchMixin {
    @Shadow
    @Final
    private static Vec3d LIGHT_0;

    @Shadow
    @Final
    private static Vec3d LIGHT_1;

    @Inject(method = "turnOn", at = @At("HEAD"))
    private static void celeritas$lightsOn(CallbackInfo ci) {
        EntityModelBatcher.onLightsOn(LIGHT_0, LIGHT_1);
    }

    @Inject(method = { "turnOff", "turnOnGui" }, at = @At("HEAD"))
    private static void celeritas$flushBeforeLightChange(CallbackInfo ci) {
        EntityModelBatcher.flushVertices();
    }
}
*///?}
