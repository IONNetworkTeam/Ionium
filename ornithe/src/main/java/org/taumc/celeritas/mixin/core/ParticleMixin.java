package org.taumc.celeritas.mixin.core;

//? if >=1.8 {
/*import com.mojang.blaze3d.vertex.BufferBuilder;
import net.minecraft.client.entity.particle.Particle;
import net.minecraft.client.render.texture.TextureAtlasSprite;
import net.minecraft.entity.Entity;
import net.minecraft.util.math.MathHelper;
import net.minecraft.world.World;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import org.taumc.celeritas.impl.IoniumConfig;
import org.taumc.celeritas.impl.render.particle.FastParticle;
import org.taumc.celeritas.impl.render.particle.FastParticles;
import org.taumc.celeritas.impl.render.particle.ParticleQuadSink;

/^*
 * The per particle part of fastParticles: the light of a particle is looked up once per tick instead of once per
 * frame, and the quad of the plain particle is handed to the buffer in one piece.
 ^/
@Mixin(Particle.class)
public abstract class ParticleMixin extends Entity implements FastParticle {
    @Shadow
    protected int miscTexRow;
    @Shadow
    protected int miscTexColumn;
    @Shadow
    protected float scale;
    @Shadow
    protected float red;
    @Shadow
    protected float green;
    @Shadow
    protected float blue;
    @Shadow
    protected float alpha;
    @Shadow
    protected TextureAtlasSprite sprite;

    @Unique
    private int ionium$lightTick = -1;
    @Unique
    private int ionium$lightX, ionium$lightY, ionium$lightZ;
    @Unique
    private int ionium$light;
    @Unique
    private boolean ionium$added;
    // 0 not decided yet, 1 may be skipped outside the view, 2 always drawn
    @Unique
    private byte ionium$cullable;

    private ParticleMixin(World world) {
        super(world);
    }

    @Override
    public void ionium$markAdded() {
        this.ionium$added = true;
    }

    @Override
    public boolean ionium$wasAdded() {
        return this.ionium$added;
    }

    // Vanilla particles draw one quad of at most 0.1 * scale around their position; some grow the scale while they
    // draw, which the extra block allows for. A particle class of a mod may draw anything, so it is never skipped.
    @Override
    public float ionium$cullRadius() {
        if (this.ionium$cullable == 0) {
            this.ionium$cullable = (byte) (this.getClass().getName().startsWith("net.minecraft.") ? 1 : 2);
        }
        return this.ionium$cullable == 1 ? 0.2F * this.scale + 1.0F : -1.0F;
    }

    // The vanilla lookup of the entity class reads sky and block light from the world for the block the particle is
    // in. Subclasses that change the result (flames, lava, portals) call this through super and still get to.
    @Override
    public int getLightLevel(float tickDelta) {
        if (!IoniumConfig.FAST_PARTICLES) {
            return super.getLightLevel(tickDelta);
        }
        int x = MathHelper.floor(this.x);
        int y = MathHelper.floor(this.y + this.getEyeHeight());
        int z = MathHelper.floor(this.z);
        if (this.ionium$lightTick != FastParticles.tick || x != this.ionium$lightX || y != this.ionium$lightY || z != this.ionium$lightZ) {
            this.ionium$light = super.getLightLevel(tickDelta);
            this.ionium$lightTick = FastParticles.tick;
            this.ionium$lightX = x;
            this.ionium$lightY = y;
            this.ionium$lightZ = z;
        }
        return this.ionium$light;
    }

    // Same arithmetic as the vanilla method, in the same order, so the vertices come out bit for bit the same.
    @Inject(method = "render", at = @At("HEAD"), cancellable = true)
    private void ionium$renderQuad(BufferBuilder bufferBuilder, Entity camera, float tickDelta, float dx, float dy, float dz,
                                   float forwards, float sideways, CallbackInfo ci) {
        if (!IoniumConfig.FAST_PARTICLES) {
            return;
        }
        float u0 = this.miscTexRow / 16.0F;
        float u1 = u0 + 0.0624375F;
        float v0 = this.miscTexColumn / 16.0F;
        float v1 = v0 + 0.0624375F;
        float size = 0.1F * this.scale;
        if (this.sprite != null) {
            u0 = this.sprite.getUMin();
            u1 = this.sprite.getUMax();
            v0 = this.sprite.getVMin();
            v1 = this.sprite.getVMax();
        }
        float x = (float) (this.prevX + (this.x - this.prevX) * tickDelta - Particle.currentX);
        float y = (float) (this.prevY + (this.y - this.prevY) * tickDelta - Particle.currentY);
        float z = (float) (this.prevZ + (this.z - this.prevZ) * tickDelta - Particle.currentZ);
        int light = this.getLightLevel(tickDelta);
        int abgr = ((int) (this.alpha * 255.0F) & 255) << 24 | ((int) (this.blue * 255.0F) & 255) << 16
                | ((int) (this.green * 255.0F) & 255) << 8 | ((int) (this.red * 255.0F) & 255);
        if (((ParticleQuadSink) bufferBuilder).ionium$particleQuad(
                x - dx * size - forwards * size, y - dy * size, z - dz * size - sideways * size,
                x - dx * size + forwards * size, y + dy * size, z - dz * size + sideways * size,
                x + dx * size + forwards * size, y + dy * size, z + dz * size + sideways * size,
                x + dx * size - forwards * size, y - dy * size, z + dz * size - sideways * size,
                u0, u1, v0, v1, abgr, (light >> 16 & 65535) << 16 | light & 65535)) {
            ci.cancel();
        }
    }
}
*///?}
