package org.taumc.celeritas.impl.render.terrain.compile.pipeline;

//? if >=1.8 {
/*import net.minecraft.block.LiquidBlock;
import net.minecraft.block.material.Material;
import net.minecraft.block.state.BlockState;
import net.minecraft.client.Minecraft;
import net.minecraft.client.render.texture.TextureAtlas;
import net.minecraft.client.render.texture.TextureAtlasSprite;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.Direction;
import net.minecraft.util.math.MathHelper;
import org.embeddedt.embeddium.impl.render.chunk.compile.ChunkBuildBuffers;
import org.embeddedt.embeddium.impl.render.chunk.compile.buffers.ChunkModelBuilder;
import org.embeddedt.embeddium.impl.render.chunk.vertex.format.ChunkVertexEncoder;
import org.embeddedt.embeddium.impl.util.QuadUtil;
import org.taumc.celeritas.impl.render.texture.AnimatedSprites;
import org.taumc.celeritas.impl.world.WorldSlice;

import java.util.Collection;

/^*
 * Draws water and lava straight into the chunk buffers, the way IoniumBlockRenderer does for block models. It makes
 * the faces the vanilla liquid renderer makes, with the same numbers: the height of each corner from the four blocks
 * around it, the still texture on a surface at rest and the flowing one turned into the direction of the flow, both
 * sides of every side face, and the light and tint as the liquid block gives them.
 *
 * Positions are computed in doubles and narrowed at the end, in the order the vanilla buffer builder does it, so
 * that the vertices come out the same to the last bit. -Dionium.debug.fluidVerify=true checks that against vanilla
 * for every liquid block (see MeshDebug).
 *
 * One instance per chunk build worker.
 ^/
public final class IoniumFluidRenderer {
    // How far a surface and the side faces are pulled in, so that they do not lie in the faces of the blocks around
    private static final float INSET = 0.001F;
    private static final float SHADE_BOTTOM = 0.5F, SHADE_NORTH_SOUTH = 0.8F, SHADE_WEST_EAST = 0.6F;

    private final ChunkVertexEncoder.Vertex[] vertices = ChunkVertexEncoder.Vertex.uninitializedQuad();
    private final BlockPos.Mutable cursor = new BlockPos.Mutable();
    private final TextureAtlasSprite waterStill, waterFlow, lavaStill, lavaFlow;

    private WorldSlice slice;
    private AnimatedSprites animated;
    private Collection<Object> sectionSprites;
    // What is added to a world position to get the position within the section, as the vanilla buffer has it
    private double shiftX, shiftY, shiftZ;

    // The block being drawn
    private ChunkModelBuilder builder;
    private org.embeddedt.embeddium.impl.render.chunk.terrain.material.Material material;

    // For the self check: vertices are written here, seven ints each as in the vanilla block format, and not drawn
    private int[] capture;
    private int captured;

    public IoniumFluidRenderer() {
        TextureAtlas atlas = Minecraft.getInstance().getBlocksAtlas();
        this.waterStill = atlas.getSprite("minecraft:blocks/water_still");
        this.waterFlow = atlas.getSprite("minecraft:blocks/water_flow");
        this.lavaStill = atlas.getSprite("minecraft:blocks/lava_still");
        this.lavaFlow = atlas.getSprite("minecraft:blocks/lava_flow");
    }

    public void prepare(WorldSlice slice, int minX, int minY, int minZ, AnimatedSprites animated, Collection<Object> sectionSprites) {
        this.slice = slice;
        this.animated = animated.isEmpty() ? null : animated;
        this.sectionSprites = sectionSprites;
        this.shiftX = -minX;
        this.shiftY = -minY;
        this.shiftZ = -minZ;
    }

    public void finish() {
        this.slice = null;
        this.sectionSprites = null;
        this.builder = null;
        this.material = null;
    }

    /^* Makes the next call of render write its vertices into the array; returns how many ints it wrote through captured(). ^/
    public void captureInto(int[] target) {
        this.capture = target;
        this.captured = 0;
    }

    public int captured() {
        return this.captured;
    }

    public void render(BlockState state, BlockPos pos, ChunkBuildBuffers buffers,
                       org.embeddedt.embeddium.impl.render.chunk.terrain.material.Material material) {
        WorldSlice slice = this.slice;
        LiquidBlock block = (LiquidBlock) state.getBlock();
        block.updateShape(slice, pos);

        int x = pos.getX(), y = pos.getY(), z = pos.getZ();
        BlockPos.Mutable cursor = this.cursor;

        boolean up = block.shouldRenderFace(slice, cursor.set(x, y + 1, z), Direction.UP);
        boolean down = block.shouldRenderFace(slice, cursor.set(x, y - 1, z), Direction.DOWN);
        boolean north = block.shouldRenderFace(slice, cursor.set(x, y, z - 1), Direction.NORTH);
        boolean south = block.shouldRenderFace(slice, cursor.set(x, y, z + 1), Direction.SOUTH);
        boolean west = block.shouldRenderFace(slice, cursor.set(x - 1, y, z), Direction.WEST);
        boolean east = block.shouldRenderFace(slice, cursor.set(x + 1, y, z), Direction.EAST);

        if (!up && !down && !north && !south && !west && !east) {
            return;
        }

        if (this.capture == null) {
            this.builder = buffers.get(material);
            this.material = material;
        }

        Material liquid = block.getMaterial();
        boolean lava = liquid == Material.LAVA;
        TextureAtlasSprite still = lava ? this.lavaStill : this.waterStill;
        TextureAtlasSprite flowing = lava ? this.lavaFlow : this.waterFlow;

        int tint = block.getColor(slice, pos);
        float red = (tint >> 16 & 0xFF) / 255.0F;
        float green = (tint >> 8 & 0xFF) / 255.0F;
        float blue = (tint & 0xFF) / 255.0F;

        // The corners in the order north west, south west, south east, north east
        float heightNW = this.cornerHeight(x, y, z, liquid);
        float heightSW = this.cornerHeight(x, y, z + 1, liquid);
        float heightSE = this.cornerHeight(x + 1, y, z + 1, liquid);
        float heightNE = this.cornerHeight(x + 1, y, z, liquid);

        double baseX = x, baseY = y, baseZ = z;

        if (up) {
            TextureAtlasSprite sprite = still;
            float angle = (float) LiquidBlock.getFlowAngle(slice, pos, liquid);
            if (angle > -999.0F) {
                sprite = flowing;
            }

            // The side faces below take the lowered corners too
            heightNW -= INSET;
            heightSW -= INSET;
            heightSE -= INSET;
            heightNE -= INSET;

            float u0, v0, u1, v1, u2, v2, u3, v3;
            if (angle < -999.0F) {
                u0 = sprite.getU(0.0);
                v0 = sprite.getV(0.0);
                u1 = u0;
                v1 = sprite.getV(16.0);
                u2 = sprite.getU(16.0);
                v2 = v1;
                u3 = u2;
                v3 = v0;
            } else {
                // A quarter of the texture around its middle, turned by the angle of the flow
                float sin = MathHelper.sin(angle) * 0.25F;
                float cos = MathHelper.cos(angle) * 0.25F;
                u0 = sprite.getU(8.0F + (-cos - sin) * 16.0F);
                v0 = sprite.getV(8.0F + (-cos + sin) * 16.0F);
                u1 = sprite.getU(8.0F + (-cos + sin) * 16.0F);
                v1 = sprite.getV(8.0F + (cos + sin) * 16.0F);
                u2 = sprite.getU(8.0F + (cos + sin) * 16.0F);
                v2 = sprite.getV(8.0F + (cos - sin) * 16.0F);
                u3 = sprite.getU(8.0F + (cos - sin) * 16.0F);
                v3 = sprite.getV(8.0F + (-cos - sin) * 16.0F);
            }

            int light = block.getLightColor(slice, pos);
            int color = color(red, green, blue);

            this.vertex(0, baseX + 0.0, baseY + heightNW, baseZ + 0.0, color, u0, v0, light);
            this.vertex(1, baseX + 0.0, baseY + heightSW, baseZ + 1.0, color, u1, v1, light);
            this.vertex(2, baseX + 1.0, baseY + heightSE, baseZ + 1.0, color, u2, v2, light);
            this.vertex(3, baseX + 1.0, baseY + heightNE, baseZ + 0.0, color, u3, v3, light);
            this.quad();

            // Seen from below as well when there is room above the liquid next to it
            if (block.isNeighboringGap(slice, cursor.set(x, y + 1, z))) {
                this.vertex(0, baseX + 0.0, baseY + heightNW, baseZ + 0.0, color, u0, v0, light);
                this.vertex(1, baseX + 1.0, baseY + heightNE, baseZ + 0.0, color, u3, v3, light);
                this.vertex(2, baseX + 1.0, baseY + heightSE, baseZ + 1.0, color, u2, v2, light);
                this.vertex(3, baseX + 0.0, baseY + heightSW, baseZ + 1.0, color, u1, v1, light);
                this.quad();
            }
        }

        if (down) {
            float minU = still.getUMin(), maxU = still.getUMax();
            float minV = still.getVMin(), maxV = still.getVMax();
            int light = block.getLightColor(slice, cursor.set(x, y - 1, z));
            int color = color(SHADE_BOTTOM, SHADE_BOTTOM, SHADE_BOTTOM);

            this.vertex(0, baseX, baseY, baseZ + 1.0, color, minU, maxV, light);
            this.vertex(1, baseX, baseY, baseZ, color, minU, minV, light);
            this.vertex(2, baseX + 1.0, baseY, baseZ, color, maxU, minV, light);
            this.vertex(3, baseX + 1.0, baseY, baseZ + 1.0, color, maxU, maxV, light);
            this.quad();
        }

        // Each side face runs from its first corner to its second, seen from outside, and is drawn from both sides
        if (north) {
            this.side(block, flowing, cursor.set(x, y, z - 1), baseY, heightNW, heightNE,
                    baseX, baseZ + INSET, baseX + 1.0, baseZ + INSET, SHADE_NORTH_SOUTH, red, green, blue);
        }
        if (south) {
            this.side(block, flowing, cursor.set(x, y, z + 1), baseY, heightSE, heightSW,
                    baseX + 1.0, baseZ + 1.0 - INSET, baseX, baseZ + 1.0 - INSET, SHADE_NORTH_SOUTH, red, green, blue);
        }
        if (west) {
            this.side(block, flowing, cursor.set(x - 1, y, z), baseY, heightSW, heightNW,
                    baseX + INSET, baseZ + 1.0, baseX + INSET, baseZ, SHADE_WEST_EAST, red, green, blue);
        }
        if (east) {
            this.side(block, flowing, cursor.set(x + 1, y, z), baseY, heightNE, heightSE,
                    baseX + 1.0 - INSET, baseZ, baseX + 1.0 - INSET, baseZ + 1.0, SHADE_WEST_EAST, red, green, blue);
        }
    }

    private void side(LiquidBlock block, TextureAtlasSprite sprite, BlockPos neighbor, double baseY, float height1, float height2,
                      double x1, double z1, double x2, double z2, float shade, float red, float green, float blue) {
        float u1 = sprite.getU(0.0);
        float u2 = sprite.getU(8.0);
        float top1 = sprite.getV((1.0F - height1) * 16.0F * 0.5F);
        float top2 = sprite.getV((1.0F - height2) * 16.0F * 0.5F);
        float bottom = sprite.getV(8.0);
        int light = block.getLightColor(this.slice, neighbor);
        int color = color(1.0F * shade * red, 1.0F * shade * green, 1.0F * shade * blue);

        this.vertex(0, x1, baseY + height1, z1, color, u1, top1, light);
        this.vertex(1, x2, baseY + height2, z2, color, u2, top2, light);
        this.vertex(2, x2, baseY + 0.0, z2, color, u2, bottom, light);
        this.vertex(3, x1, baseY + 0.0, z1, color, u1, bottom, light);
        this.quad();

        this.vertex(0, x1, baseY + 0.0, z1, color, u1, bottom, light);
        this.vertex(1, x2, baseY + 0.0, z2, color, u2, bottom, light);
        this.vertex(2, x2, baseY + height2, z2, color, u2, top2, light);
        this.vertex(3, x1, baseY + height1, z1, color, u1, top1, light);
        this.quad();
    }

    // How high the liquid stands at a corner of the block grid: the mean of what the four blocks around the corner
    // hold, with full and falling liquid counted ten times, and the full height as soon as one of them has the
    // liquid above it. Blocks that are not solid count as empty, solid ones not at all.
    private float cornerHeight(int x, int y, int z, Material liquid) {
        WorldSlice slice = this.slice;
        int weight = 0;
        float missing = 0.0F;

        for (int i = 0; i < 4; i++) {
            int blockX = x - (i & 1);
            int blockZ = z - (i >> 1 & 1);

            if (slice.getBlockState(blockX, y + 1, blockZ).getBlock().getMaterial() == liquid) {
                return 1.0F;
            }

            BlockState state = slice.getBlockState(blockX, y, blockZ);
            Material material = state.getBlock().getMaterial();

            if (material == liquid) {
                int level = state.get(LiquidBlock.LEVEL);
                if (level >= 8 || level == 0) {
                    missing += LiquidBlock.getHeightLoss(level) * 10.0F;
                    weight += 10;
                }
                missing += LiquidBlock.getHeightLoss(level);
                weight++;
            } else if (!material.isSolid()) {
                missing++;
                weight++;
            }
        }

        return 1.0F - missing / weight;
    }

    // Red in the low byte, full alpha; each channel cut off the way the vanilla buffer does it
    private static int color(float red, float green, float blue) {
        return 255 << 24 | ((int) (blue * 255.0F) & 255) << 16 | ((int) (green * 255.0F) & 255) << 8 | (int) (red * 255.0F) & 255;
    }

    private void vertex(int index, double x, double y, double z, int color, float u, float v, int light) {
        ChunkVertexEncoder.Vertex vertex = this.vertices[index];
        vertex.x = (float) (x + this.shiftX);
        vertex.y = (float) (y + this.shiftY);
        vertex.z = (float) (z + this.shiftZ);
        vertex.color = color;
        vertex.u = u;
        vertex.v = v;
        vertex.light = light;
    }

    private void quad() {
        ChunkVertexEncoder.Vertex[] vertices = this.vertices;

        if (this.capture != null) {
            for (ChunkVertexEncoder.Vertex vertex : vertices) {
                if (this.captured + 7 > this.capture.length) {
                    this.captured += 7;
                    continue;
                }
                this.capture[this.captured++] = Float.floatToRawIntBits(vertex.x);
                this.capture[this.captured++] = Float.floatToRawIntBits(vertex.y);
                this.capture[this.captured++] = Float.floatToRawIntBits(vertex.z);
                this.capture[this.captured++] = vertex.color;
                this.capture[this.captured++] = Float.floatToRawIntBits(vertex.u);
                this.capture[this.captured++] = Float.floatToRawIntBits(vertex.v);
                this.capture[this.captured++] = vertex.light;
            }
            return;
        }

        int normal = QuadUtil.calculateNormal(vertices);
        float uSum = 0.0F, vSum = 0.0F;
        for (ChunkVertexEncoder.Vertex vertex : vertices) {
            vertex.trueNormal = normal;
            uSum += vertex.u;
            vSum += vertex.v;
        }

        if (this.animated != null) {
            Object sprite = this.animated.find(uSum * 0.25F, vSum * 0.25F);
            if (sprite != null) {
                this.sectionSprites.add(sprite);
            }
        }

        this.builder.getVertexBuffer(QuadUtil.findNormalFace(normal)).push(vertices, this.material);
    }
}
*///?}
