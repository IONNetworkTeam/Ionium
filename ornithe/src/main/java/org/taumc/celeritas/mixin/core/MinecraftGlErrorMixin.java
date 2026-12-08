package org.taumc.celeritas.mixin.core;

//? if >=1.8 {
/*import net.minecraft.client.Minecraft;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/^*
 * Vanilla reads glGetError twice every frame (Pre render and Post render). Some drivers synchronise on it, and it
 * showed up as a few percent of the frame on NVIDIA. GL errors stay set until they are read, so checking at most once
 * a second still logs every error, only with a less exact label of where it happened.
 ^/
@Mixin(Minecraft.class)
public class MinecraftGlErrorMixin {
    @Unique
    private static final long CHECK_INTERVAL_NANOS = 1_000_000_000L;

    @Unique
    private long celeritas$lastGlErrorCheck;

    @Inject(method = "logGlError", at = @At("HEAD"), cancellable = true)
    private void celeritas$throttleGlErrorCheck(String message, CallbackInfo ci) {
        long now = System.nanoTime();
        if (now - this.celeritas$lastGlErrorCheck < CHECK_INTERVAL_NANOS) {
            ci.cancel();
            return;
        }
        this.celeritas$lastGlErrorCheck = now;
    }
}
*///?}
