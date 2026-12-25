package org.taumc.celeritas.impl.render.particle;

//? if >=1.8 {
/*import net.minecraft.client.entity.particle.Particle;
import org.embeddedt.embeddium.impl.render.viewport.Viewport;
import org.taumc.celeritas.impl.render.terrain.CeleritasWorldRenderer;

/^*
 * Shared state of the particle speedups (switch fastParticles). Vanilla already draws each particle layer in one
 * call; what it spends its time on is the work per particle: two light lookups in the world for every particle in
 * every frame, twenty calls into the generic buffer builder for the four corners, and all of that for particles
 * behind the camera as well.
 ^/
public final class FastParticles {
    /^* Counts particle ticks. A particle only moves in its tick, so light looked up for it stays good until the next. ^/
    public static int tick;

    /^* Skipping particles outside the view can be turned off by itself with -Dionium.particleCulling=false. ^/
    public static boolean cull = !"false".equalsIgnoreCase(System.getProperty("ionium.particleCulling"));

    private static Viewport viewport;

    private FastParticles() {
    }

    /^* Picks up the view of the frame that is being drawn; it was built from the real matrices for the terrain. ^/
    public static void beginFrame() {
        CeleritasWorldRenderer renderer = CeleritasWorldRenderer.instanceNullable();
        viewport = renderer == null ? null : renderer.getFrameViewport();
    }

    public static void endFrame() {
        viewport = null;
    }

    /^* False when no part of the particle can be on screen. The box covers the way from the last tick to this one. ^/
    public static boolean isVisible(Particle particle) {
        Viewport view = viewport;
        if (view == null) {
            return true;
        }
        float radius = ((FastParticle) particle).ionium$cullRadius();
        if (radius < 0.0F) {
            return true;
        }
        double x = particle.x, y = particle.y, z = particle.z;
        double px = particle.prevX, py = particle.prevY, pz = particle.prevZ;
        return view.isBoxVisible(Math.min(x, px) - radius, Math.min(y, py) - radius, Math.min(z, pz) - radius,
                Math.max(x, px) + radius, Math.max(y, py) + radius, Math.max(z, pz) + radius);
    }
}
*///?}
