package org.taumc.celeritas.impl.world.cloned;

//? if >=1.8 {
/*
import it.unimi.dsi.fastutil.longs.Long2ReferenceLinkedOpenHashMap;
import it.unimi.dsi.fastutil.longs.Long2ReferenceOpenHashMap;
import net.minecraft.world.World;
import net.minecraft.world.biome.Biome;
import org.embeddedt.embeddium.impl.util.PositionUtil;

import java.util.concurrent.TimeUnit;

/^*
 * Keeps recently cloned sections around for a few seconds, since neighbouring sections rebuilt in the same frames
 * share most of their surroundings. Entries are dropped when the section is scheduled for a rebuild. The biomes of
 * a chunk column are read once and shared by the clones of its sections.
 ^/
public class ClonedChunkSectionCache {
    private static final int MAX_CACHE_SIZE = 512;
    private static final long MAX_CACHE_DURATION = TimeUnit.SECONDS.toNanos(5);
    private static final int MAX_BIOME_COLUMNS = 1024;

    private final World world;

    private final Long2ReferenceLinkedOpenHashMap<ClonedChunkSection> positionToEntry = new Long2ReferenceLinkedOpenHashMap<>();
    private final Long2ReferenceOpenHashMap<Biome[]> columnBiomes = new Long2ReferenceOpenHashMap<>();

    private static final long CLEANUP_INTERVAL = TimeUnit.MILLISECONDS.toNanos(500);

    private long time;
    private long lastCleanup;

    public ClonedChunkSectionCache(World world) {
        this.world = world;
        this.time = System.nanoTime();
    }

    public synchronized void cleanup() {
        this.time = System.nanoTime();
        // Called every frame; entries live for seconds, so looking through all of them twice a second is enough.
        if (this.time - this.lastCleanup < CLEANUP_INTERVAL) {
            return;
        }
        this.lastCleanup = this.time;
        this.positionToEntry.values()
                .removeIf(entry -> this.time > (entry.getLastUsedTimestamp() + MAX_CACHE_DURATION));
    }

    public synchronized ClonedChunkSection acquire(int x, int y, int z) {
        long pos = PositionUtil.packSection(x, y, z);
        ClonedChunkSection section = this.positionToEntry.getAndMoveToLast(pos);

        if (section == null) {
            section = new ClonedChunkSection(this.world, x, y, z, this.acquireBiomes(x, z));

            while (this.positionToEntry.size() >= MAX_CACHE_SIZE) {
                this.positionToEntry.removeFirst();
            }

            this.positionToEntry.putAndMoveToLast(pos, section);
        }

        section.setLastUsedTimestamp(this.time);

        return section;
    }

    private Biome[] acquireBiomes(int x, int z) {
        long pos = columnKey(x, z);
        Biome[] biomes = this.columnBiomes.get(pos);

        if (biomes == null) {
            if (this.columnBiomes.size() >= MAX_BIOME_COLUMNS) {
                this.columnBiomes.clear();
            }

            biomes = ClonedChunkSection.readBiomes(this.world, x, z);
            this.columnBiomes.put(pos, biomes);
        }

        return biomes;
    }

    /^* Forgets the clone of a section, so the next build takes a fresh one. ^/
    public synchronized void invalidate(int x, int y, int z) {
        this.positionToEntry.remove(PositionUtil.packSection(x, y, z));
    }

    /^*
     * Forgets a section whose chunk may have changed as a whole, and the biomes of its column with it: a chunk that
     * is loaded or sent again may carry other biomes.
     ^/
    public synchronized void invalidateWithBiomes(int x, int y, int z) {
        this.positionToEntry.remove(PositionUtil.packSection(x, y, z));
        this.columnBiomes.remove(columnKey(x, z));
    }

    private static long columnKey(int x, int z) {
        return (long) x << 32 | (z & 0xFFFFFFFFL);
    }
}
*///?}
