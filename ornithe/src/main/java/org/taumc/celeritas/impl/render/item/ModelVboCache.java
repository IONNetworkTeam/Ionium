package org.taumc.celeritas.impl.render.item;

//? if >=1.8 {
/*import com.mojang.blaze3d.platform.GLX;
import com.mojang.blaze3d.platform.GlStateManager;
import com.mojang.blaze3d.vertex.BufferBuilder;
import com.mojang.blaze3d.vertex.Tessellator;
import com.mojang.blaze3d.vertex.VertexFormat;
import com.mojang.blaze3d.vertex.VertexFormatElement;
import net.minecraft.client.resource.model.BakedModel;
import net.minecraft.client.resource.model.BakedQuad;
import net.minecraft.util.math.Direction;
import org.lwjgl.opengl.GL11;
import org.lwjgl.opengl.GL;
import org.lwjgl.opengl.GL15;
import org.lwjgl.opengl.GL30;
import org.lwjgl.system.MemoryUtil;
import org.taumc.celeritas.impl.render.entity.batch.EntityModelBatcher;

import java.nio.ByteBuffer;
import java.util.Arrays;
import java.util.IdentityHashMap;
import java.util.List;
import java.util.Map;

/^*
 * Keeps the vertices of baked models that are drawn through the tessellator in vertex buffers on the GPU, instead of
 * rebuilding and streaming them from client memory every frame.
 *
 * Vanilla draws item models (held items, armor stands, dropped items, item frames, GUI slots, and twice more for the
 * enchantment glint) and the block models entities carry (item frame frames, minecart blocks, primed TNT, enderman
 * blocks) by copying every quad into the tessellator and drawing it from client memory, block models even with one
 * draw call per quad. A sword is a few hundred quads, so a server lobby or a fight with a few dozen players streams
 * megabytes per frame through the driver, which was most of the frame time of crowded scenes.
 *
 * Callers describe everything the vertices depend on besides the model in a 64-bit variant key (draw colour, tint
 * colours, brightness). The first draw of a variant runs the vanilla code unchanged; the second one runs it too, but
 * the tessellator flushes are collected instead of drawn, uploaded into one vertex buffer and drawn from there; every
 * later draw only binds that buffer. Nothing in the vertex data is computed here, so Forge model formats, coloured
 * quads and mods that change the quads produce exactly the vertices vanilla would draw.
 *
 * Models whose quad lists are rebuilt between draws (models generated per stack or per frame) are never cached,
 * neither are vertex formats with attributes the fixed-function upload does not know.
 ^/
public final class ModelVboCache {
    /^* Item models: {@code ItemRenderer.render(model, color, stack)}. ^/
    public static final ModelVboCache ITEMS = new ModelVboCache();
    /^* Block models drawn with a brightness: {@code BlockModelRenderer.render(model, brightness, r, g, b)}. ^/
    public static final ModelVboCache BLOCKS = new ModelVboCache();

    /^* Model instances tracked before the cache is dropped; resource reloads replace every model. ^/
    private static final int MAX_MODELS = 4096;
    /^* Variants per model; dyed leather armor or potions could otherwise grow without bound. ^/
    private static final int MAX_VARIANTS = 32;
    private static final Direction[] DIRECTIONS = Direction.values();

    private final Map<BakedModel, Entry> models = new IdentityHashMap<>();

    /^* The variant the current draw collects, or null. ^/
    private Variant capture;
    private VertexFormat captureFormat;
    private int captureMode;
    private int captureVertices;
    private ByteBuffer captureBuffer;

    private ModelVboCache() {
    }

    /^* The cache entry of a model, or null when the model cannot be cached. Call once per draw, before {@link #begin}. ^/
    public Entry entry(BakedModel model) {
        this.capture = null;
        if (model == null) {
            return null;
        }
        Entry entry = this.models.get(model);
        if (entry == null) {
            if (this.models.size() >= MAX_MODELS) {
                this.clear();
            }
            entry = new Entry(model);
            this.models.put(model, entry);
        } else if (!entry.uncacheable && !entry.hasSameQuads(model)) {
            entry.uncacheable = true;
            entry.release();
        }
        // The model is about to be drawn: keep the animated textures it shows running.
        Object[] animated = entry.animatedSprites;
        for (int i = 0; i < animated.length; i++) {
            ((org.taumc.celeritas.impl.render.texture.AnimatedSprites.Sprite) animated[i]).celeritas$markActive();
        }
        return entry.uncacheable ? null : entry;
    }

    /^*
     * Starts a draw of a variant: draws it from its buffer and returns true when it is cached, otherwise returns false
     * and, from the second draw on, collects the vanilla tessellator flushes until {@link #finish}.
     ^/
    public boolean begin(Entry entry, long key) {
        Variant variant = entry.find(key);
        if (variant == null) {
            variant = entry.add(key);
            if (variant == null) {
                return false;
            }
        }
        if (variant.vbo != 0) {
            draw(variant);
            return true;
        }
        if (!variant.unsupported && ++variant.seen >= 2) {
            this.capture = variant;
            this.captureFormat = null;
            this.captureVertices = 0;
        }
        return false;
    }

    /^* Stands in for a Tessellator.end() call of a vanilla model draw. ^/
    public void end(Tessellator tessellator) {
        Variant variant = this.capture;
        BufferBuilder builder = tessellator.getBuilder();
        if (variant == null) {
            tessellator.end();
            return;
        }
        VertexFormat format = builder.getFormat();
        int mode = builder.getDrawMode();
        if (!isSupported(format) || (this.captureFormat != null && (this.captureFormat != format || this.captureMode != mode))) {
            // Stop caching this variant: draw what was collected so far, then this flush the vanilla way, in order.
            variant.unsupported = true;
            this.flushUncached();
            tessellator.end();
            return;
        }

        builder.end();
        int vertices = builder.getVertexCount();
        if (vertices > 0) {
            int stride = format.getVertexSize();
            int bytes = vertices * stride;
            int used = this.captureVertices * stride;
            if (this.captureBuffer == null || this.captureBuffer.capacity() < used + bytes) {
                ByteBuffer grown = MemoryUtil.memAlloc(Math.max(used + bytes, this.captureBuffer == null ? 1 << 16 : this.captureBuffer.capacity() * 2));
                if (this.captureBuffer != null) {
                    MemoryUtil.memCopy(MemoryUtil.memAddress(this.captureBuffer), MemoryUtil.memAddress(grown), used);
                    MemoryUtil.memFree(this.captureBuffer);
                }
                this.captureBuffer = grown;
            }
            ByteBuffer source = builder.getBuffer();
            MemoryUtil.memCopy(MemoryUtil.memAddress(source, 0), MemoryUtil.memAddress(this.captureBuffer) + used, bytes);
            this.captureVertices += vertices;
            this.captureFormat = format;
            this.captureMode = mode;
        }
        builder.clear();
    }

    /^* Ends a draw started with {@link #begin}: uploads and draws what was collected, if anything. ^/
    public void finish() {
        Variant variant = this.capture;
        this.capture = null;
        if (variant == null || variant.unsupported) {
            return;
        }
        if (this.captureVertices == 0 || this.captureFormat == null) {
            // Nothing to draw (a model without quads); remember that so it is not collected again.
            variant.unsupported = true;
            return;
        }
        ByteBuffer data = this.captureBuffer.duplicate();
        data.position(0);
        data.limit(this.captureVertices * this.captureFormat.getVertexSize());

        variant.vbo = GL15.glGenBuffers();
        variant.format = this.captureFormat;
        variant.drawMode = this.captureMode;
        variant.vertexCount = this.captureVertices;
        GL15.glBindBuffer(GL15.GL_ARRAY_BUFFER, variant.vbo);
        GL15.glBufferData(GL15.GL_ARRAY_BUFFER, data, GL15.GL_STATIC_DRAW);
        GL15.glBindBuffer(GL15.GL_ARRAY_BUFFER, 0);
        this.captureVertices = 0;

        draw(variant);
    }

    /^* A capture turned out to be uncacheable halfway: draw the quads collected so far from a temporary buffer. ^/
    private void flushUncached() {
        if (this.captureVertices > 0 && this.captureFormat != null) {
            Variant temporary = new Variant(0);
            temporary.format = this.captureFormat;
            temporary.drawMode = this.captureMode;
            temporary.vertexCount = this.captureVertices;
            ByteBuffer data = this.captureBuffer.duplicate();
            data.position(0);
            data.limit(this.captureVertices * this.captureFormat.getVertexSize());
            temporary.vbo = GL15.glGenBuffers();
            GL15.glBindBuffer(GL15.GL_ARRAY_BUFFER, temporary.vbo);
            GL15.glBufferData(GL15.GL_ARRAY_BUFFER, data, GL15.GL_STREAM_DRAW);
            draw(temporary);
            temporary.delete();
        }
        this.captureVertices = 0;
        this.capture = null;
    }

    /^* Drops every cached buffer, for example after a resource reload or when the cache fills up. ^/
    public void clear() {
        for (Entry entry : this.models.values()) {
            entry.release();
        }
        this.models.clear();
        this.capture = null;
    }

    private static boolean isSupported(VertexFormat format) {
        List<VertexFormatElement> elements = format.getElements();
        for (int i = 0; i < elements.size(); i++) {
            VertexFormatElement.Usage usage = elements.get(i).getUsage();
            if (usage != VertexFormatElement.Usage.POSITION && usage != VertexFormatElement.Usage.UV
                    && usage != VertexFormatElement.Usage.COLOR && usage != VertexFormatElement.Usage.NORMAL
                    && usage != VertexFormatElement.Usage.PADDING) {
                return false;
            }
        }
        return true;
    }

    /^* The vanilla vertex upload (BufferUploader), reading from the bound vertex buffer instead of client memory. ^/
    private static void draw(Variant variant) {
        if (EntityModelBatcher.SKIP_ITEMS) {
            return;
        }
        EntityModelBatcher.beforeImmediateDraw();
        VertexFormat format = variant.format;
        int stride = format.getVertexSize();
        List<VertexFormatElement> elements = format.getElements();

        if (vertexArrays == 0) {
            vertexArrays = GL.getCapabilities().OpenGL30 ? 1 : -1;
        }
        if (vertexArrays > 0) {
            // The array setup of a variant never changes, so it is kept in a vertex array object: a draw is then
            // three GL calls instead of the dozen that point every attribute at the buffer and switch it on and off.
            if (variant.vao != 0) {
                GL30.glBindVertexArray(variant.vao);
            } else {
                variant.vao = GL30.glGenVertexArrays();
                GL30.glBindVertexArray(variant.vao);
                GL15.glBindBuffer(GL15.GL_ARRAY_BUFFER, variant.vbo);
                for (int i = 0; i < elements.size(); i++) {
                    VertexFormatElement element = elements.get(i);
                    VertexFormatElement.Usage usage = element.getUsage();
                    int type = element.getType().getGlCode();
                    long offset = format.getOffset(i);
                    if (usage == VertexFormatElement.Usage.POSITION) {
                        GL11.glVertexPointer(element.getCount(), type, stride, offset);
                        GL11.glEnableClientState(GL11.GL_VERTEX_ARRAY);
                    } else if (usage == VertexFormatElement.Usage.UV) {
                        GLX.clientActiveTexture(GLX.GL_TEXTURE0 + element.getIndex());
                        GL11.glTexCoordPointer(element.getCount(), type, stride, offset);
                        GL11.glEnableClientState(GL11.GL_TEXTURE_COORD_ARRAY);
                        GLX.clientActiveTexture(GLX.GL_TEXTURE0);
                    } else if (usage == VertexFormatElement.Usage.COLOR) {
                        GL11.glColorPointer(element.getCount(), type, stride, offset);
                        GL11.glEnableClientState(GL11.GL_COLOR_ARRAY);
                        variant.hasColor = true;
                    } else if (usage == VertexFormatElement.Usage.NORMAL) {
                        GL11.glNormalPointer(type, stride, offset);
                        GL11.glEnableClientState(GL11.GL_NORMAL_ARRAY);
                    }
                }
                GL15.glBindBuffer(GL15.GL_ARRAY_BUFFER, 0);
            }
            GL11.glDrawArrays(variant.drawMode, 0, variant.vertexCount);
            GL30.glBindVertexArray(0);
            if (variant.hasColor) {
                // The colour array leaves the current GL colour undefined; vanilla forgets its cached colour too.
                GlStateManager.clearColor();
            }
            return;
        }

        GL15.glBindBuffer(GL15.GL_ARRAY_BUFFER, variant.vbo);
        for (int i = 0; i < elements.size(); i++) {
            VertexFormatElement element = elements.get(i);
            VertexFormatElement.Usage usage = element.getUsage();
            int type = element.getType().getGlCode();
            long offset = format.getOffset(i);
            if (usage == VertexFormatElement.Usage.POSITION) {
                GL11.glVertexPointer(element.getCount(), type, stride, offset);
                GL11.glEnableClientState(GL11.GL_VERTEX_ARRAY);
            } else if (usage == VertexFormatElement.Usage.UV) {
                GLX.clientActiveTexture(GLX.GL_TEXTURE0 + element.getIndex());
                GL11.glTexCoordPointer(element.getCount(), type, stride, offset);
                GL11.glEnableClientState(GL11.GL_TEXTURE_COORD_ARRAY);
                GLX.clientActiveTexture(GLX.GL_TEXTURE0);
            } else if (usage == VertexFormatElement.Usage.COLOR) {
                GL11.glColorPointer(element.getCount(), type, stride, offset);
                GL11.glEnableClientState(GL11.GL_COLOR_ARRAY);
            } else if (usage == VertexFormatElement.Usage.NORMAL) {
                GL11.glNormalPointer(type, stride, offset);
                GL11.glEnableClientState(GL11.GL_NORMAL_ARRAY);
            }
        }

        GL11.glDrawArrays(variant.drawMode, 0, variant.vertexCount);

        for (int i = 0; i < elements.size(); i++) {
            VertexFormatElement element = elements.get(i);
            VertexFormatElement.Usage usage = element.getUsage();
            if (usage == VertexFormatElement.Usage.POSITION) {
                GL11.glDisableClientState(GL11.GL_VERTEX_ARRAY);
            } else if (usage == VertexFormatElement.Usage.UV) {
                GLX.clientActiveTexture(GLX.GL_TEXTURE0 + element.getIndex());
                GL11.glDisableClientState(GL11.GL_TEXTURE_COORD_ARRAY);
                GLX.clientActiveTexture(GLX.GL_TEXTURE0);
            } else if (usage == VertexFormatElement.Usage.COLOR) {
                GL11.glDisableClientState(GL11.GL_COLOR_ARRAY);
                // The colour array leaves the current GL colour undefined; vanilla forgets its cached colour too.
                GlStateManager.clearColor();
            } else if (usage == VertexFormatElement.Usage.NORMAL) {
                GL11.glDisableClientState(GL11.GL_NORMAL_ARRAY);
            }
        }
        GL15.glBindBuffer(GL15.GL_ARRAY_BUFFER, 0);
    }

    /^* 0 until the first draw, then 1 when vertex array objects are available and -1 when not. ^/
    private static int vertexArrays;

    private static final class Variant {
        final long key;
        int seen;
        boolean unsupported;
        int vbo;
        int vao;
        boolean hasColor;

        void delete() {
            if (this.vbo != 0) {
                GL15.glDeleteBuffers(this.vbo);
                this.vbo = 0;
            }
            if (this.vao != 0) {
                GL30.glDeleteVertexArrays(this.vao);
                this.vao = 0;
            }
        }
        VertexFormat format;
        int drawMode;
        int vertexCount;

        Variant(long key) {
            this.key = key;
        }
    }

    /^* One model: the quad lists it was first seen with, its tint indices and its cached variants. ^/
    public static final class Entry {
        /^* The quad lists seen when the model was first drawn: six faces, then the general quads. ^/
        private final List<?>[] quads = new List<?>[DIRECTIONS.length + 1];
        /^* The distinct tint indices of the quads (at most two; more makes the model uncacheable). ^/
        public final int[] tintIndices;
        /^* The animated atlas sprites the quads of the model show, as first seen. ^/
        final Object[] animatedSprites;
        boolean uncacheable;

        private long[] keys = new long[2];
        private Variant[] variants = new Variant[2];
        private int count;

        Entry(BakedModel model) {
            int first = -1, second = -1;
            boolean tooMany = false;
            org.taumc.celeritas.impl.render.texture.AnimatedSprites lookup =
                    ((org.taumc.celeritas.impl.render.texture.AnimatedSprites.Atlas) net.minecraft.client.Minecraft.getInstance().getBlocksAtlas()).celeritas$getAnimatedSprites();
            if (lookup.isEmpty()) {
                lookup = null;
            }
            java.util.ArrayList<Object> sprites = new java.util.ArrayList<>(0);
            for (int i = 0; i <= DIRECTIONS.length; i++) {
                List<BakedQuad> list = i < DIRECTIONS.length ? model.getQuads(DIRECTIONS[i]) : model.getQuads();
                this.quads[i] = list;
                if (list == null) {
                    tooMany = true;
                    continue;
                }
                for (int q = 0, n = list.size(); q < n; q++) {
                    BakedQuad quad = list.get(q);
                    if (lookup != null) {
                        // seven ints per vertex: position, colour, texture coordinates, normal
                        int[] vertices = quad.getVertices();
                        if (vertices != null && vertices.length >= 28) {
                            float u = 0.0F, v = 0.0F;
                            for (int corner = 0; corner < 4; corner++) {
                                u += Float.intBitsToFloat(vertices[corner * 7 + 4]);
                                v += Float.intBitsToFloat(vertices[corner * 7 + 5]);
                            }
                            Object sprite = lookup.find(u * 0.25F, v * 0.25F);
                            if (sprite != null && !sprites.contains(sprite)) {
                                sprites.add(sprite);
                            }
                        }
                    }
                    if (!quad.hasTint()) {
                        continue;
                    }
                    int tint = quad.getTintIndex();
                    if (tint == first || tint == second) {
                        continue;
                    }
                    if (first == -1) {
                        first = tint;
                    } else if (second == -1) {
                        second = tint;
                    } else {
                        tooMany = true;
                    }
                }
            }
            this.uncacheable = tooMany;
            this.animatedSprites = sprites.toArray();
            this.tintIndices = first == -1 ? new int[0] : second == -1 ? new int[] { first } : new int[] { first, second };
        }

        boolean hasSameQuads(BakedModel model) {
            for (int i = 0; i < DIRECTIONS.length; i++) {
                if (model.getQuads(DIRECTIONS[i]) != this.quads[i]) {
                    return false;
                }
            }
            return model.getQuads() == this.quads[DIRECTIONS.length];
        }

        Variant find(long key) {
            for (int i = 0; i < this.count; i++) {
                if (this.keys[i] == key) {
                    return this.variants[i];
                }
            }
            return null;
        }

        Variant add(long key) {
            if (this.count >= MAX_VARIANTS) {
                return null;
            }
            if (this.count == this.keys.length) {
                this.keys = Arrays.copyOf(this.keys, this.count * 2);
                this.variants = Arrays.copyOf(this.variants, this.count * 2);
            }
            Variant variant = new Variant(key);
            this.keys[this.count] = key;
            this.variants[this.count] = variant;
            this.count++;
            return variant;
        }

        void release() {
            for (int i = 0; i < this.count; i++) {
                this.variants[i].delete();
            }
            this.count = 0;
        }
    }
}
*///?}
