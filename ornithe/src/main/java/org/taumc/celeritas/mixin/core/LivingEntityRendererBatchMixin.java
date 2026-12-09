package org.taumc.celeritas.mixin.core;

//? if >=1.8 {
/*import net.minecraft.client.render.entity.LivingEntityRenderer;
import net.minecraft.client.render.entity.layer.EntityRenderLayer;
import net.minecraft.entity.living.LivingEntity;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.Redirect;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;
import org.taumc.celeritas.impl.render.entity.batch.EntityModelBatcher;

/^*
 * Tells {@link EntityModelBatcher} which parts of a living entity draw can be batched: layers only when they are
 * vanilla classes (mod layers may move the matrix behind GlStateManager), and nothing while the hurt or overlay
 * colour is set up, which works through texture combiner state a batch does not carry.
 ^/
@Mixin(LivingEntityRenderer.class)
public class LivingEntityRendererBatchMixin {
    @Redirect(method = "renderLayers", at = @At(value = "INVOKE", target = "Lnet/minecraft/client/render/entity/layer/EntityRenderLayer;render(Lnet/minecraft/entity/living/LivingEntity;FFFFFFF)V"))
    private void celeritas$renderLayer(EntityRenderLayer<LivingEntity> layer, LivingEntity entity, float handSwingAmount, float handSwing, float tickDelta, float age, float headYaw, float headPitch, float scale) {
        boolean previous = EntityModelBatcher.enterLayer(layer);
        try {
            layer.render(entity, handSwingAmount, handSwing, tickDelta, age, headYaw, headPitch, scale);
        } finally {
            EntityModelBatcher.exitLayer(previous);
        }
    }

    /^*
     * A sneaking entity has its name drawn right here, blended, which would draw the batches once per sneaking
     * entity. The whole name tag is put off to the end of the entity pass instead.
     ^/
    @Inject(method = "renderNameTag(Lnet/minecraft/entity/living/LivingEntity;DDD)V", at = @At("HEAD"), cancellable = true)
    private void celeritas$deferNameTag(LivingEntity entity, double dx, double dy, double dz, CallbackInfo ci) {
        if (EntityModelBatcher.deferLivingNameTag((LivingEntityRenderer<?>) (Object) this, entity, dx, dy, dz)) {
            ci.cancel();
        }
    }

    @Inject(method = "setupOverlayColor(Lnet/minecraft/entity/living/LivingEntity;FZ)Z", at = @At("RETURN"))
    private void celeritas$overlayOn(LivingEntity entity, float tickDelta, boolean bl, CallbackInfoReturnable<Boolean> cir) {
        if (cir.getReturnValueZ()) {
            EntityModelBatcher.setOverlayActive(true);
        }
    }

    @Inject(method = "tearDownOverlayColor", at = @At("HEAD"))
    private void celeritas$overlayOff(CallbackInfo ci) {
        EntityModelBatcher.setOverlayActive(false);
    }
}
*///?}
