package org.taumc.celeritas.mixin.core;

//? if >=1.8 {
/*import com.mojang.blaze3d.vertex.BufferBuilder;
import com.mojang.blaze3d.vertex.Tessellator;
import net.minecraft.client.entity.particle.Particle;
import net.minecraft.client.entity.particle.ParticleManager;
import net.minecraft.entity.Entity;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.Redirect;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import org.taumc.celeritas.impl.IoniumConfig;
import org.taumc.celeritas.impl.render.FrameStats;
import org.taumc.celeritas.impl.render.particle.FastParticle;
import org.taumc.celeritas.impl.render.particle.FastParticles;
import org.taumc.celeritas.impl.render.particle.ParticleDebug;

import java.util.Collection;
import java.util.List;

/^*
 * The particle manager part of fastParticles: particles outside the view are not drawn, and two list scans that
 * grow with the square of the particle count are replaced.
 ^/
@Mixin(ParticleManager.class)
public abstract class ParticleManagerMixin {
    @Inject(method = "renderParticles", at = @At("HEAD"))
    private void ionium$beginParticles(Entity camera, float tickDelta, CallbackInfo ci) {
        FastParticles.beginFrame();
        if (ParticleDebug.ENABLED) {
            ParticleDebug.renderStart();
        }
    }

    @Inject(method = "renderParticles", at = @At("RETURN"))
    private void ionium$endParticles(Entity camera, float tickDelta, CallbackInfo ci) {
        FastParticles.endFrame();
        FrameStats.endFrame();
        if (ParticleDebug.ENABLED) {
            ParticleDebug.renderEnd();
        }
    }

    @Redirect(method = "renderParticles", at = @At(value = "INVOKE",
            target = "Lnet/minecraft/client/entity/particle/Particle;render(Lcom/mojang/blaze3d/vertex/BufferBuilder;Lnet/minecraft/entity/Entity;FFFFFF)V"))
    private void ionium$renderVisible(Particle particle, BufferBuilder bufferBuilder, Entity camera, float tickDelta, float dx, float dy,
                                      float dz, float forwards, float sideways) {
        if (ParticleDebug.VERIFY) {
            ParticleDebug.renderBothWays(particle, bufferBuilder, camera, tickDelta, dx, dy, dz, forwards, sideways);
            return;
        }
        if (IoniumConfig.FAST_PARTICLES && FastParticles.cull && !FastParticles.isVisible(particle)) {
            FrameStats.particleSkipped();
            return;
        }
        FrameStats.particleDrawn();
        particle.render(bufferBuilder, camera, tickDelta, dx, dy, dz, forwards, sideways);
    }

    @Redirect(method = "renderParticles", at = @At(value = "INVOKE", target = "Lcom/mojang/blaze3d/vertex/Tessellator;end()V"))
    private void ionium$drawLayer(Tessellator tessellator) {
        if (!ParticleDebug.ENABLED) {
            tessellator.end();
            return;
        }
        ParticleDebug.drawStart();
        tessellator.end();
        ParticleDebug.drawEnd();
    }

    @Inject(method = "tick", at = @At("HEAD"))
    private void ionium$beginTick(CallbackInfo ci) {
        FastParticles.tick++;
        if (ParticleDebug.ENABLED) {
            ParticleDebug.tick();
            ParticleDebug.tickStart();
        }
    }

    @Inject(method = "tick", at = @At("RETURN"))
    private void ionium$endTick(CallbackInfo ci) {
        if (ParticleDebug.ENABLED) {
            ParticleDebug.tickEnd();
        }
    }

    // Vanilla collects the particles that ended in a second list and calls removeAll with it, which searches that
    // list once for every particle that is left. Removing by the flag the list was built from gives the same result.
    @Redirect(method = "tickParticles(Ljava/util/List;)V", at = @At(value = "INVOKE", target = "Ljava/util/List;removeAll(Ljava/util/Collection;)Z"))
    private boolean ionium$removeEnded(List<Particle> particles, Collection<Particle> ended) {
        if (!IoniumConfig.FAST_PARTICLES) {
            return particles.removeAll(ended);
        }
        return !ended.isEmpty() && particles.removeIf(particle -> particle.removed);
    }

    @Inject(method = "addParticle(Lnet/minecraft/client/entity/particle/Particle;)V", at = @At("HEAD"))
    private void ionium$markAdded(Particle particle, CallbackInfo ci) {
        if (particle != null) {
            ((FastParticle) particle).ionium$markAdded();
        }
    }

    // A particle that sets its alpha asks to be moved between the opaque and the translucent list, for which vanilla
    // searches all eight lists. Most do this in their constructor, before they are in any list.
    @Inject(method = "moveParticle", at = @At("HEAD"), cancellable = true)
    private void ionium$skipMoveOfNewParticle(Particle particle, int from, int to, CallbackInfo ci) {
        if (IoniumConfig.FAST_PARTICLES && !((FastParticle) particle).ionium$wasAdded()) {
            ci.cancel();
        }
    }
}
*///?}
