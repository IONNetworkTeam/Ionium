package org.taumc.celeritas.impl.render.terrain.compile;

import com.mojang.blaze3d.vertex.BufferBuilder;
import net.minecraft.world.World;
import org.embeddedt.embeddium.impl.common.util.MathUtil;
import org.embeddedt.embeddium.impl.model.quad.properties.ModelQuadFacing;
import org.embeddedt.embeddium.impl.render.chunk.RenderPassConfiguration;
import org.embeddedt.embeddium.impl.render.chunk.compile.ChunkBuildBuffers;
import org.embeddedt.embeddium.impl.render.chunk.compile.ChunkBuildContext;
import org.embeddedt.embeddium.impl.render.chunk.sprite.SpriteTransparencyLevel;
import org.embeddedt.embeddium.impl.render.chunk.terrain.material.Material;
import org.embeddedt.embeddium.impl.render.chunk.vertex.format.ChunkVertexEncoder;
import org.embeddedt.embeddium.impl.util.QuadUtil;
import org.taumc.celeritas.impl.render.terrain.CeleritasWorldRenderer;
import org.taumc.celeritas.impl.render.terrain.PrimitiveRenderPassConfigurationBuilder;
import org.taumc.celeritas.impl.render.terrain.SpriteTransparencyTracker;

import java.nio.IntBuffer;

public class PrimitiveChunkBuildContext extends ChunkBuildContext {
    public static final int NUM_PASSES = 2;

    public final World world;
    private final SpriteTransparencyTracker transparencyTracker;

    public final BufferBuilder tesselator;

    //? if >=1.8 {
    /*/^* The snapshot of the world this worker meshes from; one per worker, reused across tasks. ^/
    private final org.taumc.celeritas.impl.world.WorldSlice worldSlice;

    public org.taumc.celeritas.impl.world.WorldSlice getWorldSlice() {
        return this.worldSlice;
    }

    /^* Draws block models straight into the chunk buffers; see the fastBlockRenderer switch. ^/
    public final org.taumc.celeritas.impl.render.terrain.compile.pipeline.IoniumBlockRenderer blockRenderer =
            new org.taumc.celeritas.impl.render.terrain.compile.pipeline.IoniumBlockRenderer();

    /^* Draws water and lava straight into the chunk buffers, under the same switch. ^/
    public final org.taumc.celeritas.impl.render.terrain.compile.pipeline.IoniumFluidRenderer fluidRenderer =
            new org.taumc.celeritas.impl.render.terrain.compile.pipeline.IoniumFluidRenderer();

    private final it.unimi.dsi.fastutil.objects.Reference2IntOpenHashMap<net.minecraft.block.Block> layerMasks = new it.unimi.dsi.fastutil.objects.Reference2IntOpenHashMap<>();

    /^*
     * The layers a block draws in, one bit per layer in ordinal order. Forge asks the block once per layer for
     * every block of a section; the answer belongs to the block, so it is asked once per block type. The context
     * is made anew whenever the renderer reloads, which is what a change of the graphics settings does.
     ^/
    public int layerMask(net.minecraft.block.Block block) {
        int mask = this.layerMasks.getOrDefault(block, -1);
        if (mask == -1) {
            mask = 0;
            var layers = org.taumc.celeritas.impl.compat.ForgeCompat.LAYERS;
            for (int i = 0; i < layers.length; i++) {
                if (org.taumc.celeritas.impl.compat.ForgeCompat.canRenderInLayer(block, layers[i])) {
                    mask |= 1 << i;
                }
            }
            this.layerMasks.put(block, mask);
        }
        return mask;
    }

    public static final int INFO_LAYERS = 15, INFO_BLOCK_ENTITY = 16, INFO_MODEL = 32, INFO_OPAQUE = 64, INFO_AIR = 128, INFO_LIQUID = 256;

    private final it.unimi.dsi.fastutil.objects.Reference2IntOpenHashMap<net.minecraft.block.state.BlockState> stateInfos = new it.unimi.dsi.fastutil.objects.Reference2IntOpenHashMap<>();

    /^*
     * What the meshing loop wants to know about a block state, asked once per state instead of once per block: the
     * layers it draws in (INFO_LAYERS), whether it can have a block entity, which Forge decides per state, whether
     * it is drawn from a block model, whether it is a full cube that hides what is behind it, and whether it is air
     * or a vanilla liquid.
     ^/
    public int stateInfo(net.minecraft.block.state.BlockState state) {
        int info = this.stateInfos.getOrDefault(state, -1);
        if (info == -1) {
            net.minecraft.block.Block block = state.getBlock();
            info = this.layerMask(block);
            if (org.taumc.celeritas.impl.compat.ForgeCompat.hasBlockEntity(block, state)) {
                info |= INFO_BLOCK_ENTITY;
            }
            if (block.getRenderType() == 3) {
                info |= INFO_MODEL;
            }
            if (block.isOpaqueCube()) {
                info |= INFO_OPAQUE;
            }
            if (block == net.minecraft.block.Blocks.AIR) {
                info |= INFO_AIR;
            }
            // Water and lava as vanilla draws them; the fluids of Forge are block models
            if (block.getRenderType() == 1 && block instanceof net.minecraft.block.LiquidBlock) {
                info |= INFO_LIQUID;
            }
            // Mods can hand out states of their own that come and go; do not hold on to them forever
            if (this.stateInfos.size() >= 16384) {
                this.stateInfos.clear();
            }
            this.stateInfos.put(state, info);
        }
        return info;
    }
    *///?}

    public PrimitiveChunkBuildContext(World world, RenderPassConfiguration renderPassConfiguration) {
        super(renderPassConfiguration);
        this.world = world;
        this.transparencyTracker = CeleritasWorldRenderer.instance().getTransparencyTracker();
        //? if >=1.8 {
        //this.tesselator = new BufferBuilder(8192);
        //this.worldSlice = new org.taumc.celeritas.impl.world.WorldSlice(world);
        //?} else
        this.tesselator = BufferBuilder.INSTANCE;
    }

    private final ChunkVertexEncoder.Vertex[] vertices = ChunkVertexEncoder.Vertex.uninitializedQuad();

    private Material selectMaterial(Material material, SpriteTransparencyLevel transparencyLevel) {
        if (transparencyLevel == SpriteTransparencyLevel.OPAQUE && material == PrimitiveRenderPassConfigurationBuilder.CUTOUT_MIPPED_MATERIAL) {
            // Downgrade to solid
            return PrimitiveRenderPassConfigurationBuilder.SOLID_MATERIAL;
        } else if (material == PrimitiveRenderPassConfigurationBuilder.TRANSLUCENT_MATERIAL && transparencyLevel != SpriteTransparencyLevel.TRANSLUCENT) {
            // Downgrade to cutout
            return PrimitiveRenderPassConfigurationBuilder.CUTOUT_MIPPED_MATERIAL;
        }
        return material;
    }

    private static final int[] NORMAL_WINDING = new int[] {0, 1, 2, 3};
    private static final int[] BACKFACE_WINDING = new int[] {3, 2, 1, 0};

    public void copyRawBuffer(IntBuffer rawBuffer, int vertexCount, ChunkBuildBuffers buffers, Material material) {
        if (vertexCount == 0) {
            return;
        }

        // Require
        if ((vertexCount & 0x3) != 0) {
            throw new IllegalStateException();
        }

        var celeritasVertices = this.vertices;

        int numQuads = vertexCount / 4;
        outputQuads(rawBuffer, celeritasVertices, numQuads, buffers, material, NORMAL_WINDING);
        //? if <1.7 {
        if (material.pass == PrimitiveRenderPassConfigurationBuilder.TRANSLUCENT_PASS) {
            // We need to emulate backface culling as the legacy renderer relies on it. Write the same quads again
            // in reverse winding order.
            outputQuads(rawBuffer, celeritasVertices, numQuads, buffers, material, BACKFACE_WINDING);
        }
        //?}
    }

    private void outputQuads(IntBuffer rawBuffer, ChunkVertexEncoder.Vertex[] celeritasVertices, int numQuads, ChunkBuildBuffers buffers, Material material, int[] winding) {
        int ptr = 0;
        var tracker = this.transparencyTracker;
        //? if >=1.8 {
        /*// The animated sprites a section shows are kept with it, so only those in view are animated.
        var animated = ((org.taumc.celeritas.impl.render.texture.AnimatedSprites.Atlas) net.minecraft.client.Minecraft.getInstance().getBlocksAtlas()).celeritas$getAnimatedSprites();
        boolean findSprites = !animated.isEmpty();
        @SuppressWarnings("unchecked")
        var animatedSprites = (java.util.Collection<Object>) ((org.embeddedt.embeddium.impl.render.chunk.data.MinecraftBuiltRenderSectionData<Object, ?>) buffers.getSectionContextBundle()).animatedSprites;
        *///?}
        for (int quadIdx = 0; quadIdx < numQuads; quadIdx++) {
            float uSum = 0, vSum = 0;
            for (int vIdx = 0; vIdx < 4; vIdx++) {
                var vertex = celeritasVertices[winding[vIdx]];
                vertex.x = Float.intBitsToFloat(rawBuffer.get(ptr++));
                vertex.y = Float.intBitsToFloat(rawBuffer.get(ptr++));
                vertex.z = Float.intBitsToFloat(rawBuffer.get(ptr++));

                // In 1.8+, color comes before all UVs. In 1.7-, texture UV comes before color.
                //? if >=1.8
                //vertex.color = rawBuffer.get(ptr++);

                float u = Float.intBitsToFloat(rawBuffer.get(ptr++));
                float v = Float.intBitsToFloat(rawBuffer.get(ptr++));
                vertex.u = u;
                uSum += u;
                vertex.v = v;
                vSum += v;
                //? if <1.8 {
                vertex.color = rawBuffer.get(ptr++);
                vertex.vanillaNormal = rawBuffer.get(ptr++);
                //?}
                vertex.light = rawBuffer.get(ptr++);
            }
            int trueNormal = QuadUtil.calculateNormal(celeritasVertices);
            for (int vIdx = 0; vIdx < 4; vIdx++) {
                celeritasVertices[winding[vIdx]].trueNormal = trueNormal;
            }
            ModelQuadFacing facing = QuadUtil.findNormalFace(trueNormal);
            //? if >=1.8 {
            /*if (findSprites) {
                var sprite = animated.find(uSum * 0.25F, vSum * 0.25F);
                if (sprite != null) {
                    animatedSprites.add(sprite);
                }
            }
            *///?}
            // TODO implement render pass downgrading for 1.5+
            //? if <1.5 {
            // Pretend the atlas is 256x256 for the purposes of computing the sprite ID
            uSum /= 4;
            vSum /= 4;
            int spriteX = MathUtil.mojfloor(uSum * 256.0f);
            int spriteY = MathUtil.mojfloor(vSum * 256.0f);
            int spriteId = (spriteY / 16) * 16 + spriteX / 16;
            Material correctMaterial = selectMaterial(material, tracker.getTransparencyLevel(spriteId));
            //?} else
            //Material correctMaterial = material;
            buffers.get(correctMaterial).getVertexBuffer(facing).push(celeritasVertices, correctMaterial);
        }
    }

    @Override
    public void cleanup() {
        super.cleanup();
    }
}
