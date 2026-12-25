package org.taumc.celeritas.mixin.core;

//? if >=1.8 {
/*import net.minecraft.client.render.model.ModelPart;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import org.taumc.celeritas.impl.render.entity.batch.EntityModelBatcher;

/^* Records entity model parts into {@link EntityModelBatcher} instead of calling their display lists. ^/
@Mixin(ModelPart.class)
public class ModelPartBatchMixin implements EntityModelBatcher.MeshHolder {
    @org.spongepowered.asm.mixin.Unique
    private Object celeritas$mesh;

    @Override
    public Object celeritas$getMesh() {
        return this.celeritas$mesh;
    }

    @Override
    public void celeritas$setMesh(Object mesh) {
        this.celeritas$mesh = mesh;
    }

    @Inject(method = "compile", at = @At("HEAD"))
    private void celeritas$beginCompile(float scale, CallbackInfo ci) {
        EntityModelBatcher.beginCompile();
    }

    @Inject(method = "compile", at = @At("RETURN"))
    private void celeritas$endCompile(float scale, CallbackInfo ci) {
        EntityModelBatcher.endCompile();
    }

    @Inject(method = "render", at = @At("HEAD"), cancellable = true)
    private void celeritas$record(float scale, CallbackInfo ci) {
        if (EntityModelBatcher.record((ModelPart) (Object) this, scale)) {
            ci.cancel();
        }
    }
}
*///?}
