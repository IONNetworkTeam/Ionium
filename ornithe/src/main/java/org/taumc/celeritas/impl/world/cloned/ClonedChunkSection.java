package org.taumc.celeritas.impl.world.cloned;

//? if >=1.8 {
/*
import it.unimi.dsi.fastutil.shorts.Short2ObjectMap;
import it.unimi.dsi.fastutil.shorts.Short2ObjectOpenHashMap;
import net.minecraft.block.Block;
import net.minecraft.block.Blocks;
import net.minecraft.block.entity.BlockEntity;
import net.minecraft.block.state.BlockState;
import net.minecraft.util.math.BlockPos;
import net.minecraft.world.LightType;
import net.minecraft.world.World;
import net.minecraft.world.biome.Biome;
import net.minecraft.world.chunk.ChunkNibbleStorage;
import net.minecraft.world.chunk.WorldChunk;
import net.minecraft.world.chunk.WorldChunkSection;
import org.embeddedt.embeddium.impl.util.position.SectionPos;
import org.embeddedt.embeddium.impl.world.LegacyLightRules;
import org.taumc.celeritas.api.ExtraSections;

import java.util.Map;

/^*
 * A copy of one 16x16x16 chunk section taken on the render thread, so chunk meshing can read it from a worker
 * without racing the game. Holds the raw state ids and light nibbles (three array copies), the biomes of the chunk
 * column (one array shared by the sections of a column), and the block entities inside the section.
 ^/
public class ClonedChunkSection {
    private static final int BLOCK_COUNT = 16 * 16 * 16;
    private static final int COLUMN_COUNT = 16 * 16;
    private static final int LIGHT_BYTES = BLOCK_COUNT / 2;

    private final SectionPos sectionPos;

    /^* State ids as the section stores them, or null when the section holds no blocks. ^/
    private final char[] blockStates;
    /^* Block light nibbles, or null when there is no section. ^/
    private final byte[] blockLight;
    /^* Sky light nibbles, or null when there is no section or the dimension has no sky. ^/
    private final byte[] skyLight;
    /^*
     * Heightmap of the chunk column, only kept when there is no section at all, to answer sky light for the empty
     * space. A section that exists but holds only air still stores light that spilled in from its neighbours.
     ^/
    private final int[] heightMap;
    /^* Neither the game nor a mod has a section here, so it is open sky down to the bottom. ^/
    private final boolean outsideWorld;
    private final boolean dark;

    private final Biome[] biomes;
    private final Short2ObjectMap<BlockEntity> blockEntities;

    private long lastUsedTimestamp = Long.MAX_VALUE;

    ClonedChunkSection(World world, int x, int y, int z, Biome[] biomes) {
        this.sectionPos = new SectionPos(x, y, z);

        WorldChunk chunk = world.getChunkAt(x, z);

        if (chunk == null) {
            throw new RuntimeException(String.format("Could not retrieve chunk at %d, %d", x, z));
        }

        this.dark = world.dimension.isDark();

        WorldChunkSection section = ExtraSections.get(chunk, y);
        this.outsideWorld = section == null && ExtraSections.isOutside(y);

        if (section == null) {
            this.blockStates = null;
            this.blockLight = null;
            this.skyLight = null;
            this.heightMap = this.outsideWorld ? null : chunk.getHeightMap().clone();
        } else {
            this.blockStates = section.isEmpty() ? null : section.getBlockStates().clone();
            this.blockLight = copyNibbles(section.getBlockLightStorage());
            this.skyLight = this.dark ? null : copyNibbles(section.getSkyLightStorage());
            this.heightMap = null;
        }

        this.biomes = biomes;
        this.blockEntities = new Short2ObjectOpenHashMap<>();

        this.populateBlockEntities(chunk);
    }

    private static byte[] copyNibbles(ChunkNibbleStorage storage) {
        if (storage == null) {
            return null;
        }
        byte[] data = storage.getData();
        return data.length == LIGHT_BYTES ? data.clone() : null;
    }

    /^* Reads the biomes of a chunk column, indexed {@code z << 4 | x}. ^/
    static Biome[] readBiomes(World world, int chunkX, int chunkZ) {
        Biome[] biomes = new Biome[COLUMN_COUNT];
        BlockPos.Mutable pos = new BlockPos.Mutable();
        int blockX = chunkX << 4;
        int blockZ = chunkZ << 4;

        for (int z = 0; z < 16; z++) {
            for (int x = 0; x < 16; x++) {
                pos.set(blockX + x, 100, blockZ + z);
                biomes[z << 4 | x] = world.getBiome(pos);
            }
        }

        return biomes;
    }

    private void populateBlockEntities(WorldChunk chunk) {
        Map<BlockPos, BlockEntity> entities = chunk.getBlockEntities();

        if (entities.isEmpty()) {
            return;
        }

        int minY = this.sectionPos.minY();
        int maxY = this.sectionPos.maxY();

        for (Map.Entry<BlockPos, BlockEntity> entry : entities.entrySet()) {
            BlockPos pos = entry.getKey();
            int y = pos.getY();

            if (y >= minY && y <= maxY) {
                this.blockEntities.put(packLocal(pos.getX() & 15, y & 15, pos.getZ() & 15), entry.getValue());
            }
        }
    }

    /^* Whether the section holds no blocks. It may still carry light from its neighbours. ^/
    public boolean isEmpty() {
        return this.blockStates == null;
    }

    public BlockState getBlockState(int x, int y, int z) {
        if (this.blockStates == null) {
            return Blocks.AIR.defaultState();
        }

        int id = this.blockStates[blockIndex(x, y, z)];
        BlockState state = id == 0 ? null : Block.STATE_REGISTRY.get(id);

        return state != null ? state : Blocks.AIR.defaultState();
    }

    /^* Raw state ids, or null for an empty section. Callers must not modify the array. ^/
    public char[] getBlockStateIds() {
        return this.blockStates;
    }

    /^*
     * The stored light level at a local position, following {@code WorldChunk.getLight}: an absent section is
     * fully sky lit above the heightmap and dark below it, and a dark dimension has no sky light at all.
     ^/
    public int getLight(LightType type, int x, int y, int z) {
        if (this.outsideWorld) {
            return type == LightType.SKY && !this.dark ? 15 : 0;
        }

        if (this.heightMap != null) {
            if (type == LightType.SKY && !this.dark) {
                return LegacyLightRules.skyLightForEmptyColumn(this.sectionPos.minY() + y, this.heightMap[z << 4 | x]);
            }
            return 0;
        }

        byte[] nibbles = type == LightType.SKY ? this.skyLight : this.blockLight;

        if (nibbles == null) {
            return 0;
        }

        return nibble(nibbles, blockIndex(x, y, z));
    }

    /^*
     * The light of a run of blocks along x, sky light in the high and block light in the low four bits, with the
     * same rules as {@link #getLight}.
     ^/
    public void packLight(byte[] out, int at, int x, int y, int z, int count) {
        if (this.outsideWorld) {
            java.util.Arrays.fill(out, at, at + count, (byte) (this.dark ? 0 : 15 << 4));
            return;
        }

        if (this.heightMap != null) {
            for (int i = 0; i < count; i++) {
                int sky = this.dark ? 0 : LegacyLightRules.skyLightForEmptyColumn(this.sectionPos.minY() + y, this.heightMap[z << 4 | (x + i)]);
                out[at + i] = (byte) (sky << 4);
            }
            return;
        }

        byte[] skyLight = this.skyLight, blockLight = this.blockLight;
        int index = blockIndex(x, y, z);

        for (int i = 0; i < count; i++) {
            int sky = skyLight == null ? 0 : nibble(skyLight, index + i);
            int block = blockLight == null ? 0 : nibble(blockLight, index + i);
            out[at + i] = (byte) (sky << 4 | block);
        }
    }

    public Biome getBiome(int x, int z) {
        return this.biomes[z << 4 | x];
    }

    public Biome[] getBiomes() {
        return this.biomes;
    }

    public BlockEntity getBlockEntity(int x, int y, int z) {
        return this.blockEntities.get(packLocal(x, y, z));
    }

    public SectionPos getPosition() {
        return this.sectionPos;
    }

    public long getLastUsedTimestamp() {
        return this.lastUsedTimestamp;
    }

    public void setLastUsedTimestamp(long timestamp) {
        this.lastUsedTimestamp = timestamp;
    }

    /^* The index the vanilla section uses for its state and light arrays. ^/
    public static int blockIndex(int x, int y, int z) {
        return y << 8 | z << 4 | x;
    }

    private static int nibble(byte[] data, int index) {
        int b = data[index >> 1];
        return (index & 1) == 0 ? b & 15 : (b >> 4) & 15;
    }

    private static short packLocal(int x, int y, int z) {
        return (short) (x << 8 | z << 4 | y);
    }
}
*///?}
