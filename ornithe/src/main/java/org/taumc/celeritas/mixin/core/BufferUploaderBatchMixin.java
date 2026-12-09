package org.taumc.celeritas.mixin.core;

//? if >=1.8 {
/*import com.mojang.blaze3d.vertex.BufferBuilder;
import com.mojang.blaze3d.vertex.BufferUploader;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import org.taumc.celeritas.impl.render.entity.batch.EntityModelBatcher;

/^* Every vanilla tessellator draw: blended or depth-dependent ones must come after the batched entity models. ^/
@Mixin(BufferUploader.class)
public class BufferUploaderBatchMixin {
    @Inject(method = "end", at = @At("HEAD"))
    private void celeritas$beforeDraw(BufferBuilder builder, CallbackInfo ci) {
        EntityModelBatcher.beforeImmediateDraw();
    }
}
*///?}
