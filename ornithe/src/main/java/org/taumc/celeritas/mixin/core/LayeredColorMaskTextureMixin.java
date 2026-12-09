package org.taumc.celeritas.mixin.core;

//? if >=1.8 {
/*import net.minecraft.client.render.texture.AbstractTexture;
import net.minecraft.client.render.texture.LayeredColorMaskTexture;
import net.minecraft.client.resource.manager.ResourceManager;
import net.minecraft.item.DyeColor;
import net.minecraft.resource.Identifier;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import org.taumc.celeritas.impl.render.texture.BannerLayers;

import java.util.List;

/^* Builds banner textures from images that are decoded once (see {@link BannerLayers}). ^/
@Mixin(LayeredColorMaskTexture.class)
public class LayeredColorMaskTextureMixin {
    @Shadow
    @Final
    private Identifier baseLayerLocation;

    @Shadow
    @Final
    private List<String> layerMaskPaths;

    @Shadow
    @Final
    private List<DyeColor> layerColors;

    // Right after vanilla has dropped the old texture id; optional, vanilla does the same work without it.
    @Inject(method = "load", at = @At(value = "INVOKE", target = "Lnet/minecraft/client/render/texture/LayeredColorMaskTexture;clearGlId()V", shift = At.Shift.AFTER), cancellable = true, require = 0)
    private void celeritas$loadFromCachedLayers(ResourceManager resources, CallbackInfo ci) {
        if (BannerLayers.load((AbstractTexture) (Object) this, resources, this.baseLayerLocation, this.layerMaskPaths, this.layerColors)) {
            ci.cancel();
        }
    }
}
*///?}
