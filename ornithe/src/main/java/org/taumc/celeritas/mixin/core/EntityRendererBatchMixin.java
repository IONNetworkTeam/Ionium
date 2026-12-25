package org.taumc.celeritas.mixin.core;

//? if >=1.8 {
/*import net.minecraft.client.render.entity.EntityRenderer;
import net.minecraft.entity.Entity;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import org.taumc.celeritas.impl.render.entity.batch.EntityModelBatcher;

/^*
 * Name tags are drawn blended and partly without depth test, so drawing them in place would flush the entity model
 * batches once per entity. They are drawn after the batches instead, at the end of the entity pass. Shadows lie on
 * the blocks under an entity and cannot cover a model, so they may be drawn before the batches.
 ^/
@Mixin(EntityRenderer.class)
public abstract class EntityRendererBatchMixin<T extends Entity> {
    @Inject(method = "renderNameTag(Lnet/minecraft/entity/Entity;Ljava/lang/String;DDDI)V", at = @At("HEAD"), cancellable = true)
    private void celeritas$deferNameTag(T entity, String name, double dx, double dy, double dz, int distance, CallbackInfo ci) {
        if (EntityModelBatcher.deferNameTag((EntityRenderer<?>) (Object) this, entity, name, dx, dy, dz, distance)) {
            ci.cancel();
        }
    }

    @Inject(method = "renderShadow", at = @At("HEAD"), cancellable = true)
    private void celeritas$shadowStart(CallbackInfo ci) {
        if (EntityModelBatcher.SKIP_SHADOWS) {
            ci.cancel();
            return;
        }
        EntityModelBatcher.setInShadow(true);
    }

    @Inject(method = "renderShadow", at = @At("RETURN"))
    private void celeritas$shadowEnd(CallbackInfo ci) {
        EntityModelBatcher.setInShadow(false);
    }
}
*///?}
