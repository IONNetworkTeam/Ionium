package org.taumc.celeritas.impl.render.terrain;

import it.unimi.dsi.fastutil.objects.ReferenceOpenHashSet;
import net.minecraft.block.Block;
import net.minecraft.util.math.BlockPos;
import net.minecraft.world.World;
import net.minecraft.world.chunk.WorldChunk;
import org.embeddedt.embeddium.impl.gl.device.CommandList;
import org.embeddedt.embeddium.impl.gl.device.RenderDevice;
import org.embeddedt.embeddium.impl.render.chunk.*;
import org.embeddedt.embeddium.impl.render.chunk.compile.ChunkBuildOutput;
import org.embeddedt.embeddium.impl.render.chunk.compile.tasks.ChunkBuilderTask;
import org.embeddedt.embeddium.impl.render.chunk.fog.FogService;
import org.embeddedt.embeddium.impl.render.chunk.data.BuiltRenderSectionData;
import org.embeddedt.embeddium.impl.render.chunk.occlusion.AsyncOcclusionMode;
import org.embeddedt.embeddium.impl.render.chunk.shader.ChunkShaderInterface;
import org.embeddedt.embeddium.impl.render.chunk.shader.ChunkShaderTextureSlot;
import org.embeddedt.embeddium.impl.render.chunk.vertex.format.ChunkVertexType;
import org.embeddedt.embeddium.impl.render.viewport.Viewport;
import org.embeddedt.embeddium.impl.util.position.SectionPos;
import org.jetbrains.annotations.Nullable;
import org.taumc.celeritas.impl.render.terrain.fog.GLStateManagerFogService;
import org.taumc.celeritas.impl.render.terrain.compile.PrimitiveBuiltRenderSectionData;
import org.taumc.celeritas.impl.render.terrain.compile.PrimitiveChunkBuildContext;
import org.taumc.celeritas.impl.render.terrain.compile.task.ChunkBuilderMeshingTask;
import org.taumc.celeritas.impl.world.cloned.ChunkRenderContext;
//? if >=1.8 {
/*import org.taumc.celeritas.impl.world.WorldSlice;
import org.taumc.celeritas.impl.world.cloned.ClonedChunkSectionCache;
*///?}

import java.util.Collection;

public class PrimitiveRenderSectionManager extends RenderSectionManager {
    private final World world;
    private final ReferenceOpenHashSet<RenderSection> sectionsWithSkyLight = new ReferenceOpenHashSet<>();
    //? if >=1.8
    //private final ClonedChunkSectionCache sectionCache;

    public PrimitiveRenderSectionManager(RenderPassConfiguration<?> configuration, World world, int renderDistance, CommandList commandList, int minSection, int maxSection, int requestedThreads) {
        super(configuration, () -> new PrimitiveChunkBuildContext(world, configuration), ChunkRenderer::new, renderDistance, commandList, minSection, maxSection, requestedThreads);
        this.world = world;
        //? if >=1.8
        //this.sectionCache = new ClonedChunkSectionCache(world);
    }

    public static PrimitiveRenderSectionManager create(ChunkVertexType vertexType, World world, int renderDistance, CommandList commandList) {
        // TODO support thread option
        //? if <1.8 {
        int idealThreadCount = -1;
        //?} else
        //int idealThreadCount = 0;
        //? if >=1.8 {
        /*int minSection = org.taumc.celeritas.api.ExtraSections.minSection(world);
        int maxSection = org.taumc.celeritas.api.ExtraSections.maxSection(world);
        *///?} else {
        int minSection = 0;
        //? if <1.2 {
        //int maxSection = 8;
        //?} else
        int maxSection = world.getHeight() / 16;
        //?}
        return new PrimitiveRenderSectionManager(PrimitiveRenderPassConfigurationBuilder.build(vertexType), world, renderDistance, commandList,
                minSection, maxSection,
                idealThreadCount);
    }

    @Override
    protected AsyncOcclusionMode getAsyncOcclusionMode() {
        return AsyncOcclusionMode.EVERYTHING;
    }

    @Override
    protected boolean shouldRespectUpdateTaskQueueSizeLimit() {
        return true;
    }

    @Override
    protected boolean useRasterOcclusionCulling() {
        return false;
    }

    @Override
    public FogService getFogService() {
        return GLStateManagerFogService.INSTANCE;
    }

    @Override
    protected boolean useFogOcclusion() {
        return true;
    }

    @Override
    protected boolean shouldUseOcclusionCulling(Viewport positionedViewport, boolean spectator) {
        final boolean useOcclusionCulling;
        var camBlockPos = positionedViewport.getBlockCoord();

        //? if <1.8 {
        var block = this.world.getBlock(camBlockPos.x(), camBlockPos.y(), camBlockPos.z());
        //?} else
        //var block = this.world.getBlockState(new net.minecraft.util.math.BlockPos(camBlockPos.x(), camBlockPos.y(), camBlockPos.z())).getBlock();

        //? if >=1.7 {
        //boolean opaque = block.isOpaqueCube();
        //?} else
        boolean opaque = Block.IS_OPAQUE[block];

        useOcclusionCulling = !spectator || !opaque;

        return useOcclusionCulling;
    }

    @Override
    protected boolean isSectionVisuallyEmpty(int x, int y, int z) {
        var chunk = this.world.getChunkAt(x, z);
        return chunk.isEmpty();
    }

    //? if >=1.8 {
    /*/^* Per block state id: 0 not looked at yet, 1 no block entity, 2 has one. Lives as long as this manager, which is made anew for every world. ^/
    private final byte[] blockEntityStates = new byte[1 << 16];

    private void populateTileEntities(WorldChunk chunk, int sectionY) {
        if (chunk.isEmpty()) {
            return;
        }
        var section = org.taumc.celeritas.api.ExtraSections.get(chunk, sectionY);

        if (section == null || section.isEmpty()) {
            return;
        }

        // This runs on the render thread for every section that is meshed, so it reads the raw state ids and
        // remembers per id whether the block has a block entity, instead of resolving 4096 block states.
        byte[] known = this.blockEntityStates;
        char[] ids = section.getBlockStates();
        int sectionBlockY = sectionY * 16;
        int chunkBlockX = chunk.chunkX * 16;
        int chunkBlockZ = chunk.chunkZ * 16;
        for (int i = 0; i < ids.length; i++) {
            int id = ids[i];
            if (id == 0) {
                continue;
            }
            byte hasBlockEntity = known[id];
            if (hasBlockEntity == 0) {
                var state = net.minecraft.block.Block.STATE_REGISTRY.get(id);
                hasBlockEntity = (byte) (state != null && state.getBlock().hasBlockEntity() ? 2 : 1);
                known[id] = hasBlockEntity;
            }
            if (hasBlockEntity == 2) {
                // the section stores its blocks as y, z, x
                var pos = new BlockPos(chunkBlockX + (i & 15), sectionBlockY + (i >> 8 & 15), chunkBlockZ + (i >> 4 & 15));
                chunk.getBlockEntity(pos, WorldChunk.BlockEntityCreationType.IMMEDIATE);
            }
        }
    }
    *///?}

    @Override
    protected @Nullable ChunkBuilderTask<ChunkBuildOutput> createRebuildTask(RenderSection render, int frame) {
        if (isSectionVisuallyEmpty(render.getChunkX(), render.getChunkY(), render.getChunkZ())) {
            return null;
        }

        SectionPos origin = new SectionPos(render.getChunkX(), render.getChunkY(), render.getChunkZ());

        //? if >=1.8 {
        /*// Chests and the like get their block entity created lazily, and creating one does not mark the section
        // dirty. Make them exist now, then drop any clone a neighbouring build took before they did.
        populateTileEntities(this.world.getChunkAt(render.getChunkX(), render.getChunkZ()), render.getChunkY());
        this.sectionCache.invalidate(origin.x(), origin.y(), origin.z());

        ChunkRenderContext context = WorldSlice.prepare(this.world, origin, this.sectionCache);

        if (context == null) {
            return null;
        }
        *///?} else
        ChunkRenderContext context = new ChunkRenderContext(origin);

        return new ChunkBuilderMeshingTask(render, context, frame, this.cameraPosition);
    }

    @Override
    protected boolean allowImportantRebuilds() {
        return false;
    }

    //? if >=1.8 {
    /*@Override
    protected org.embeddedt.embeddium.impl.render.chunk.lists.SectionTicker createSectionTicker() {
        if (!org.taumc.celeritas.impl.IoniumConfig.ANIMATE_VISIBLE_ONLY) {
            return null;
        }
        return new org.embeddedt.embeddium.impl.render.chunk.sprite.GenericSectionSpriteTicker<Object>(
                sprite -> ((org.taumc.celeritas.impl.render.texture.AnimatedSprites.Sprite) sprite).celeritas$markActive());
    }

    /^*
     * Runs for every rebuild request and whenever a section is added or removed, so a chunk that unloads and
     * comes back within the cache lifetime is cloned afresh instead of meshed from the old chunk.
     ^/
    @Override
    protected void invalidateCachedSectionData(RenderSection section) {
        super.invalidateCachedSectionData(section);
        this.sectionCache.invalidateWithBiomes(section.getChunkX(), section.getChunkY(), section.getChunkZ());
    }

    @Override
    public void updateChunks(boolean updateImmediately) {
        this.sectionCache.cleanup();
        super.updateChunks(updateImmediately);
    }
    *///?}

    @Override
    protected boolean updateSectionInfo(RenderSection render, @Nullable BuiltRenderSectionData info) {
        boolean changed = super.updateSectionInfo(render, info);

        if (changed) {
            if (!(info instanceof PrimitiveBuiltRenderSectionData data)) {
                this.sectionsWithSkyLight.remove(render);
            } else if (data.hasSkyLight) {
                this.sectionsWithSkyLight.add(render);
            }
        }

        return changed;
    }

    public Collection<RenderSection> getSectionsWithSkyLight() {
        return this.sectionsWithSkyLight;
    }

    private static class ChunkRenderer extends DefaultChunkRenderer {

        public ChunkRenderer(RenderDevice device, RenderPassConfiguration<?> renderPassConfiguration) {
            super(device, renderPassConfiguration, GLStateManagerFogService.INSTANCE);
        }

        @Override
        protected void configureShaderInterface(ChunkShaderInterface shader) {
            shader.setTextureSlot(ChunkShaderTextureSlot.BLOCK, 0);
            shader.setTextureSlot(ChunkShaderTextureSlot.LIGHT, 1);
        }
    }
}
