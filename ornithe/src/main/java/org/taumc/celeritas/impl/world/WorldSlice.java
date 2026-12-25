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
import org.taumc.celeritas.impl.world.biome.SliceBiomeColors;
import org.taumc.celeritas.impl.world.biome.BiomeTint;
import org.taumc.celeritas.impl.world.cloned.ChunkRenderContext;
import org.taumc.celeritas.impl.world.cloned.ClonedChunkSection;
import org.taumc.celeritas.impl.world.cloned.ClonedChunkSectionCache;

import java.util.Arrays;

/^*
 * The world as one chunk builder worker sees it: the 3x3x3 sections around the one being meshed, taken from
 * {@link ClonedChunkSection}s. Vanilla and Forge code read it through {@link WorldView}, so the block renderer, the
 * liquid renderer and model hooks get a consistent snapshot and never touch live chunks.
 * <p>
 * The block states and the light of the section and of the two blocks around it, which is as far as the vanilla
 * renderer looks, are unpacked into flat arrays. Reads further out are rare and decode the cloned section directly. Reads
 * outside the copied sections return air and default light. One slice belongs to one worker and is reused for
 * every section that worker builds.
 ^/
public class WorldSlice implements WorldView {
    /^* How far past the section blocks are read; the vanilla renderer looks two blocks out for smooth lighting. ^/
    public static final int NEIGHBOR_BLOCK_RADIUS = 2;
    private static final int NEIGHBOR_SECTION_RADIUS = 1;

    /^* Sections per axis in the slice. ^/
    public static final int SECTION_LENGTH = 1 + NEIGHBOR_SECTION_RADIUS * 2;
    private static final int TABLE_LENGTH = 4;
    private static final int TABLE_BITS = 2;
    private static final int SECTION_TABLE_SIZE = TABLE_LENGTH * TABLE_LENGTH * TABLE_LENGTH;

    /^* Edge length of the unpacked block state box: the section plus the blocks around it. ^/
    private static final int BOX_LENGTH = 16 + NEIGHBOR_BLOCK_RADIUS * 2;
    /^* Where the box starts, counted from the corner of the slice. ^/
    private static final int BOX_OFFSET = NEIGHBOR_SECTION_RADIUS * 16 - NEIGHBOR_BLOCK_RADIUS;

    private final World world;
    private final WorldGeneratorType generatorType;
    private final boolean dark;
    private final int defaultSkyLight;

    private final BlockState air = Blocks.AIR.defaultState();
    private final BlockState[] blockStates = new BlockState[BOX_LENGTH * BOX_LENGTH * BOX_LENGTH];
    /^* Sky light in the high and block light in the low four bits, for the same box. ^/
    private final byte[] light = new byte[BOX_LENGTH * BOX_LENGTH * BOX_LENGTH];
    /^*
     * For the same box, what the light pipeline reads about a block in one int: the stored light and the shape facts
     * of {@link BlockStateTable}, packed as {@code LightDataAccess} does.
     ^/
    private final int[] lightWords = new int[BOX_LENGTH * BOX_LENGTH * BOX_LENGTH];
    /^* Box indices of the blocks whose light is not simply the stored one; settled once the box is unpacked. ^/
    private final BlockStateTable stateTable = new BlockStateTable();
    private int[] specialLight = new int[64];
    private int specialLightCount;
    private ClonedChunkSection[] sections;
    private final Biome[][] biomes;

    private final SliceBiomeColors biomeColorCache;

    private SectionPos origin;
    private int baseX, baseY, baseZ;
    private int boxX, boxY, boxZ;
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
        this.biomes = new Biome[SECTION_TABLE_SIZE][];

        this.biomeColorCache = new SliceBiomeColors(this);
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

        this.boxX = this.baseX + BOX_OFFSET;
        this.boxY = this.baseY + BOX_OFFSET;
        this.boxZ = this.baseZ + BOX_OFFSET;

        this.biomeColorCache.update(this.origin);
        this.specialLightCount = 0;
        BlockStateTable table = this.stateTable;

        for (int x = 0; x < SECTION_LENGTH; x++) {
            for (int y = 0; y < SECTION_LENGTH; y++) {
                for (int z = 0; z < SECTION_LENGTH; z++) {
                    int idx = getLocalSectionIndex(x, y, z);
                    ClonedChunkSection section = this.sections[idx];

                    this.biomes[idx] = section.getBiomes();
                    this.unpackBlockStates(section, table, x << 4, y << 4, z << 4);
                }
            }
        }

        this.applyReplacedStates();
        this.settleSpecialLight();
    }

    /^*
     * Mods show other blocks than the world holds by changing what {@link #getBlockState(int, int, int)} returns; ION
     * Client does so for blocks newer than 1.8. The meshing loop, the culling and the light read the unpacked arrays
     * and not that method, so every block goes through it once here and what comes back is what the arrays hold.
     ^/
    private void applyReplacedStates() {
        BlockState[] states = this.blockStates;
        int index = 0;
        for (int y = this.boxY; y < this.boxY + BOX_LENGTH; y++) {
            for (int z = this.boxZ; z < this.boxZ + BOX_LENGTH; z++) {
                for (int x = this.boxX; x < this.boxX + BOX_LENGTH; x++, index++) {
                    BlockState state = this.getBlockState(x, y, z);
                    if (state != states[index]) {
                        Block block = state.getBlock();
                        states[index] = state;
                        this.lightWords[index] = BlockStateTable.shapeOf(block) | this.light[index] & 0xFF;
                        if (BlockStateTable.hasSpecialLight(block)) {
                            this.addSpecialLight(index);
                        }
                    }
                }
            }
        }
    }

    private void addSpecialLight(int index) {
        if (this.specialLightCount == this.specialLight.length) {
            this.specialLight = Arrays.copyOf(this.specialLight, this.specialLightCount * 2);
        }
        this.specialLight[this.specialLightCount++] = index;
    }

    // Stairs, slabs and the like show the light around them, which is only known once the whole box is unpacked
    private void settleSpecialLight() {
        BlockPos.Mutable pos = new BlockPos.Mutable();

        for (int i = 0; i < this.specialLightCount; i++) {
            int index = this.specialLight[i];
            int x = this.boxX + index % BOX_LENGTH;
            int z = this.boxZ + index / BOX_LENGTH % BOX_LENGTH;
            int y = this.boxY + index / (BOX_LENGTH * BOX_LENGTH);

            Block block = this.blockStates[index].getBlock();
            int emitted = block.getLightLevel();
            int packed = this.getLightColor(pos.set(x, y, z), 0);

            // The same steps as the light lookup of the block class: a slab that is dark takes the light below it
            if (packed == 0 && emitted == 0 && block instanceof net.minecraft.block.SlabBlock) {
                packed = this.getLightColor(pos.set(x, y - 1, z), this.getBlockState(x, y - 1, z).getBlock().getLightLevel());
            }

            this.lightWords[index] = this.lightWords[index] & ~0xFF | (packed >> 20 & 15) << 4 | packed >> 4 & 15;
        }
    }

    /^* The packed light and shape of a block of the section or of the two blocks around it. ^/
    public int getLightWord(int x, int y, int z) {
        return this.lightWords[((y - this.boxY) * BOX_LENGTH + (z - this.boxZ)) * BOX_LENGTH + (x - this.boxX)];
    }

    /^* Where a block of the section or of the two blocks around it sits in the unpacked arrays; x is the fast axis. ^/
    public int boxIndex(int x, int y, int z) {
        return ((y - this.boxY) * BOX_LENGTH + (z - this.boxZ)) * BOX_LENGTH + (x - this.boxX);
    }

    public BlockState stateAt(int boxIndex) {
        return this.blockStates[boxIndex];
    }

    /^*
     * True when all six neighbours of a block of the section are full cubes that hide what is behind them. Nothing
     * of a full cube in such a place can be seen.
     ^/
    public boolean isEnclosedAt(int boxIndex) {
        int[] words = this.lightWords;
        // the bit of a full opaque cube is the same in all six, so they can be tested together
        return org.embeddedt.embeddium.impl.model.light.data.LightDataAccess.unpackFO(words[boxIndex - 1] & words[boxIndex + 1]
                & words[boxIndex - BOX_LENGTH] & words[boxIndex + BOX_LENGTH]
                & words[boxIndex - BOX_LENGTH * BOX_LENGTH] & words[boxIndex + BOX_LENGTH * BOX_LENGTH]);
    }

    /^*
     * True when the liquid renderer would draw no face of a water or lava block of the section: the same liquid is
     * above it, and each of the other five neighbours is the same liquid or a full cube that hides what is behind it.
     * This is the test the liquid block makes per face, read from the unpacked arrays.
     ^/
    public boolean isLiquidEnclosedAt(int boxIndex) {
        BlockState[] states = this.blockStates;
        net.minecraft.block.material.Material material = states[boxIndex].getBlock().getMaterial();
        return states[boxIndex + BOX_LENGTH * BOX_LENGTH].getBlock().getMaterial() == material
                && this.hidesLiquid(boxIndex - BOX_LENGTH * BOX_LENGTH, material)
                && this.hidesLiquid(boxIndex - 1, material) && this.hidesLiquid(boxIndex + 1, material)
                && this.hidesLiquid(boxIndex - BOX_LENGTH, material) && this.hidesLiquid(boxIndex + BOX_LENGTH, material);
    }

    private boolean hidesLiquid(int boxIndex, net.minecraft.block.material.Material material) {
        return org.embeddedt.embeddium.impl.model.light.data.LightDataAccess.unpackFO(this.lightWords[boxIndex])
                || this.blockStates[boxIndex].getBlock().getMaterial() == material;
    }

    /^*
     * Unpacks the part of a section that lies inside the block state box. The offsets are those of the section,
     * counted from the corner of the slice.
     ^/
    private void unpackBlockStates(ClonedChunkSection section, BlockStateTable table, int offsetX, int offsetY, int offsetZ) {
        int boxEnd = BOX_OFFSET + BOX_LENGTH;
        int minX = Math.max(offsetX, BOX_OFFSET), maxX = Math.min(offsetX + 16, boxEnd);
        int minY = Math.max(offsetY, BOX_OFFSET), maxY = Math.min(offsetY + 16, boxEnd);
        int minZ = Math.max(offsetZ, BOX_OFFSET), maxZ = Math.min(offsetZ + 16, boxEnd);

        BlockState[] states = this.blockStates;
        BlockState[] tableStates = table.states;
        int[] shapes = table.shapes;
        byte[] special = table.special;
        int[] words = this.lightWords;
        char[] ids = section.getBlockStateIds();
        byte[] light = this.light;
        byte outsideWorld = (byte) (this.defaultSkyLight << 4);

        // number 0 is air, and so is every block of a section without blocks
        BlockState air = tableStates[0];
        if (air == null) {
            air = table.resolve(0);
        }
        int airShape = shapes[0];

        for (int y = minY; y < maxY; y++) {
            int worldY = this.baseY + y;
            for (int z = minZ; z < maxZ; z++) {
                int out = ((y - BOX_OFFSET) * BOX_LENGTH + (z - BOX_OFFSET)) * BOX_LENGTH + (minX - BOX_OFFSET);
                int end = out + (maxX - minX);

                if (worldY < 0 || worldY >= 256) {
                    Arrays.fill(light, out, end, outsideWorld);
                } else {
                    section.packLight(light, out, minX & 15, y & 15, z & 15, maxX - minX);
                }

                if (ids == null) {
                    Arrays.fill(states, out, end, air);
                    for (int i = out; i < end; i++) {
                        words[i] = airShape | light[i] & 0xFF;
                    }
                    continue;
                }

                int in = ClonedChunkSection.blockIndex(minX & 15, y & 15, z & 15);

                for (; out < end; out++) {
                    int id = ids[in++];
                    BlockState state = tableStates[id];
                    if (state == null) {
                        state = table.resolve(id);
                    }
                    states[out] = state;
                    // sky light in the high and block light in the low four bits, in the byte as in the word
                    words[out] = shapes[id] | light[out] & 0xFF;
                    if (special[id] != 0) {
                        this.addSpecialLight(out);
                    }
                }
            }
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
        int boxX = x - this.boxX;
        int boxY = y - this.boxY;
        int boxZ = z - this.boxZ;

        // one sign test covers both ends of all three axes
        if ((boxX | boxY | boxZ | (BOX_LENGTH - 1 - boxX) | (BOX_LENGTH - 1 - boxY) | (BOX_LENGTH - 1 - boxZ)) >= 0) {
            return this.blockStates[(boxY * BOX_LENGTH + boxZ) * BOX_LENGTH + boxX];
        }

        return this.getBlockStateOutsideBox(x, y, z);
    }

    /^* A block further from the section than the vanilla renderer looks: decoded from its cloned section. ^/
    private BlockState getBlockStateOutsideBox(int x, int y, int z) {
        if (!this.contains(x, y, z)) {
            return this.air;
        }

        int relX = x - this.baseX;
        int relY = y - this.baseY;
        int relZ = z - this.baseZ;

        return this.sections[getLocalSectionIndex(relX >> 4, relY >> 4, relZ >> 4)]
                .getBlockState(relX & 15, relY & 15, relZ & 15);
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

        int boxX = x - this.boxX;
        int boxY = y - this.boxY;
        int boxZ = z - this.boxZ;

        if ((boxX | boxY | boxZ | (BOX_LENGTH - 1 - boxX) | (BOX_LENGTH - 1 - boxY) | (BOX_LENGTH - 1 - boxZ)) >= 0) {
            int index = (boxY * BOX_LENGTH + boxZ) * BOX_LENGTH + boxX;

            if (!this.blockStates[index].getBlock().usesNeighborLight()) {
                int packed = this.light[index];
                return LegacyLightRules.packLightColor(packed >> 4 & 15, packed & 15, ambient);
            }
        } else if (!this.contains(x, y, z)) {
            return LegacyLightRules.packLightColor(this.defaultSkyLight, 0, ambient);
        }

        boolean neighbourLight = this.getBlockState(x, y, z).getBlock().usesNeighborLight();

        int sky = this.dark ? 0 : this.getBrightness(LightType.SKY, neighbourLight, x, y, z);
        int block = this.getBrightness(LightType.BLOCK, neighbourLight, x, y, z);

        return LegacyLightRules.packLightColor(sky, block, ambient);
    }

    private int getBrightness(LightType type, boolean neighbourLight, int x, int y, int z) {
        if (neighbourLight) {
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
