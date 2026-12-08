package org.taumc.celeritas.mixin.core;

//? if >=1.8 {
/*import com.mojang.blaze3d.vertex.Tessellator;
import net.minecraft.client.render.block.BlockModelRenderer;
import net.minecraft.client.resource.model.BakedModel;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.Redirect;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import org.taumc.celeritas.impl.render.item.ModelVboCache;

/^*
 * Draws the block models entities carry from {@link ModelVboCache#BLOCKS}: the frame of an item frame, the block in a
 * minecart, primed TNT, the block an enderman holds. Vanilla starts and draws the tessellator once per quad here.
 *
 * The vertex colours depend on the brightness and, for tinted quads, on the colour, which every vanilla caller passes
 * as a byte per channel divided by 255. Other colours are drawn the vanilla way.
 ^/
@Mixin(BlockModelRenderer.class)
public class BlockModelVboMixin {
    @Inject(method = "render(Lnet/minecraft/client/resource/model/BakedModel;FFFF)V", at = @At("HEAD"), cancellable = true)
    private void celeritas$drawCachedModel(BakedModel model, float brightness, float r, float g, float b, CallbackInfo ci) {
        int red = Math.round(r * 255.0F), green = Math.round(g * 255.0F), blue = Math.round(b * 255.0F);
        if (red / 255.0F != r || green / 255.0F != g || blue / 255.0F != b) {
            ModelVboCache.BLOCKS.entry(null);
            return;
        }
        ModelVboCache.Entry entry = ModelVboCache.BLOCKS.entry(model);
        if (entry == null) {
            return;
        }
        long key = ((long) Float.floatToIntBits(brightness) << 32) | ((long) red << 16) | ((long) green << 8) | blue;
        if (ModelVboCache.BLOCKS.begin(entry, key)) {
            ci.cancel();
        }
    }

    @Redirect(method = "renderQuads(FFFFLjava/util/List;)V", at = @At(value = "INVOKE", target = "Lcom/mojang/blaze3d/vertex/Tessellator;end()V"))
    private void celeritas$collectQuad(Tessellator tessellator) {
        ModelVboCache.BLOCKS.end(tessellator);
    }

    @Inject(method = "render(Lnet/minecraft/client/resource/model/BakedModel;FFFF)V", at = @At("RETURN"))
    private void celeritas$uploadModel(BakedModel model, float brightness, float r, float g, float b, CallbackInfo ci) {
        ModelVboCache.BLOCKS.finish();
    }
}
*///?}
