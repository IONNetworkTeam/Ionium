package org.taumc.celeritas.mixin.core;

//? if >=1.8 {
/*import com.mojang.blaze3d.platform.GLX;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import org.taumc.celeritas.impl.render.entity.batch.GlStateMirror;

/^* Remembers the lightmap coordinates of texture unit 1, which entity rendering sets once per entity. ^/
@Mixin(GLX.class)
public class GLXLightmapMixin {
    @Inject(method = "multiTexCoord2f", at = @At("HEAD"))
    private static void celeritas$trackLightmap(int texture, float s, float t, CallbackInfo ci) {
        if (texture == GLX.GL_TEXTURE1) {
            GlStateMirror.lightmapU = s;
            GlStateMirror.lightmapV = t;
        }
    }
}
*///?}
