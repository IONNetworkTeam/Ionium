package org.taumc.celeritas.impl.render.terrain.compile.pipeline;

//? if >=1.8 {
/*import com.mojang.blaze3d.platform.TextureUtil;
import net.minecraft.block.Block;
import net.minecraft.block.state.BlockState;
import net.minecraft.client.Minecraft;
import net.minecraft.client.render.GameRenderer;
import net.minecraft.client.render.block.BlockRenderDispatcher;
import net.minecraft.client.resource.model.BakedModel;
import net.minecraft.client.resource.model.BakedQuad;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.Direction;
import net.minecraft.util.math.MathHelper;
import org.embeddedt.embeddium.impl.model.light.DiffuseProvider;
import org.embeddedt.embeddium.impl.model.light.LightPipeline;
import org.embeddedt.embeddium.impl.model.light.data.LightDataAccess;
import org.embeddedt.embeddium.impl.model.light.data.QuadLightData;
import org.embeddedt.embeddium.impl.model.light.smooth.SmoothLightPipeline;
import org.embeddedt.embeddium.impl.model.quad.BakedQuadView;
import org.embeddedt.embeddium.impl.model.quad.properties.ModelQuadFacing;
import org.embeddedt.embeddium.impl.model.quad.properties.ModelQuadFlags;
import org.embeddedt.embeddium.impl.render.chunk.compile.ChunkBuildBuffers;
import org.embeddedt.embeddium.impl.render.chunk.compile.buffers.ChunkModelBuilder;
import org.embeddedt.embeddium.impl.render.chunk.terrain.material.Material;
import org.embeddedt.embeddium.impl.render.chunk.vertex.format.ChunkVertexEncoder;
import org.taumc.celeritas.impl.render.texture.AnimatedSprites;
import org.taumc.celeritas.impl.world.WorldSlice;

import java.util.Collection;
import java.util.List;

/^*
 * Draws the model of a block straight into the chunk buffers (switch fastBlockRenderer). The vanilla way is to have
 * the block model renderer fill a vanilla vertex buffer, which is then read back and written again in the chunk
 * format, with the normal and the animated sprite of every quad worked out anew for every block. Here the baked
 * quads are read in place and what belongs to a quad is kept on the quad.
 *
 * It follows the vanilla block model renderer step for step: block bounds, face culling, random offset, tint and
 * the shade that 1.8 keeps in the vertex colours. The light comes from the shared light pipeline in its legacy
 * mode and from a cache of the light of the section, and follows the rules of the 1.8 renderer.
 *
 * One instance per chunk build worker.
 ^/
public final class IoniumBlockRenderer {
    private static final Direction[] DIRECTIONS = Direction.values();
    private static final ModelQuadFacing[] FACINGS = new ModelQuadFacing[6];

    static {
        FACINGS[Direction.DOWN.getId()] = ModelQuadFacing.NEG_Y;
        FACINGS[Direction.UP.getId()] = ModelQuadFacing.POS_Y;
        FACINGS[Direction.NORTH.getId()] = ModelQuadFacing.NEG_Z;
        FACINGS[Direction.SOUTH.getId()] = ModelQuadFacing.POS_Z;
        FACINGS[Direction.WEST.getId()] = ModelQuadFacing.NEG_X;
        FACINGS[Direction.EAST.getId()] = ModelQuadFacing.POS_X;
    }

    public static ModelQuadFacing facing(Direction direction) {
        return FACINGS[direction.getId()];
    }

    private final SliceLightCache lightCache = new SliceLightCache();
    private final LightPipeline smoothLighter;
    private final QuadLightData light = new QuadLightData();
    private final ChunkVertexEncoder.Vertex[] vertices = ChunkVertexEncoder.Vertex.uninitializedQuad();
    private final BlockPos.Mutable neighbor = new BlockPos.Mutable();
    private final BlockRenderDispatcher dispatcher = Minecraft.getInstance().getBlockRenderDispatcher();

    private WorldSlice slice;
    private AnimatedSprites animated;
    private Collection<Object> sectionSprites;

    // The buffers of the material drawn into last; most blocks in a row go to the same one
    private Material builderMaterial;
    private ChunkModelBuilder builder;

    private int[] capture;
    private int captured;

    // The block being drawn
    private Block block;
    private BlockPos pos;
    private boolean smooth;
    private float offsetX, offsetY, offsetZ;
    private int tintIndex;
    private float tintRed, tintGreen, tintBlue;

    public IoniumBlockRenderer() {
        // No shade from the pipeline: 1.8 bakes the shade of a face into the vertex colours of its quads. The
        // pipeline runs in its legacy mode, which lights a face the way the 1.8 renderer does.
        this.smoothLighter = new SmoothLightPipeline(this.lightCache, DiffuseProvider.NONE, false, true);
    }

    /^* Before the first block of a section. The sprites are the animated ones the section turns out to show. ^/
    public void prepare(WorldSlice slice, int minX, int minY, int minZ, AnimatedSprites animated, Collection<Object> sectionSprites) {
        this.slice = slice;
        this.animated = animated.isEmpty() ? null : animated;
        this.sectionSprites = sectionSprites;
        this.builderMaterial = null;
        this.builder = null;
        this.lightCache.reset(slice);
        this.smoothLighter.reset();
    }

    public void finish() {
        this.slice = null;
        this.sectionSprites = null;
        this.builderMaterial = null;
        this.builder = null;
        this.block = null;
        this.pos = null;
    }

    /^*
     * Draws the block into the buffers of the material. A quad that is not in the vanilla layout is left out; the
     * vanilla renderer, which copies the ints of a quad as they are, would draw garbage for it.
     ^/
    public void render(BlockState state, BlockPos pos, ChunkBuildBuffers buffers, Material material) {
        WorldSlice slice = this.slice;
        Block block = state.getBlock();
        BakedModel model = this.dispatcher.getModel(state, slice, pos);

        try {
            block.updateShape(slice, pos);
        } catch (RuntimeException e) {
            // A door asks the blocks above and below it for their metadata, which a block a mod only shows, and
            // which has no number, may not have. The shape only decides which faces are hidden, so go on without it.
        }

        this.block = block;
        this.pos = pos;
        this.tintIndex = Integer.MIN_VALUE;
        this.smooth = Minecraft.isAmbientOcclusionEnabled() && block.getLightLevel() == 0 && model.useAmbientOcclusion();
        this.setOffset(block, pos);

        if (this.capture == null && material != this.builderMaterial) {
            this.builder = buffers.get(material);
            this.builderMaterial = material;
        }
        ChunkModelBuilder builder = this.builder;

        for (Direction direction : DIRECTIONS) {
            List<BakedQuad> quads = model.getQuads(direction);
            if (!quads.isEmpty()) {
                this.neighbor.set(pos.getX() + direction.getOffsetX(), pos.getY() + direction.getOffsetY(), pos.getZ() + direction.getOffsetZ());
                if (block.shouldRenderFace(slice, this.neighbor, direction)) {
                    this.renderQuads(quads, FACINGS[direction.getId()], builder, material);
                }
            }
        }

        List<BakedQuad> quads = model.getQuads();
        if (!quads.isEmpty()) {
            this.renderQuads(quads, ModelQuadFacing.UNASSIGNED, builder, material);
        }
    }

    // Plants and the like are moved a little by a number made from their position. Vanilla leaves the height out of
    // that number when smooth lighting is off, so the same is done here.
    private void setOffset(Block block, BlockPos pos) {
        // In doubles on world coordinates and narrowed after the section origin is taken off, as the vanilla
        // buffer does it, so that the result is the same to the last bit
        double x = pos.getX(), y = pos.getY(), z = pos.getZ();
        Block.OffsetType type = block.getOffsetType();
        if (type != Block.OffsetType.NONE) {
            long seed;
            if (this.smooth) {
                seed = MathHelper.hashCode(pos);
            } else {
                seed = pos.getX() * 3129871 ^ pos.getZ() * 116129781L;
                seed = seed * seed * 42317861L + seed * 11L;
            }
            x += ((float) (seed >> 16 & 15L) / 15.0F - 0.5) * 0.5;
            z += ((float) (seed >> 24 & 15L) / 15.0F - 0.5) * 0.5;
            if (type == Block.OffsetType.XYZ) {
                y += ((float) (seed >> 20 & 15L) / 15.0F - 1.0) * 0.2;
            }
        }
        this.offsetX = (float) (x + (double) -(pos.getX() & ~15));
        this.offsetY = (float) (y + (double) -(pos.getY() & ~15));
        this.offsetZ = (float) (z + (double) -(pos.getZ() & ~15));
    }

    private void setTint(int index) {
        if (index != this.tintIndex) {
            int color = this.block.getColor(this.slice, this.pos, index);
            if (GameRenderer.anaglyphEnabled) {
                color = TextureUtil.getAnaglyphColor(color);
            }
            this.tintRed = (color >> 16 & 0xFF) / 255.0F;
            this.tintGreen = (color >> 8 & 0xFF) / 255.0F;
            this.tintBlue = (color & 0xFF) / 255.0F;
            this.tintIndex = index;
        }
    }

    /^* For the self check: the next blocks are written into the array, seven ints per vertex as in the vanilla block format, and not drawn. ^/
    public void captureInto(int[] target) {
        this.capture = target;
        this.captured = 0;
    }

    /^* How many ints the blocks since captureInto came to; more than the array holds when it was too small. ^/
    public int captured() {
        return this.captured;
    }

    private void record(ChunkVertexEncoder.Vertex[] quad) {
        for (ChunkVertexEncoder.Vertex vertex : quad) {
            if (this.captured + 7 <= this.capture.length) {
                this.capture[this.captured] = Float.floatToRawIntBits(vertex.x);
                this.capture[this.captured + 1] = Float.floatToRawIntBits(vertex.y);
                this.capture[this.captured + 2] = Float.floatToRawIntBits(vertex.z);
                this.capture[this.captured + 3] = vertex.color;
                this.capture[this.captured + 4] = Float.floatToRawIntBits(vertex.u);
                this.capture[this.captured + 5] = Float.floatToRawIntBits(vertex.v);
                this.capture[this.captured + 6] = vertex.light;
            }
            this.captured += 7;
        }
    }

    // Without smooth lighting a quad has one light for all four corners: that of the block its face looks at when
    // it lies on the surface of the block, that of its own block when it lies inside.
    private void flatLight(BakedQuadView quad, ModelQuadFacing cullFace, int[] out) {
        SliceLightCache cache = this.lightCache;
        int x = this.pos.getX(), y = this.pos.getY(), z = this.pos.getZ();
        int word;
        if (cullFace != ModelQuadFacing.UNASSIGNED) {
            word = cache.get(x, y, z, cullFace);
        } else {
            int flags = quad.getFlags();
            if ((flags & ModelQuadFlags.IS_ALIGNED) != 0
                    || (flags & ModelQuadFlags.IS_PARALLEL) != 0 && LightDataAccess.unpackFC(cache.get(x, y, z))) {
                word = cache.get(x, y, z, quad.getLightFace());
            } else {
                word = cache.get(x, y, z);
            }
        }
        int lightmap = LightDataAccess.getLightmap(word);
        out[0] = lightmap;
        out[1] = lightmap;
        out[2] = lightmap;
        out[3] = lightmap;
    }

    private void renderQuads(List<BakedQuad> quads, ModelQuadFacing cullFace, ChunkModelBuilder builder, Material material) {
        ChunkVertexEncoder.Vertex[] out = this.vertices;
        QuadLightData light = this.light;
        boolean smooth = this.smooth;
        BlockPos pos = this.pos;
        float offsetX = this.offsetX, offsetY = this.offsetY, offsetZ = this.offsetZ;

        for (int q = 0, size = quads.size(); q < size; q++) {
            BakedQuad quad = quads.get(q);
            BakedQuadView view = (BakedQuadView) (Object) quad;
            int[] data = ((IoniumQuad) quad).ionium$vertices();
            if (data == null || data.length != 28) {
                continue;
            }

            if (smooth) {
                this.smoothLighter.calculate(view, pos.getX(), pos.getY(), pos.getZ(), light, cullFace, view.getLightFace(), false, false);
            } else {
                this.flatLight(view, cullFace, light.lm);
            }

            boolean tinted = quad.hasTint();
            if (tinted) {
                this.setTint(quad.getTintIndex());
            }

            int normal = view.getComputedFaceNormal();
            float uSum = 0.0F, vSum = 0.0F;

            for (int i = 0; i < 4; i++) {
                int at = i * 7;
                ChunkVertexEncoder.Vertex vertex = out[i];
                vertex.x = offsetX + Float.intBitsToFloat(data[at]);
                vertex.y = offsetY + Float.intBitsToFloat(data[at + 1]);
                vertex.z = offsetZ + Float.intBitsToFloat(data[at + 2]);

                // Red is the low byte. With smooth lighting vanilla scales the colour by the brightness of the
                // corner, and by the tint; without it only by the tint. Each channel is cut off, not rounded.
                int color = data[at + 3];
                if (smooth) {
                    float brightness = light.br[i];
                    float red = brightness, green = brightness, blue = brightness;
                    if (tinted) {
                        red = brightness * this.tintRed;
                        green = brightness * this.tintGreen;
                        blue = brightness * this.tintBlue;
                    }
                    color = color & 0xFF000000 | (int) ((color >> 16 & 0xFF) * blue) << 16 | (int) ((color >> 8 & 0xFF) * green) << 8
                            | (int) ((color & 0xFF) * red);
                } else if (tinted) {
                    color = color & 0xFF000000 | (int) ((color >> 16 & 0xFF) * this.tintBlue) << 16
                            | (int) ((color >> 8 & 0xFF) * this.tintGreen) << 8 | (int) ((color & 0xFF) * this.tintRed);
                }
                vertex.color = color;

                float u = Float.intBitsToFloat(data[at + 4]);
                float v = Float.intBitsToFloat(data[at + 5]);
                vertex.u = u;
                vertex.v = v;
                uSum += u;
                vSum += v;

                vertex.light = light.lm[i];
                vertex.trueNormal = normal;
            }

            if (this.capture != null) {
                this.record(out);
                continue;
            }

            AnimatedSprites animated = this.animated;
            if (animated != null) {
                IoniumQuad cached = (IoniumQuad) quad;
                Object sprite;
                if (cached.ionium$knowsAnimatedSprite(animated)) {
                    sprite = cached.ionium$animatedSprite(animated);
                } else {
                    sprite = animated.find(uSum * 0.25F, vSum * 0.25F);
                    cached.ionium$setAnimatedSprite(animated, sprite);
                }
                if (sprite != null) {
                    this.sectionSprites.add(sprite);
                }
            }

            builder.getVertexBuffer(view.getNormalFace()).push(out, material);
        }
    }
}
*///?}
