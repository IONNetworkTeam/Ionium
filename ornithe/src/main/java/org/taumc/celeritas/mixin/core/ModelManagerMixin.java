package org.taumc.celeritas.mixin.core;

//? if >=1.8 {
/*import net.minecraft.client.resource.model.ModelManager;
import net.minecraft.client.resource.manager.ResourceManager;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import org.taumc.celeritas.impl.render.item.ModelVboCache;

/^* A resource reload bakes every model again; free the vertex buffers of the old ones right away. ^/
@Mixin(ModelManager.class)
public class ModelManagerMixin {
    @Inject(method = "reload", at = @At("RETURN"))
    private void celeritas$dropModelBuffers(ResourceManager resourceManager, CallbackInfo ci) {
        ModelVboCache.ITEMS.clear();
        ModelVboCache.BLOCKS.clear();
    }
}
*///?}
