package org.taumc.celeritas.impl.render.terrain.compile.pipeline;

import org.embeddedt.embeddium.impl.render.chunk.RenderSection;
import org.taumc.celeritas.impl.IoniumConfig;

import java.util.concurrent.atomic.AtomicLong;

// -Dionium.debug.meshCompare=true builds every other section, in a checkerboard, with the vanilla block renderer and
// prints what a section costs each way, so the two can be compared in one run on the same world. Only sections that
// are not empty are counted.
public final class MeshDebug {
    public static final boolean ENABLED = Boolean.getBoolean("ionium.debug.meshCompare");

    private static final AtomicLong FAST_NANOS = new AtomicLong(), FAST_COUNT = new AtomicLong();
    private static final AtomicLong VANILLA_NANOS = new AtomicLong(), VANILLA_COUNT = new AtomicLong();
    private static final AtomicLong NEXT_REPORT = new AtomicLong(500);

    // -Dionium.debug.fluidVerify=true draws every water and lava block with the vanilla liquid renderer and compares
    // the vertices of the fluid renderer of Ionium with it, bit for bit, and prints the count now and then.
    public static final boolean FLUID_VERIFY = Boolean.getBoolean("ionium.debug.fluidVerify");

    private static final ThreadLocal<int[]> FLUID_SCRATCH = ThreadLocal.withInitial(() -> new int[7 * 4 * 16]);
    private static final AtomicLong FLUID_BLOCKS = new AtomicLong(), FLUID_DIFFERENT = new AtomicLong();

    public static int[] fluidScratch() {
        return FLUID_SCRATCH.get();
    }

    public static void compareFluid(int[] ours, int ourInts, java.nio.IntBuffer vanilla, int vanillaVertices, int x, int y, int z) {
        boolean same = ourInts == vanillaVertices * 7;
        int firstDifference = -1;
        for (int i = 0; same && i < ourInts; i++) {
            if (ours[i] != vanilla.get(i)) {
                same = false;
                firstDifference = i;
            }
        }
        long blocks = FLUID_BLOCKS.incrementAndGet();
        if (!same && FLUID_DIFFERENT.incrementAndGet() <= 20) {
            System.out.println("[Ionium] liquid differs at " + x + " " + y + " " + z + ": " + ourInts / 7 + " vertices against "
                    + vanillaVertices + (firstDifference < 0 ? "" : ", first at vertex " + firstDifference / 7 + " value " + firstDifference % 7
                    + " (" + Integer.toHexString(ours[firstDifference]) + " against " + Integer.toHexString(vanilla.get(firstDifference)) + ")"));
        }
        if (blocks % 5000 == 0) {
            System.out.println("[Ionium] liquid blocks drawn both ways: " + blocks + ", different: " + FLUID_DIFFERENT.get());
        }
    }

    private MeshDebug() {
    }

    public static boolean useFastBlocks(RenderSection section) {
        if (!IoniumConfig.FAST_BLOCK_RENDERER) {
            return false;
        }
        return !ENABLED || (section.getChunkX() + section.getChunkY() + section.getChunkZ() & 1) == 0;
    }

    public static void record(boolean fast, long nanos) {
        // An empty section takes a few microseconds either way and would only blur the numbers
        if (nanos < 20_000L) {
            return;
        }
        (fast ? FAST_NANOS : VANILLA_NANOS).addAndGet(nanos);
        long count = (fast ? FAST_COUNT : VANILLA_COUNT).incrementAndGet() + (fast ? VANILLA_COUNT : FAST_COUNT).get();
        long report = NEXT_REPORT.get();
        if (count >= report && NEXT_REPORT.compareAndSet(report, report + 500)) {
            System.out.println("[Ionium] meshing: vanilla " + VANILLA_NANOS.get() / 1000 / Math.max(VANILLA_COUNT.get(), 1) + " us/section over "
                    + VANILLA_COUNT.get() + ", fast " + FAST_NANOS.get() / 1000 / Math.max(FAST_COUNT.get(), 1) + " us/section over " + FAST_COUNT.get());
        }
    }
}
