package org.taumc.celeritas.impl.render;

/**
 * A few counts of what was drawn in the last frame, for the F3 screen and for bug reports. Counted on the client
 * thread only, so plain ints do. A frame ends when its particles are drawn, which is after the block entities.
 */
public final class FrameStats {
    private static int blockEntities, particlesDrawn, particlesSkipped;
    private static int lastBlockEntities, lastParticlesDrawn, lastParticlesSkipped;

    private FrameStats() {
    }

    public static void blockEntitiesDrawn(int count) {
        blockEntities += count;
    }

    public static void particleDrawn() {
        particlesDrawn++;
    }

    public static void particleSkipped() {
        particlesSkipped++;
    }

    public static void endFrame() {
        lastBlockEntities = blockEntities;
        lastParticlesDrawn = particlesDrawn;
        lastParticlesSkipped = particlesSkipped;
        blockEntities = particlesDrawn = particlesSkipped = 0;
    }

    public static String describeBlockEntities() {
        return lastBlockEntities + " drawn";
    }

    public static String describeParticles() {
        return lastParticlesDrawn + " drawn, " + lastParticlesSkipped + " outside the view";
    }
}
