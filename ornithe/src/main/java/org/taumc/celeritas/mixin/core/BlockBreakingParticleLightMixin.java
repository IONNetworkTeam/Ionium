package org.taumc.celeritas.mixin.core;

//? if >=1.8 {
/*import net.minecraft.client.entity.particle.BlockBreakingParticle;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;
import org.taumc.celeritas.impl.IoniumConfig;
import org.taumc.celeritas.impl.render.particle.FastParticles;

/^*
 * A block break particle also reads the light of the block it came from, in every frame, in case there is none
 * where it is now. Neither place changes between two ticks, so the answer is kept until the next tick.
 ^/
@Mixin(BlockBreakingParticle.class)
public abstract class BlockBreakingParticleLightMixin {
    @Unique
    private int ionium$blockLightTick = -1;
    @Unique
    private int ionium$blockLight;

    @Inject(method = "getLightLevel", at = @At("HEAD"), cancellable = true)
    private void ionium$cachedLight(float tickDelta, CallbackInfoReturnable<Integer> cir) {
        if (IoniumConfig.FAST_PARTICLES && this.ionium$blockLightTick == FastParticles.tick) {
            cir.setReturnValue(this.ionium$blockLight);
        }
    }

    @Inject(method = "getLightLevel", at = @At("RETURN"))
    private void ionium$rememberLight(float tickDelta, CallbackInfoReturnable<Integer> cir) {
        this.ionium$blockLight = cir.getReturnValueI();
        this.ionium$blockLightTick = FastParticles.tick;
    }
}
*///?}
