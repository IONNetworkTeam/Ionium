package org.taumc.celeritas.impl.render.terrain.compile.task;

import it.unimi.dsi.fastutil.objects.Reference2ReferenceMap;
import net.minecraft.block.Block;
import net.minecraft.block.entity.BlockEntity;
import net.minecraft.client.render.block.entity.BlockEntityRenderDispatcher;
import net.minecraft.world.WorldRegion;
import net.minecraft.world.chunk.WorldChunk;
import org.embeddedt.embeddium.impl.render.chunk.RenderSection;
import org.embeddedt.embeddium.impl.render.chunk.compile.ChunkBuildBuffers;
import org.embeddedt.embeddium.impl.render.chunk.compile.ChunkBuildContext;
import org.embeddedt.embeddium.impl.render.chunk.compile.ChunkBuildOutput;
import org.embeddedt.embeddium.impl.render.chunk.compile.tasks.ChunkBuilderTask;
import org.embeddedt.embeddium.impl.render.chunk.data.BuiltRenderSectionData;
import org.embeddedt.embeddium.impl.render.chunk.data.BuiltSectionMeshParts;
import org.embeddedt.embeddium.impl.render.chunk.occlusion.GraphDirection;
import org.embeddedt.embeddium.impl.render.chunk.occlusion.VisibilityEncoding;
import org.embeddedt.embeddium.impl.render.chunk.terrain.TerrainRenderPass;
import org.embeddedt.embeddium.impl.util.task.CancellationToken;
import org.joml.Vector3d;
import org.joml.Vector3i;
import org.lwjgl.opengl.GL11C;
//? if >=1.8
//import org.taumc.celeritas.impl.compat.ForgeCompat;
import org.taumc.celeritas.impl.extensions.TessellatorExtension;
import org.taumc.celeritas.impl.render.terrain.compile.PrimitiveBuiltRenderSectionData;
import org.taumc.celeritas.impl.render.terrain.compile.PrimitiveChunkBuildContext;
import org.taumc.celeritas.impl.render.terrain.occlusion.ChunkOcclusionDataBuilder;
import org.taumc.celeritas.impl.render.util.Direction;
import org.taumc.celeritas.impl.world.cloned.ChunkRenderContext;
import org.taumc.celeritas.mixin.core.TessellatorAccessor;

import java.nio.IntBuffer;

public class ChunkBuilderMeshingTask extends ChunkBuilderTask<ChunkBuildOutput> {
    private final RenderSection render;
    private final int buildTime;
    private final Vector3d camera;
    private final ChunkRenderContext renderContext;

    public ChunkBuilderMeshingTask(RenderSection render, ChunkRenderContext context, int time, Vector3d camera) {
        this.render = render;
        this.buildTime = time;
        this.camera = camera;
        this.renderContext = context;
    }

    @Override
    public ChunkBuildOutput execute(ChunkBuildContext context, CancellationToken cancellationToken) {
        PrimitiveChunkBuildContext buildContext = (PrimitiveChunkBuildContext)context;
        var renderData = new PrimitiveBuiltRenderSectionData();
        ChunkOcclusionDataBuilder occluder = new ChunkOcclusionDataBuilder();

        ChunkBuildBuffers buffers = buildContext.buffers;
        buffers.init(renderData, this.render.getSectionIndex());

        int minX = this.render.getOriginX();
        int minY = this.render.getOriginY();
        int minZ = this.render.getOriginZ();

        int maxX = minX + 16;
        int maxY = minY + 16;
        int maxZ = minZ + 16;

        // Initialise with minX/minY/minZ so initial getBlockState crash context is correct

        //? if <1.8 {
        var world = buildContext.world;
        var chunk = world.getChunkAt(this.render.getChunkX(), this.render.getChunkZ());
        //?}
        var tesselator = buildContext.tesselator;

        //? if <1.8 {
        Vector3i blockPos = new Vector3i(minX, minY, minZ);
        var region = new WorldRegion(world, minX - 1, minY - 1, minZ - 1, maxX + 1, maxY + 1, maxZ + 1 /*? if >=1.7.10 {*//*, 1*//*?}*/);
        var renderBlocks = new net.minecraft.client.render.BlockRenderer(region);
        var extTesselator = (TessellatorExtension)tesselator;
        //? if <1.7
        TessellatorAccessor.celeritas$setTriangleMode(false);
        WorldChunk.hasSkyLight = false;
        //?} else {
        /*var blockPos = new net.minecraft.util.math.BlockPos.Mutable(minX, minY, minZ);
        // Everything below reads the snapshot taken on the render thread, never the live chunks
        var region = buildContext.getWorldSlice();
        region.copyData(this.renderContext);
        var renderBlocks = net.minecraft.client.Minecraft.getInstance().getBlockRenderDispatcher();
        // Block models are drawn by our own renderer. It lights the vanilla way, so it stands back when the Forge
        // light pipeline is asked for.
        var blockRenderer = buildContext.blockRenderer;
        boolean fastBlocks = org.taumc.celeritas.impl.render.terrain.compile.pipeline.MeshDebug.useFastBlocks(this.render)
                && (org.taumc.celeritas.impl.IoniumConfig.VANILLA_CHUNK_LIGHTING || !ForgeCompat.PRESENT);
        var materials = new org.embeddedt.embeddium.impl.render.chunk.terrain.material.Material[ForgeCompat.LAYERS.length];
        for (var layer : ForgeCompat.LAYERS) {
            materials[layer.ordinal()] = buffers.getRenderPassConfiguration().getMaterialForRenderType(layer);
        }
        net.minecraft.block.state.BlockState lastState = null;
        int lastInfo = 0;
        var currentLayer = ForgeCompat.LAYERS[0];
        ForgeCompat.setRenderLayer(currentLayer);
        long meshStart = org.taumc.celeritas.impl.render.terrain.compile.pipeline.MeshDebug.ENABLED ? System.nanoTime() : 0L;
        var fluidRenderer = buildContext.fluidRenderer;
        if (fastBlocks) {
            @SuppressWarnings("unchecked")
            var sectionSprites = (java.util.Collection<Object>) (java.util.Collection<?>) renderData.animatedSprites;
            var animatedSprites = ((org.taumc.celeritas.impl.render.texture.AnimatedSprites.Atlas) net.minecraft.client.Minecraft.getInstance().getBlocksAtlas()).celeritas$getAnimatedSprites();
            blockRenderer.prepare(region, minX, minY, minZ, animatedSprites, sectionSprites);
            fluidRenderer.prepare(region, minX, minY, minZ, animatedSprites, sectionSprites);
        }
        *///?}

        tesselator.offset(-this.render.getOriginX(), -this.render.getOriginY(), -this.render.getOriginZ());


        // Beta is insane and updates the matrix inside the tessellation logic
        try {
            for (int y = minY; y < maxY; y++) {
                if (cancellationToken.isCancelled()) {
                    return null;
                }

                for (int z = minZ; z < maxZ; z++) {
                    //? if >=1.8
                    //int boxIndex = region.boxIndex(minX, y, z);
                    for (int x = minX; x < maxX; x++) {
                        //? if <1.8
                        blockPos.set(x, y, z);

                        //? if <1.7 {
                        var blockId = chunk.getBlockAt(x & 15, y, z & 15);

                        if (blockId == 0) {
                            continue;
                        }

                        Block block = Block.BY_ID[blockId];
                        //?} else if <1.8 {
                        /*Block block = chunk.getBlockAt(x & 15, y, z & 15);

                        if (block == net.minecraft.block.Blocks.AIR) {
                            continue;
                        }
                        *///?} else {
                        /*// The loop itself is most of the work in a section under the ground, so it reads the unpacked
                        // arrays of the slice and touches a block no more than it has to
                        var blockState = region.stateAt(boxIndex++);
                        // Blocks of one kind come in runs, so the last answer is usually the one needed
                        if (blockState != lastState) {
                            lastState = blockState;
                            lastInfo = buildContext.stateInfo(blockState);
                        }
                        int info = lastInfo;
                        if ((info & PrimitiveChunkBuildContext.INFO_AIR) != 0) {
                            continue;
                        }
                        if ((info & PrimitiveChunkBuildContext.INFO_OPAQUE) != 0) {
                            occluder.markClosed(x, y, z);
                            // A full cube between six others cannot be seen
                            if (fastBlocks && (info & PrimitiveChunkBuildContext.INFO_BLOCK_ENTITY) == 0 && region.isEnclosedAt(boxIndex - 1)) {
                                continue;
                            }
                        }
                        // Most of the water of a sea has water on all sides and draws nothing either
                        if (fastBlocks && (info & PrimitiveChunkBuildContext.INFO_LIQUID) != 0 && region.isLiquidEnclosedAt(boxIndex - 1)) {
                            continue;
                        }
                        blockPos.set(x, y, z);
                        *///?}

                        //? if <1.2.5 {
                        //boolean hasBlockEntity = Block.HAS_BLOCK_ENTITY[blockId];
                        //?} else if <1.8 {
                        boolean hasBlockEntity = block.hasBlockEntity();
                        //?} else {
                        /*boolean hasBlockEntity = (info & PrimitiveChunkBuildContext.INFO_BLOCK_ENTITY) != 0;
                        *///?}

                        if (hasBlockEntity) {
                            //? if <1.8 {
                            BlockEntity tileEntity = chunk.getBlockEntityAt(x & 15, y, z & 15);
                            //?} else
                            //BlockEntity tileEntity = region.getBlockEntity(blockPos);
                            //? if <1.8 {
                            if (BlockEntityRenderDispatcher.INSTANCE.getRenderer(tileEntity) != null) {
                                renderData.globalBlockEntities.add(tileEntity);
                            }
                            //?} else {
                            /*// As in vanilla: a block entity is drawn while its section is in view, unless its renderer
                            // asks to be drawn always, which the beacon does for its beam
                            var blockEntityRenderer = BlockEntityRenderDispatcher.INSTANCE.getRenderer(tileEntity);
                            if (blockEntityRenderer != null) {
                                (blockEntityRenderer.shouldRenderOffScreen() ? renderData.globalBlockEntities : renderData.culledBlockEntities).add(tileEntity);
                            }
                            *///?}
                        }

                        //? if <1.8 {
                        var pass = block.getRenderLayer();
                        tesselator.start();
                        renderBlocks.tessellateBlock(block, x, y, z);
                        buildContext.copyRawBuffer(IntBuffer.wrap(extTesselator.celeritas$getRawBuffer()), extTesselator.celeritas$getVertexCount(), buffers, buffers.getRenderPassConfiguration().getMaterialForRenderType(pass));
                        extTesselator.celeritas$reset();
                        //?} else {
                        /*if (fastBlocks && hasBlockEntity && (info & PrimitiveChunkBuildContext.INFO_OPAQUE) != 0 && region.isEnclosedAt(boxIndex - 1)) {
                            continue;
                        }
                        // Forge lets a block draw into several layers and tells its model which one is being built
                        int layerMask = info & PrimitiveChunkBuildContext.INFO_LAYERS;
                        for (var pass : ForgeCompat.LAYERS) {
                            if ((layerMask & 1 << pass.ordinal()) == 0) {
                                continue;
                            }
                            // Most blocks in a row are in the same layer, and telling Forge is not free
                            if (pass != currentLayer) {
                                ForgeCompat.setRenderLayer(pass);
                                currentLayer = pass;
                            }
                            if (fastBlocks && (info & PrimitiveChunkBuildContext.INFO_MODEL) != 0) {
                                if (!org.taumc.celeritas.impl.render.terrain.compile.pipeline.MeshDebug.BLOCK_VERIFY) {
                                    blockRenderer.render(blockState, blockPos, buffers, materials[pass.ordinal()]);
                                    continue;
                                }
                                // Self check, as for liquids below
                                int[] scratch = org.taumc.celeritas.impl.render.terrain.compile.pipeline.MeshDebug.blockScratch();
                                blockRenderer.captureInto(scratch);
                                blockRenderer.render(blockState, blockPos, buffers, materials[pass.ordinal()]);
                                tesselator.begin(GL11C.GL_QUADS, com.mojang.blaze3d.vertex.DefaultVertexFormat.BLOCK);
                                renderBlocks.tessellate(blockState, blockPos, region, tesselator);
                                tesselator.end();
                                org.taumc.celeritas.impl.render.terrain.compile.pipeline.MeshDebug.compareBlock(scratch, blockRenderer.captured(),
                                        tesselator.getBuffer().asIntBuffer(), tesselator.getVertexCount(), String.valueOf(blockState),
                                        blockPos.getX(), blockPos.getY(), blockPos.getZ());
                                blockRenderer.captureInto(null);
                                buildContext.copyRawBuffer(tesselator.getBuffer().asIntBuffer(), tesselator.getVertexCount(), buffers, materials[pass.ordinal()]);
                                tesselator.clear();
                                continue;
                            }
                            if (fastBlocks && (info & PrimitiveChunkBuildContext.INFO_LIQUID) != 0) {
                                if (!org.taumc.celeritas.impl.render.terrain.compile.pipeline.MeshDebug.FLUID_VERIFY) {
                                    fluidRenderer.render(blockState, blockPos, buffers, materials[pass.ordinal()]);
                                    continue;
                                }
                                // Self check: our vertices are only recorded, vanilla draws, and the two are compared
                                fluidRenderer.captureInto(org.taumc.celeritas.impl.render.terrain.compile.pipeline.MeshDebug.fluidScratch());
                                fluidRenderer.render(blockState, blockPos, buffers, materials[pass.ordinal()]);
                                tesselator.begin(GL11C.GL_QUADS, com.mojang.blaze3d.vertex.DefaultVertexFormat.BLOCK);
                                renderBlocks.tessellate(blockState, blockPos, region, tesselator);
                                tesselator.end();
                                org.taumc.celeritas.impl.render.terrain.compile.pipeline.MeshDebug.compareFluid(
                                        org.taumc.celeritas.impl.render.terrain.compile.pipeline.MeshDebug.fluidScratch(), fluidRenderer.captured(),
                                        tesselator.getBuffer().asIntBuffer(), tesselator.getVertexCount(), blockPos.getX(), blockPos.getY(), blockPos.getZ());
                                fluidRenderer.captureInto(null);
                                buildContext.copyRawBuffer(tesselator.getBuffer().asIntBuffer(), tesselator.getVertexCount(), buffers, materials[pass.ordinal()]);
                                tesselator.clear();
                                continue;
                            }
                            tesselator.begin(GL11C.GL_QUADS, com.mojang.blaze3d.vertex.DefaultVertexFormat.BLOCK);
                            renderBlocks.tessellate(blockState, blockPos, region, tesselator);
                            tesselator.end();
                            buildContext.copyRawBuffer(tesselator.getBuffer().asIntBuffer(), tesselator.getVertexCount(), buffers, materials[pass.ordinal()]);
                            tesselator.clear();
                        }
                        *///?}

                        //? if <1.7 {
                        boolean opaque = Block.IS_OPAQUE[blockId];
                        //?} else if <1.8
                        //boolean opaque = block.isOpaqueCube();

                        //? if <1.8 {
                        if (opaque) {
                            occluder.markClosed(blockPos);
                        }
                        //?}
                    }
                }
            }
        } finally {
            //? if >=1.8 {
            /*ForgeCompat.setRenderLayer(null);
            blockRenderer.finish();
            fluidRenderer.captureInto(null);
            fluidRenderer.finish();
            blockRenderer.captureInto(null);
            region.reset();
            if (org.taumc.celeritas.impl.render.terrain.compile.pipeline.MeshDebug.ENABLED) {
                org.taumc.celeritas.impl.render.terrain.compile.pipeline.MeshDebug.record(fastBlocks, System.nanoTime() - meshStart);
            }
            *///?}
            tesselator.offset(0, 0, 0);
            //? if <1.7
            TessellatorAccessor.celeritas$setTriangleMode(true);
        }


        Reference2ReferenceMap<TerrainRenderPass, BuiltSectionMeshParts> meshes = BuiltSectionMeshParts.groupFromBuildBuffers(buffers, (float) (camera.x - minX), (float) (camera.y - minY), (float) (camera.z - minZ));

        if (!meshes.isEmpty()) {
            renderData.hasBlockGeometry = true;
        }

        //? if <1.8
        renderData.hasSkyLight = WorldChunk.hasSkyLight;

        encodeVisibilityData(occluder, renderData);

        return new ChunkBuildOutput(this.render, renderData, meshes, this.buildTime);
    }

    private static final Direction[] FACINGS = new Direction[GraphDirection.COUNT];

    static {
        FACINGS[GraphDirection.UP] = Direction.UP;
        FACINGS[GraphDirection.DOWN] = Direction.DOWN;
        FACINGS[GraphDirection.WEST] = Direction.WEST;
        FACINGS[GraphDirection.EAST] = Direction.EAST;
        FACINGS[GraphDirection.NORTH] = Direction.NORTH;
        FACINGS[GraphDirection.SOUTH] = Direction.SOUTH;
    }

    private static void encodeVisibilityData(ChunkOcclusionDataBuilder occluder, BuiltRenderSectionData renderData) {
        var data = occluder.build();
        renderData.visibilityData = VisibilityEncoding.encode((from, to) -> data.isVisibleThrough(FACINGS[from], FACINGS[to]));
    }

}
