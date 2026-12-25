package org.taumc.celeritas.mixin.core;

//? if >=1.8 {
/*import net.minecraft.client.render.texture.TextureManager;
import net.minecraft.client.resource.manager.ResourceManager;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import org.taumc.celeritas.impl.render.texture.BannerLayers;

/^* A resource reload loads every texture again; the banner layer images kept from the old resources go first. ^/
@Mixin(TextureManager.class)
public class TextureManagerReloadMixin {
    @Inject(method = "reload", at = @At("HEAD"))
    private void celeritas$dropBannerLayers(ResourceManager resourceManager, CallbackInfo ci) {
        BannerLayers.clear();
    }
}
*///?}
