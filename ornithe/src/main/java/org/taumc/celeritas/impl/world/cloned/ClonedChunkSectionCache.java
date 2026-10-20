package org.taumc.celeritas.impl.world.cloned;

//? if >=1.8 {
/*
import it.unimi.dsi.fastutil.longs.Long2ReferenceLinkedOpenHashMap;
import net.minecraft.world.World;
import org.embeddedt.embeddium.impl.util.PositionUtil;

import java.util.concurrent.TimeUnit;

/^*
 * Keeps recently cloned sections around for a few seconds, since neighbouring sections rebuilt in the same frames
 * share most of their surroundings. Entries are dropped when the section is scheduled for a rebuild.
 ^/
public class ClonedChunkSectionCache {
    private static final int MAX_CACHE_SIZE = 512;
    private static final long MAX_CACHE_DURATION = TimeUnit.SECONDS.toNanos(5);

    private final World world;

    private final Long2ReferenceLinkedOpenHashMap<ClonedChunkSection> positionToEntry = new Long2ReferenceLinkedOpenHashMap<>();

    private long time;

    public ClonedChunkSectionCache(World world) {
        this.world = world;
        this.time = System.nanoTime();
    }

    public synchronized void cleanup() {
        this.time = System.nanoTime();
        this.positionToEntry.values()
                .removeIf(entry -> this.time > (entry.getLastUsedTimestamp() + MAX_CACHE_DURATION));
    }

    public synchronized ClonedChunkSection acquire(int x, int y, int z) {
        long pos = PositionUtil.packSection(x, y, z);
        ClonedChunkSection section = this.positionToEntry.getAndMoveToLast(pos);

        if (section == null) {
            section = new ClonedChunkSection(this.world, x, y, z);

            while (this.positionToEntry.size() >= MAX_CACHE_SIZE) {
                this.positionToEntry.removeFirst();
            }

            this.positionToEntry.putAndMoveToLast(pos, section);
        }

        section.setLastUsedTimestamp(this.time);

        return section;
    }

    public synchronized void invalidate(int x, int y, int z) {
        this.positionToEntry.remove(PositionUtil.packSection(x, y, z));
    }
}
*///?}
