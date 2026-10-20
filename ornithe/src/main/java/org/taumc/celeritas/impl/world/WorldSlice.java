package org.taumc.celeritas.impl.world;

//? if >=1.8 {
/*
import net.minecraft.block.Block;
import net.minecraft.block.Blocks;
import net.minecraft.block.entity.BlockEntity;
import net.minecraft.block.state.BlockState;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.Direction;
import net.minecraft.world.LightType;
import net.minecraft.world.World;
import net.minecraft.world.WorldView;
import net.minecraft.world.biome.Biome;
import net.minecraft.world.chunk.WorldChunk;
import net.minecraft.world.chunk.WorldChunkSection;
import net.minecraft.world.gen.WorldGeneratorType;
import org.embeddedt.embeddium.impl.util.position.SectionPos;
import org.embeddedt.embeddium.impl.world.LegacyLightRules;
import org.taumc.celeritas.impl.compat.ForgeCompat;
import org.taumc.celeritas.impl.world.biome.BiomeColorCache;
import org.taumc.celeritas.impl.world.biome.BiomeTint;
import org.taumc.celeritas.impl.world.cloned.ChunkRenderContext;
import org.taumc.celeritas.impl.world.cloned.ClonedChunkSection;
import org.taumc.celeritas.impl.world.cloned.ClonedChunkSectionCache;

import java.util.Arrays;

/^*
 * The world as one chunk builder worker sees it: the 3x3x3 sections around the one being meshed, unpacked from
 * {@link ClonedChunkSection}s into flat arrays. Vanilla and Forge code read it through {@link WorldView}, so the
 * block renderer, the liquid renderer and model hooks get a consistent snapshot and never touch live chunks.
 * <p>
 * Reads outside the copied sections return air and default light. One slice belongs to one worker and is reused
 * for every section that worker builds.
 ^/
public class WorldSlice implements WorldView {
    private static final int SECTION_BLOCK_COUNT = 16 * 16 * 16;

    /^* How far past the section blocks are read; the vanilla renderer looks two blocks out for smooth lighting. ^/
    public static final int NEIGHBOR_BLOCK_RADIUS = 2;
    private static final int NEIGHBOR_SECTION_RADIUS = 1;

    /^* Sections per axis in the slice. ^/
    public static final int SECTION_LENGTH = 1 + NEIGHBOR_SECTION_RADIUS * 2;
    private static final int TABLE_LENGTH = 4;
    private static final int TABLE_BITS = 2;
    private static final int SECTION_TABLE_SIZE = TABLE_LENGTH * TABLE_LENGTH * TABLE_LENGTH;

    private final World world;
    private final WorldGeneratorType generatorType;
    private final boolean dark;
    private final int defaultSkyLight;

    private final BlockState[][] blockStates;
    private ClonedChunkSection[] sections;
    private final Biome[][] biomes;

    private final BiomeColorCache biomeColorCache;

    private SectionPos origin;
    private int baseX, baseY, baseZ;
    private int minX, minY, minZ, maxX, maxY, maxZ;

    /^*
     * Gathers the cloned sections a meshing task needs. Runs on the render thread. Returns null when the origin
     * section has no blocks, so no task is created for it.
     ^/
    public static ChunkRenderContext prepare(World world, SectionPos origin, ClonedChunkSectionCache cache) {
        WorldChunk chunk = world.getChunkAt(origin.x(), origin.z());
        WorldChunkSection[] chunkSections = chunk.getSections();

        if (origin.y() < 0 || origin.y() >= chunkSections.length) {
            return null;
        }

        WorldChunkSection section = chunkSections[origin.y()];

        if (section == null || section.isEmpty()) {
            return null;
        }

        int minSectionX = origin.x() - NEIGHBOR_SECTION_RADIUS;
        int minSectionY = origin.y() - NEIGHBOR_SECTION_RADIUS;
        int minSectionZ = origin.z() - NEIGHBOR_SECTION_RADIUS;

        ClonedChunkSection[] sections = new ClonedChunkSection[SECTION_TABLE_SIZE];

        for (int x = 0; x < SECTION_LENGTH; x++) {
            for (int z = 0; z < SECTION_LENGTH; z++) {
                for (int y = 0; y < SECTION_LENGTH; y++) {
                    sections[getLocalSectionIndex(x, y, z)] = cache.acquire(minSectionX + x, minSectionY + y, minSectionZ + z);
                }
            }
        }

        return new ChunkRenderContext(origin, sections);
    }

    public WorldSlice(World world) {
        this.world = world;
        this.generatorType = world.getGeneratorType();
        this.dark = world.dimension.isDark();
        this.defaultSkyLight = this.dark ? 0 : LightType.SKY.defaultValue;

        this.sections = new ClonedChunkSection[SECTION_TABLE_SIZE];
        this.blockStates = new BlockState[SECTION_TABLE_SIZE][];
        this.biomes = new Biome[SECTION_TABLE_SIZE][];

        for (int x = 0; x < SECTION_LENGTH; x++) {
            for (int y = 0; y < SECTION_LENGTH; y++) {
                for (int z = 0; z < SECTION_LENGTH; z++) {
                    this.blockStates[getLocalSectionIndex(x, y, z)] = new BlockState[SECTION_BLOCK_COUNT];
                }
            }
        }

        this.biomeColorCache = new BiomeColorCache(this);
    }

    /^* Unpacks the cloned sections of a task. Runs on the worker. ^/
    public void copyData(ChunkRenderContext context) {
        this.origin = context.origin();
        this.sections = context.getSections();

        this.baseX = (this.origin.x() - NEIGHBOR_SECTION_RADIUS) << 4;
        this.baseY = (this.origin.y() - NEIGHBOR_SECTION_RADIUS) << 4;
        this.baseZ = (this.origin.z() - NEIGHBOR_SECTION_RADIUS) << 4;

        this.minX = this.baseX;
        this.minY = this.baseY;
        this.minZ = this.baseZ;
        this.maxX = this.baseX + SECTION_LENGTH * 16 - 1;
        this.maxY = this.baseY + SECTION_LENGTH * 16 - 1;
        this.maxZ = this.baseZ + SECTION_LENGTH * 16 - 1;

        this.biomeColorCache.update(this.origin);

        BlockState air = Blocks.AIR.defaultState();

        for (int x = 0; x < SECTION_LENGTH; x++) {
            for (int y = 0; y < SECTION_LENGTH; y++) {
                for (int z = 0; z < SECTION_LENGTH; z++) {
                    int idx = getLocalSectionIndex(x, y, z);
                    ClonedChunkSection section = this.sections[idx];

                    this.biomes[idx] = section.getBiomes();
                    unpackBlockStates(this.blockStates[idx], section, air);
                }
            }
        }
    }

    private static void unpackBlockStates(BlockState[] states, ClonedChunkSection section, BlockState air) {
        char[] ids = section.getBlockStateIds();

        if (ids == null) {
            Arrays.fill(states, air);
            return;
        }

        for (int i = 0; i < SECTION_BLOCK_COUNT; i++) {
            int id = ids[i];
            BlockState state = id == 0 ? null : Block.STATE_REGISTRY.get(id);
            states[i] = state != null ? state : air;
        }
    }

    /^* Drops the references to the cloned sections once a task is done with them. ^/
    public void reset() {
        Arrays.fill(this.sections, null);
        Arrays.fill(this.biomes, null);
    }

    public SectionPos getOrigin() {
        return this.origin;
    }

    private boolean contains(int x, int y, int z) {
        return x >= this.minX && x <= this.maxX
                && y >= this.minY && y <= this.maxY
                && z >= this.minZ && z <= this.maxZ;
    }

    @Override
    public BlockState getBlockState(BlockPos pos) {
        return this.getBlockState(pos.getX(), pos.getY(), pos.getZ());
    }

    public BlockState getBlockState(int x, int y, int z) {
        if (!this.contains(x, y, z)) {
            return Blocks.AIR.defaultState();
        }

        return this.getBlockStateRelative(x - this.baseX, y - this.baseY, z - this.baseZ);
    }

    /^* Reads a block by its offset from the slice corner. Not bounds checked. ^/
    public BlockState getBlockStateRelative(int relX, int relY, int relZ) {
        return this.blockStates[getLocalSectionIndex(relX >> 4, relY >> 4, relZ >> 4)]
                [ClonedChunkSection.blockIndex(relX & 15, relY & 15, relZ & 15)];
    }

    @Override
    public boolean isAir(BlockPos pos) {
        return this.getBlockState(pos).getBlock() == Blocks.AIR;
    }

    @Override
    public BlockEntity getBlockEntity(BlockPos pos) {
        return this.getBlockEntity(pos.getX(), pos.getY(), pos.getZ());
    }

    public BlockEntity getBlockEntity(int x, int y, int z) {
        if (!this.contains(x, y, z)) {
            return null;
        }

        int relX = x - this.baseX;
        int relY = y - this.baseY;
        int relZ = z - this.baseZ;

        return this.sections[getLocalSectionIndex(relX >> 4, relY >> 4, relZ >> 4)]
                .getBlockEntity(relX & 15, relY & 15, relZ & 15);
    }

    /^*
     * The lightmap coordinate of a block, as {@code WorldRegion.getLightColor} computes it: sky light in the high
     * bits, the larger of block light and the light the block itself emits in the low bits. Blocks that use
     * neighbour light take the brightest of their six neighbours.
     ^/
    @Override
    public int getLightColor(BlockPos pos, int ambient) {
        int x = pos.getX();
        int y = pos.getY();
        int z = pos.getZ();

        if (!this.contains(x, y, z)) {
            return LegacyLightRules.packLightColor(this.defaultSkyLight, 0, ambient);
        }

        int sky = this.dark ? 0 : this.getBrightness(LightType.SKY, x, y, z);
        int block = this.getBrightness(LightType.BLOCK, x, y, z);

        return LegacyLightRules.packLightColor(sky, block, ambient);
    }

    private int getBrightness(LightType type, int x, int y, int z) {
        if (this.getBlockState(x, y, z).getBlock().usesNeighborLight()) {
            return LegacyLightRules.neighbourLight((nx, ny, nz) -> this.getLight(type, nx, ny, nz), x, y, z);
        }

        return this.getLight(type, x, y, z);
    }

    /^* The stored light at a position, with the vanilla defaults outside the world and outside the slice. ^/
    public int getLight(LightType type, int x, int y, int z) {
        if (y < 0 || y >= 256) {
            return type == LightType.SKY ? this.defaultSkyLight : 0;
        }

        if (!this.contains(x, y, z)) {
            return type == LightType.SKY ? this.defaultSkyLight : 0;
        }

        int relX = x - this.baseX;
        int relY = y - this.baseY;
        int relZ = z - this.baseZ;

        return this.sections[getLocalSectionIndex(relX >> 4, relY >> 4, relZ >> 4)]
                .getLight(type, relX & 15, relY & 15, relZ & 15);
    }

    @Override
    public Biome getBiome(BlockPos pos) {
        return this.getBiome(pos.getX(), pos.getY(), pos.getZ());
    }

    public Biome getBiome(int x, int y, int z) {
        int relX = x - this.baseX;
        int relZ = z - this.baseZ;
        int sectionX = relX >> 4;
        int sectionZ = relZ >> 4;

        if (sectionX < 0 || sectionX >= SECTION_LENGTH || sectionZ < 0 || sectionZ >= SECTION_LENGTH) {
            return Biome.DEFAULT;
        }

        // every section of a column carries the same biome array, so the middle one is as good as any
        Biome[] column = this.biomes[getLocalSectionIndex(sectionX, NEIGHBOR_SECTION_RADIUS, sectionZ)];

        if (column == null) {
            return Biome.DEFAULT;
        }

        return column[(relZ & 15) << 4 | (relX & 15)];
    }

    /^* The blended biome colour at a position, served from the per-slice cache. ^/
    public int getBlockTint(BlockPos pos, BiomeTint tint) {
        return this.biomeColorCache.getColor(tint, pos.getX(), pos.getY(), pos.getZ());
    }

    @Override
    public boolean isEmpty() {
        return false;
    }

    @Override
    public int getDirectSignal(BlockPos pos, Direction direction) {
        BlockState state = this.getBlockState(pos);
        return state.getBlock().getDirectSignal(this, pos, state, direction);
    }

    @Override
    public WorldGeneratorType getGeneratorType() {
        return this.generatorType;
    }

    /^*
     * Forge adds this to its world view interface. It is a plain method here because the module compiles against
     * vanilla; at runtime Forge finds it through the interface.
     ^/
    public boolean isSideSolid(BlockPos pos, Direction side, boolean fallback) {
        if (!this.contains(pos.getX(), pos.getY(), pos.getZ())) {
            return fallback;
        }

        return ForgeCompat.isSideSolid(this.getBlockState(pos).getBlock(), this, pos, side);
    }

    public World getWorld() {
        return this.world;
    }

    public static int getLocalSectionIndex(int x, int y, int z) {
        return y << TABLE_BITS << TABLE_BITS | z << TABLE_BITS | x;
    }
}
*///?}
