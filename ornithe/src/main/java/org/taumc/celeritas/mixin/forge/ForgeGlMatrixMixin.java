package org.taumc.celeritas.mixin.forge;

//? if >=1.8 {
/*import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import org.taumc.celeritas.impl.render.entity.batch.GlStateMirror;

/^*
 * Forge multiplies the camera transform of item models into the modelview with GL11 directly, which the modelview
 * copy of the entity model batcher cannot see; mark that level unknown. Only applied on Forge.
 ^/
@Mixin(targets = "net.minecraftforge.client.ForgeHooksClient", remap = false)
public class ForgeGlMatrixMixin {
    @Inject(method = "multiplyCurrentGlMatrix", at = @At("RETURN"))
    private static void celeritas$forgetModelview(CallbackInfo ci) {
        GlStateMirror.MatrixStack stack = GlStateMirror.current();
        if (stack != null) stack.forget();
    }
}
*///?}
