package org.taumc.celeritas.impl.world;

//? if >=1.8 {
/*
import it.unimi.dsi.fastutil.longs.LongIterator;
import it.unimi.dsi.fastutil.longs.LongOpenHashSet;
import net.minecraft.block.Block;
import net.minecraft.block.state.BlockState;
import net.minecraft.client.world.ClientWorld;
import net.minecraft.util.math.BlockPos;
import net.minecraft.world.LightType;
import net.minecraft.world.World;
import net.minecraft.world.chunk.ChunkNibbleStorage;
import net.minecraft.world.chunk.WorldChunk;
import net.minecraft.world.chunk.WorldChunkSection;
import org.embeddedt.embeddium.impl.util.PositionUtil;
import org.embeddedt.embeddium.impl.world.LegacyBulkRelight;
import org.taumc.celeritas.impl.IoniumConfig;
import org.taumc.celeritas.mixin.core.WorldChunkHeightAccessor;

/^*
 * Lights the block changes a server sends in large numbers, like a pasted schematic, once instead of block by block.
 *
 * Vanilla relights around every block it is told about, a few hundred light changes each. A paste of 800000 blocks
 * kept the client busy for most of a minute, without a frame drawn, until the server gave up on it. Here the first
 * blocks of a batch are handled the vanilla way. When more follow, the rest are only placed, and the sections they
 * touched are lit together at the end of the batch. A batch is everything the client works through between two frames.
 *
 * Only used on the client thread. The integrated server passes through the same methods with its own world, which
 * never is the one that defers.
 ^/
public final class BulkBlockUpdates {
    /^* So many blocks per batch get the vanilla treatment, which is cheaper for a few blocks. ^/
    private static final int VANILLA_BLOCKS = 128;

    private static final int KNOWN = 1 << 15;
    private static final int BLOCKS_SKY = 1 << 8;

    /^* Per block state id: KNOWN, BLOCKS_SKY and the packed light properties. Filled in as ids come up. ^/
    private static final short[] STATES = new short[1 << 16];

    private static final LongOpenHashSet CHANGED = new LongOpenHashSet();

    private static boolean inBatch;
    private static int blocks;
    private static ClientWorld deferring;

    private BulkBlockUpdates() {
    }

    public static void beginBatch() {
        inBatch = IoniumConfig.BULK_BLOCK_UPDATES;
        blocks = 0;
    }

    /^* Called before the client places a block the server told it about. ^/
    public static void beforeBlockUpdate(ClientWorld world, BlockPos pos) {
        if (!inBatch) {
            return;
        }
        if (deferring != null && deferring != world) {
            // the player changed worlds in the middle of the batch; nobody sees the old one any more
            CHANGED.clear();
            deferring = null;
            blocks = 0;
        }
        if (++blocks <= VANILLA_BLOCKS || pos.getY() < 0 || pos.getY() >= 256) {
            return;
        }
        deferring = world;
        CHANGED.add(PositionUtil.packSection(pos.getX() >> 4, pos.getY() >> 4, pos.getZ() >> 4));
    }

    /^* Whether light updates in this world are left out for now, because the end of the batch takes care of them. ^/
    public static boolean isDeferring(World world) {
        return world == deferring;
    }

    /^* @param current the world the player is in now, may be null ^/
    public static void endBatch(ClientWorld current) {
        inBatch = false;
        ClientWorld world = deferring;
        if (world == null) {
            return;
        }
        deferring = null;
        try {
            if (world == current) {
                relight(world, CHANGED);
            }
        } finally {
            CHANGED.clear();
            // a huge paste would otherwise leave a huge table behind
            CHANGED.trim(1024);
        }
    }

    /^* Brings the height maps of the changed chunks up to date, then the light around the changed sections. ^/
    static void relight(World world, LongOpenHashSet changed) {
        LongOpenHashSet columns = new LongOpenHashSet();
        LongIterator iterator = changed.iterator();
        while (iterator.hasNext()) {
            long pos = iterator.nextLong();
            columns.add(PositionUtil.packSection(PositionUtil.unpackSectionX(pos), 0, PositionUtil.unpackSectionZ(pos)));
        }

        iterator = columns.iterator();
        while (iterator.hasNext()) {
            long pos = iterator.nextLong();
            WorldChunk chunk = world.getChunkAt(PositionUtil.unpackSectionX(pos), PositionUtil.unpackSectionZ(pos));
            if (!chunk.isEmpty()) {
                updateHeights(chunk, changed);
            }
        }

        LegacyBulkRelight.relight(new Access(world), changed);
    }

    private static void updateHeights(WorldChunk chunk, LongOpenHashSet changed) {
        WorldChunkSection[] sections = chunk.getSections();
        int[] heights = chunk.getHeightMap();
        int lowest = Integer.MAX_VALUE;
        // lowest and highest block that gained or lost its view of the sky
        int from = Integer.MAX_VALUE, to = -1;

        for (int column = 0; column < 256; column++) {
            int height = findHeight(sections, column);
            int old = heights[column];
            if (height != old) {
                heights[column] = height;
                from = Math.min(from, Math.min(height, old));
                to = Math.max(to, Math.max(height, old) - 1);
            }
            lowest = Math.min(lowest, height);
        }

        ((WorldChunkHeightAccessor) chunk).celeritas$setLowestHeight(lowest);
        for (int y = from >> 4; y <= Math.min(to, 255) >> 4; y++) {
            changed.add(PositionUtil.packSection(chunk.chunkX, y, chunk.chunkZ));
        }
    }

    private static int findHeight(WorldChunkSection[] sections, int column) {
        for (int i = sections.length - 1; i >= 0; i--) {
            WorldChunkSection section = sections[i];
            if (section == null || section.isEmpty()) {
                continue;
            }
            char[] ids = section.getBlockStates();
            for (int y = 15; y >= 0; y--) {
                if ((state(ids[y << 8 | column]) & BLOCKS_SKY) != 0) {
                    return (i << 4 | y) + 1;
                }
            }
        }
        return 0;
    }

    private static int state(int id) {
        int known = STATES[id];
        if (known == 0) {
            BlockState state = Block.STATE_REGISTRY.get(id);
            int opacity = 0, emission = 0;
            if (state != null) {
                opacity = state.getBlock().getOpacity();
                emission = state.getBlock().getLightLevel();
            }
            known = KNOWN | (opacity != 0 ? BLOCKS_SKY : 0) | LegacyBulkRelight.packBlock(opacity, emission) & 0xFF;
            STATES[id] = (short) known;
        }
        return known;
    }

    private static final class Access implements LegacyBulkRelight.LightWorld {
        private final World world;
        private final boolean hasSky;
        private final BlockPos.Mutable pos = new BlockPos.Mutable();
        private WorldChunk lastChunk;

        Access(World world) {
            this.world = world;
            this.hasSky = !world.dimension.isDark();
        }

        private WorldChunk chunk(int x, int z) {
            WorldChunk chunk = this.lastChunk;
            if (chunk == null || chunk.chunkX != x || chunk.chunkZ != z || chunk.isEmpty()) {
                this.lastChunk = chunk = this.world.getChunkAt(x, z);
            }
            return chunk;
        }

        @Override
        public boolean hasSkyLight() {
            return this.hasSky;
        }

        @Override
        public boolean isLoaded(int sectionX, int sectionY, int sectionZ) {
            return sectionY >= 0 && sectionY < 16 && !this.chunk(sectionX, sectionZ).isEmpty();
        }

        @Override
        public int getHeight(int x, int z) {
            return this.chunk(x >> 4, z >> 4).getHeightMap()[(z & 15) << 4 | x & 15];
        }

        @Override
        public void readBlocks(int sectionX, int sectionY, int sectionZ, byte[] out) {
            WorldChunkSection section = this.chunk(sectionX, sectionZ).getSections()[sectionY];
            if (section == null || section.isEmpty()) {
                java.util.Arrays.fill(out, LegacyBulkRelight.packBlock(0, 0));
                return;
            }
            char[] ids = section.getBlockStates();
            for (int i = 0; i < out.length; i++) {
                out[i] = (byte) state(ids[i]);
            }
        }

        @Override
        public int getLight(int x, int y, int z) {
            WorldChunk chunk = this.chunk(x >> 4, z >> 4);
            this.pos.set(x, y, z);
            int sky = this.hasSky ? chunk.getLight(LightType.SKY, this.pos) : 0;
            return sky << 4 | chunk.getLight(LightType.BLOCK, this.pos);
        }

        @Override
        public void writeLight(int sectionX, int sectionY, int sectionZ, byte[] light) {
            WorldChunk chunk = this.chunk(sectionX, sectionZ);
            WorldChunkSection section = chunk.getSections()[sectionY];
            if (section == null) {
                if (this.isLightOfMissingSection(chunk, sectionY, light)) {
                    return;
                }
                // vanilla also creates the section when light reaches into it
                section = chunk.getSections()[sectionY] = new WorldChunkSection(sectionY << 4, this.hasSky);
            }

            boolean changed = write(section.getBlockLightStorage(), light, 0);
            if (this.hasSky) {
                changed |= write(section.getSkyLightStorage(), light, 4);
            }
            if (changed) {
                int x = sectionX << 4, y = sectionY << 4, z = sectionZ << 4;
                this.world.notifyRegionChanged(x, y, z, x + 15, y + 15, z + 15);
            }
        }

        /^* A section that does not exist counts as lit by the sky above the height map and dark below it. ^/
        private boolean isLightOfMissingSection(WorldChunk chunk, int sectionY, byte[] light) {
            int[] heights = chunk.getHeightMap();
            for (int i = 0; i < light.length; i++) {
                int sky = this.hasSky && (sectionY << 4 | i >> 8) >= heights[i & 255] ? 15 : 0;
                if ((light[i] & 0xFF) != sky << 4) {
                    return false;
                }
            }
            return true;
        }

        /^* Packs one kind of light into the two-blocks-per-byte form of the section; false when it was the same. ^/
        private static boolean write(ChunkNibbleStorage storage, byte[] light, int shift) {
            byte[] data = storage.getData();
            boolean changed = false;
            for (int i = 0; i < data.length; i++) {
                byte value = (byte) (light[i << 1] >> shift & 15 | (light[i << 1 | 1] >> shift & 15) << 4);
                if (data[i] != value) {
                    data[i] = value;
                    changed = true;
                }
            }
            return changed;
        }
    }
}
*///?}
