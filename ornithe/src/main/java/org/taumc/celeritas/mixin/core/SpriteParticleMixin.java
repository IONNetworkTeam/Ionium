package org.taumc.celeritas.mixin.core;

//? if >=1.8 {
/*import com.mojang.blaze3d.vertex.BufferBuilder;
import net.minecraft.client.entity.particle.BlockBreakingParticle;
import net.minecraft.client.entity.particle.ItemParticle;
import net.minecraft.client.entity.particle.Particle;
import net.minecraft.entity.Entity;
import net.minecraft.world.World;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import org.taumc.celeritas.impl.IoniumConfig;
import org.taumc.celeritas.impl.render.particle.ParticleQuadSink;

/^*
 * Block break and item crack particles show a random quarter of a block or item texture and have their own copy of
 * the draw method for it. This is the same shortcut as in ParticleMixin for that copy; the two vanilla copies are
 * identical. Same arithmetic in the same order as vanilla.
 ^/
@Mixin({BlockBreakingParticle.class, ItemParticle.class})
public abstract class SpriteParticleMixin extends Particle {
    private SpriteParticleMixin(World world, double x, double y, double z) {
        super(world, x, y, z);
    }

    @Inject(method = "render", at = @At("HEAD"), cancellable = true)
    private void ionium$renderQuad(BufferBuilder bufferBuilder, Entity camera, float tickDelta, float dx, float dy, float dz,
                                   float forwards, float sideways, CallbackInfo ci) {
        if (!IoniumConfig.FAST_PARTICLES) {
            return;
        }
        float u0 = (this.miscTexRow + this.randomUOffset / 4.0F) / 16.0F;
        float u1 = u0 + 0.015609375F;
        float v0 = (this.miscTexColumn + this.randomVOffset / 4.0F) / 16.0F;
        float v1 = v0 + 0.015609375F;
        float size = 0.1F * this.scale;
        if (this.sprite != null) {
            u0 = this.sprite.getU(this.randomUOffset / 4.0F * 16.0F);
            u1 = this.sprite.getU((this.randomUOffset + 1.0F) / 4.0F * 16.0F);
            v0 = this.sprite.getV(this.randomVOffset / 4.0F * 16.0F);
            v1 = this.sprite.getV((this.randomVOffset + 1.0F) / 4.0F * 16.0F);
        }
        float x = (float) (this.prevX + (this.x - this.prevX) * tickDelta - Particle.currentX);
        float y = (float) (this.prevY + (this.y - this.prevY) * tickDelta - Particle.currentY);
        float z = (float) (this.prevZ + (this.z - this.prevZ) * tickDelta - Particle.currentZ);
        int light = this.getLightLevel(tickDelta);
        int abgr = 255 << 24 | ((int) (this.blue * 255.0F) & 255) << 16 | ((int) (this.green * 255.0F) & 255) << 8
                | ((int) (this.red * 255.0F) & 255);
        // These two start with the low texture edge where the plain particle starts with the high one
        if (((ParticleQuadSink) bufferBuilder).ionium$particleQuad(
                x - dx * size - forwards * size, y - dy * size, z - dz * size - sideways * size,
                x - dx * size + forwards * size, y + dy * size, z - dz * size + sideways * size,
                x + dx * size + forwards * size, y + dy * size, z + dz * size + sideways * size,
                x + dx * size - forwards * size, y - dy * size, z + dz * size - sideways * size,
                u1, u0, v0, v1, abgr, (light >> 16 & 65535) << 16 | light & 65535)) {
            ci.cancel();
        }
    }
}
*///?}
