package org.taumc.celeritas.mixin.core;

//? if >=1.8 {
/*import net.minecraft.client.render.texture.TextureAtlasSprite;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;
import org.taumc.celeritas.impl.render.texture.AnimatedSprites;

/^*
 * Remembers whether a sprite was asked for since the last tick. Reading its texture coordinates counts: that is what
 * particles, the fire on entities and screen overlays do every frame they draw it.
 ^/
@Mixin(TextureAtlasSprite.class)
public class TextureAtlasSpriteAnimationMixin implements AnimatedSprites.Sprite {
    // starts true so that a sprite shows its first frames before anything has had a chance to ask for it
    @Unique
    private boolean celeritas$active = true;

    @Override
    public void celeritas$markActive() {
        this.celeritas$active = true;
    }

    @Override
    public boolean celeritas$consumeActive() {
        boolean active = this.celeritas$active;
        this.celeritas$active = false;
        return active;
    }

    @Inject(method = { "getUMin", "getU" }, at = @At("HEAD"))
    private void celeritas$markActiveOnRead(CallbackInfoReturnable<Float> cir) {
        this.celeritas$active = true;
    }
}
*///?}
