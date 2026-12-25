package org.taumc.celeritas.impl.render.entity.batch;

import org.taumc.celeritas.impl.IoniumConfig;

// -Dionium.debug.blockEntityCompare=true switches blockEntityBatching on and off every three seconds and prints what
// drawing the block entities of a frame cost on the client thread in each mode, and how many were drawn.
public final class BlockEntityDebug {
    public static final boolean ENABLED = Boolean.getBoolean("ionium.debug.blockEntityCompare");

    private static long start, phaseStart, nanos, drawn;
    private static int frames;

    private BlockEntityDebug() {
    }

    public static void begin() {
        start = System.nanoTime();
        if (phaseStart == 0L) {
            phaseStart = start;
        }
    }

    public static void end(int count) {
        long now = System.nanoTime();
        nanos += now - start;
        drawn += count;
        frames++;
        if (now - phaseStart > 3_000_000_000L) {
            System.out.println("[Ionium] block entities " + (IoniumConfig.BLOCK_ENTITY_BATCHING ? "batched" : "vanilla") + ": "
                    + nanos / 1000 / frames + " us/frame, " + drawn / frames + " drawn, " + frames + " frames");
            IoniumConfig.BLOCK_ENTITY_BATCHING = !IoniumConfig.BLOCK_ENTITY_BATCHING;
            phaseStart = now;
            nanos = drawn = 0;
            frames = 0;
        }
    }
}
