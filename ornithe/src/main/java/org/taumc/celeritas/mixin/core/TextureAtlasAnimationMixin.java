package org.taumc.celeritas.mixin.core;

//? if >=1.8 {
/*import net.minecraft.client.render.texture.TextureAtlas;
import net.minecraft.client.render.texture.TextureAtlasSprite;
import net.minecraft.client.resource.manager.ResourceManager;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.Redirect;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import org.taumc.celeritas.impl.render.texture.AnimatedSprites;

import java.util.List;

/^* Ticks only the animated sprites that were asked for since the last tick (see {@link AnimatedSprites}). ^/
@Mixin(TextureAtlas.class)
public class TextureAtlasAnimationMixin implements AnimatedSprites.Atlas {
    @Shadow
    @Final
    private List<TextureAtlasSprite> animatedSprites;

    @Unique
    private volatile AnimatedSprites celeritas$animated = AnimatedSprites.empty();

    @Override
    public AnimatedSprites celeritas$getAnimatedSprites() {
        return this.celeritas$animated;
    }

    @Inject(method = "loadAndStitch", at = @At("RETURN"))
    private void celeritas$indexAnimatedSprites(ResourceManager resourceManager, CallbackInfo ci) {
        this.celeritas$animated = new AnimatedSprites(this.animatedSprites);
    }

    @Redirect(method = "bindAndTick", at = @At(value = "INVOKE", target = "Lnet/minecraft/client/render/texture/TextureAtlasSprite;tick()V"))
    private void celeritas$tickIfVisible(TextureAtlasSprite sprite) {
        // Sprites of other classes (clock, compass, sprites of mods) do more than play frames; always tick those.
        if (!org.taumc.celeritas.impl.IoniumConfig.ANIMATE_VISIBLE_ONLY || sprite.getClass() != TextureAtlasSprite.class
                || ((AnimatedSprites.Sprite) sprite).celeritas$consumeActive()) {
            sprite.tick();
            AnimatedSprites.countTick(sprite, true);
        } else {
            AnimatedSprites.countTick(sprite, false);
        }
    }
}
*///?}
