package org.taumc.celeritas.mixin.core;

//? if >=1.8 {
/*import com.mojang.blaze3d.vertex.Tessellator;
import net.minecraft.client.render.GameRenderer;
import net.minecraft.client.render.item.ItemRenderer;
import net.minecraft.client.resource.model.BakedModel;
import net.minecraft.item.Item;
import net.minecraft.item.ItemStack;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.Redirect;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import org.taumc.celeritas.impl.render.item.ModelVboCache;

/^*
 * Draws item models from {@link ModelVboCache#ITEMS}. The method is the one every item model draw goes through: held
 * items, armor stands, item frames, dropped items, GUI slots and the two enchantment glint passes.
 *
 * The vertices depend on the colour argument and, when it is -1 and there is a stack, on the tint colours the item
 * reports for the tinted quads (leather armor, potions, spawn eggs), exactly as in the vanilla quad loop.
 ^/
@Mixin(ItemRenderer.class)
public class ItemModelVboMixin {
    @Inject(method = "render(Lnet/minecraft/client/resource/model/BakedModel;ILnet/minecraft/item/ItemStack;)V", at = @At("HEAD"), cancellable = true)
    private void celeritas$drawCachedModel(BakedModel model, int color, ItemStack stack, CallbackInfo ci) {
        ModelVboCache.Entry entry = ModelVboCache.ITEMS.entry(model);
        if (entry == null || GameRenderer.anaglyphEnabled) {
            return;
        }
        long key;
        if (color == -1 && stack != null && entry.tintIndices.length > 0) {
            Item item = stack.getItem();
            long first = (item.getDisplayColor(stack, entry.tintIndices[0]) | 0xFF000000) & 0xFFFFFFFFL;
            long second = entry.tintIndices.length > 1 ? (item.getDisplayColor(stack, entry.tintIndices[1]) | 0xFF000000) & 0xFFFFFFFFL : 0L;
            // The high half always has its alpha bits set, so these keys never equal a plain colour key.
            key = (first << 32) | second;
        } else {
            key = color & 0xFFFFFFFFL;
        }
        if (ModelVboCache.ITEMS.begin(entry, key)) {
            ci.cancel();
        }
    }

    @Redirect(method = "render(Lnet/minecraft/client/resource/model/BakedModel;ILnet/minecraft/item/ItemStack;)V", at = @At(value = "INVOKE", target = "Lcom/mojang/blaze3d/vertex/Tessellator;end()V"))
    private void celeritas$collectModel(Tessellator tessellator) {
        ModelVboCache.ITEMS.end(tessellator);
    }

    @Inject(method = "render(Lnet/minecraft/client/resource/model/BakedModel;ILnet/minecraft/item/ItemStack;)V", at = @At("RETURN"))
    private void celeritas$uploadModel(BakedModel model, int color, ItemStack stack, CallbackInfo ci) {
        ModelVboCache.ITEMS.finish();
    }
}
*///?}
