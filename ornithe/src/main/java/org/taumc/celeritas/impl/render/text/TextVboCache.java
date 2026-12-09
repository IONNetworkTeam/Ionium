package org.taumc.celeritas.impl.render.text;

//? if >=1.8 {
/*import com.mojang.blaze3d.platform.GLX;
import com.mojang.blaze3d.platform.GlStateManager;
import org.lwjgl.opengl.GL;
import org.lwjgl.opengl.GL11;
import org.lwjgl.opengl.GL15;
import org.lwjgl.opengl.GL30;
import org.lwjgl.system.MemoryUtil;
import org.taumc.celeritas.impl.render.entity.batch.EntityModelBatcher;
import org.taumc.celeritas.impl.render.entity.batch.GlStateMirror;

import java.util.HashMap;
import java.util.Iterator;
import java.util.Map;

/^*
 * Keeps the glyph quads of text that is drawn again and again in vertex buffers on the GPU.
 *
 * Most text on screen does not change from one frame to the next: the lines of a sign, the name over a player, the
 * scoreboard, the hotbar numbers. Vanilla still walks every string character by character every frame, looks up
 * each glyph and writes its quad, and the driver copies all of it. A wall of signs or a crowded lobby is tens of
 * thousands of glyphs per frame.
 *
 * A layer of text (one string in one colour, with or without shadow offset) is described by everything its quads
 * depend on: the string, the base colour, the shadow flag and the unicode flag of the font. The first time a layer
 * is drawn nothing changes. The second time its quads are also copied, relative to the text position, into a vertex
 * buffer; from then on drawing it is a translate and one draw call per font texture. Text that changes every frame
 * is never seen twice and never copied.
 *
 * A caller that draws several layers under one transform, like the four lines of a sign, can declare them a group:
 * once all of them are known, the group gets one buffer of its own and is drawn with a single call.
 *
 * Layers with underline, strikethrough or obfuscated parts are left to vanilla: the first two draw extra quads
 * outside the glyph path and the last picks random glyphs every frame. So is the text of font renderers that are
 * subclasses, which may draw their glyphs any way they like. One cache belongs to one font renderer.
 * textCache=false in the config turns it off.
 ^/
public final class TextVboCache {

    // position (3 floats), texture coordinates (2 floats), colour (4 bytes), as GlyphBatch stores them
    private static final int VERTEX_SIZE = 24;
    private static final int TEXTURE_OFFSET = 12;
    private static final int COLOR_OFFSET = 20;

    private static final long KEEP_NANOS = 10_000_000_000L;
    private static final long KEEP_UNBUILT_NANOS = 1_000_000_000L;
    private static final long SWEEP_NANOS = 1_000_000_000L;
    private static final int MAX_ENTRIES = 16384;
    private static final int MAX_RUNS = 8;

    /^* 0 until the first draw, then 1 when vertex array objects are available and -1 when not. ^/
    private static int vertexArrays;

    private final Map<Key, Entry> entries = new HashMap<>();
    private final Key probe = new Key();
    private long now = System.nanoTime();
    private long lastSweep = this.now;
    private int lookups;

    private final java.util.ArrayList<Group> groups = new java.util.ArrayList<>();
    private Group group;

    private Entry capture;
    private float originX, originY;
    private long captureBuffer;
    private int captureCapacity;
    private int captureVertices;
    private int runs;
    private final int[] runTexture = new int[MAX_RUNS];
    private final int[] runFirst = new int[MAX_RUNS];
    private final int[] runCount = new int[MAX_RUNS];

    /^*
     * Looks up a text layer that is about to be drawn. Returns null when it has to be drawn the vanilla way without
     * being recorded, otherwise its entry: ready to {@link #draw}, or to be handed to {@link #beginCapture} when
     * {@link Entry#wantsCapture} says so.
     ^/
    public Entry lookup(String text, boolean shadow, boolean unicode, float r, float g, float b, float a) {
        if (!org.taumc.celeritas.impl.IoniumConfig.TEXT_CACHE || text == null || GlStateMirror.matrixMode != 5888) {
            return null;
        }
        if ((++this.lookups & 63) == 0) {
            this.now = System.nanoTime();
            if (this.now - this.lastSweep > SWEEP_NANOS) {
                this.sweep();
            }
        }
        Key probe = this.probe;
        probe.set(text, shadow, unicode, r, g, b, a);
        Entry entry = this.entries.get(probe);
        if (entry == null) {
            entry = new Entry();
            entry.uncacheable = hasUncacheableStyle(text);
            Key key = new Key();
            key.set(text, shadow, unicode, r, g, b, a);
            this.entries.put(key, entry);
        } else {
            entry.sightings++;
        }
        entry.lastUsed = this.now;
        return entry.uncacheable ? null : entry;
    }

    private static boolean hasVisibleCharacters(String text) {
        for (int i = 0; i < text.length(); i++) {
            char c = text.charAt(i);
            if (c == '\u00a7') {
                i++;
            } else if (c != ' ' && c != '\u00a0') {
                return true;
            }
        }
        return false;
    }

    private static boolean hasUncacheableStyle(String text) {
        for (int i = text.indexOf('§'); i >= 0 && i + 1 < text.length(); i = text.indexOf('§', i + 1)) {
            char code = Character.toLowerCase(text.charAt(i + 1));
            // obfuscated, strikethrough, underline
            if (code == 'k' || code == 'm' || code == 'n') {
                return true;
            }
        }
        return false;
    }

    /^* Starts copying the glyph quads the vanilla draw of this layer produces; x and y are the text position. ^/
    public void beginCapture(Entry entry, float x, float y) {
        this.capture = entry;
        this.originX = x;
        this.originY = y;
        this.captureVertices = 0;
        this.runs = 0;
    }

    public boolean isCapturing() {
        return this.capture != null;
    }

    /^* Called by the glyph batch for every flush while a layer is captured; the quads are drawn as usual afterwards. ^/
    public void append(long vertices, int count) {
        Entry entry = this.capture;
        if (entry == null) {
            return;
        }
        int texture = GlStateMirror.boundTexture[0];
        if (this.runs > 0 && this.runTexture[this.runs - 1] == texture) {
            this.runCount[this.runs - 1] += count;
        } else if (this.runs == MAX_RUNS || !GlStateMirror.textureEnabled[0] || GlStateMirror.activeUnit != 0) {
            // More font pages than it is worth, or not the state glyphs are drawn under: leave it to vanilla.
            entry.uncacheable = true;
            this.capture = null;
            return;
        } else {
            this.runTexture[this.runs] = texture;
            this.runFirst[this.runs] = this.captureVertices;
            this.runCount[this.runs] = count;
            this.runs++;
        }
        int needed = this.captureVertices + count;
        if (needed > this.captureCapacity) {
            this.captureCapacity = Math.max(needed, Math.max(1024, this.captureCapacity * 2));
            this.captureBuffer = this.captureBuffer == 0L ? MemoryUtil.nmemAllocChecked((long) this.captureCapacity * VERTEX_SIZE)
                    : MemoryUtil.nmemReallocChecked(this.captureBuffer, (long) this.captureCapacity * VERTEX_SIZE);
        }
        long target = this.captureBuffer + (long) this.captureVertices * VERTEX_SIZE;
        MemoryUtil.memCopy(vertices, target, (long) count * VERTEX_SIZE);
        // Store the positions relative to where the text starts.
        for (int i = 0; i < count; i++) {
            long vertex = target + (long) i * VERTEX_SIZE;
            MemoryUtil.memPutFloat(vertex, MemoryUtil.memGetFloat(vertex) - this.originX);
            MemoryUtil.memPutFloat(vertex + 4, MemoryUtil.memGetFloat(vertex + 4) - this.originY);
        }
        this.captureVertices = needed;
    }

    /^*
     * Ends a capture after the vanilla draw of the layer: x is where the text ended, the colour the one the layer
     * left current. Uploads the quads; the layer is drawn from the buffer from the next time on.
     ^/
    public void endCapture(String text, float x, float r, float g, float b, float a) {
        Entry entry = this.capture;
        this.capture = null;
        if (entry == null) {
            return;
        }
        if (this.captureVertices == 0 && hasVisibleCharacters(text)) {
            // The text has something to show, but no glyph came through the glyph batch: something else draws
            // the glyphs of this font. Leave its text alone.
            entry.uncacheable = true;
            return;
        }
        // Glyph widths are whole or half pixels; rounding keeps the text position exact when it is added back.
        entry.advance = Math.round((x - this.originX) * 64.0F) / 64.0F;
        entry.red = r;
        entry.green = g;
        entry.blue = b;
        entry.alpha = a;
        entry.runs = this.runs;
        entry.runTexture = java.util.Arrays.copyOf(this.runTexture, this.runs);
        entry.runFirst = java.util.Arrays.copyOf(this.runFirst, this.runs);
        entry.runCount = java.util.Arrays.copyOf(this.runCount, this.runs);
        entry.vertexCount = this.captureVertices;
        if (this.captureVertices > 0) {
            // A copy stays in memory for groups, which are put together from the quads of their layers.
            long bytes = (long) this.captureVertices * VERTEX_SIZE;
            entry.data = MemoryUtil.nmemAllocChecked(bytes);
            MemoryUtil.memCopy(this.captureBuffer, entry.data, bytes);
            entry.vbo = GL15.glGenBuffers();
            GL15.glBindBuffer(GL15.GL_ARRAY_BUFFER, entry.vbo);
            GL15.nglBufferData(GL15.GL_ARRAY_BUFFER, (long) this.captureVertices * VERTEX_SIZE, this.captureBuffer, GL15.GL_STATIC_DRAW);
            GL15.glBindBuffer(GL15.GL_ARRAY_BUFFER, 0);
        }
        entry.ready = true;
    }

    /^* Draws a ready layer at the text position and leaves the GL colour the way the vanilla draw would. ^/
    public void draw(Entry entry, float x, float y) {
        if (entry.vbo != 0) {
            EntityModelBatcher.beforeImmediateDraw();
            if (vertexArrays == 0) {
                vertexArrays = GL.getCapabilities().OpenGL30 ? 1 : -1;
            }
            GlStateManager.pushMatrix();
            GlStateManager.translatef(x, y, 0.0F);
            if (vertexArrays > 0) {
                if (entry.vao != 0) {
                    GL30.glBindVertexArray(entry.vao);
                } else {
                    entry.vao = GL30.glGenVertexArrays();
                    GL30.glBindVertexArray(entry.vao);
                    setPointers(entry);
                }
                drawRuns(entry);
                GL30.glBindVertexArray(0);
            } else {
                setPointers(entry);
                drawRuns(entry);
                GL11.glDisableClientState(GL11.GL_VERTEX_ARRAY);
                GL11.glDisableClientState(GL11.GL_TEXTURE_COORD_ARRAY);
                GL11.glDisableClientState(GL11.GL_COLOR_ARRAY);
            }
            GlStateManager.popMatrix();
        }
        // Like the glyph batch: the colour array leaves the current colour undefined, and vanilla code that follows
        // may count on the colour the text ended with.
        GlStateManager.clearColor();
        GL11.glColor4f(entry.red, entry.green, entry.blue, entry.alpha);
    }

    // ---------------------------------------------------------------- groups

    /^*
     * Declares the layers drawn until {@link #endGroup} one group: they are drawn under the same transform and GL
     * state, and nothing else is drawn in between. The group object belongs to the caller and identifies the place
     * the text is drawn at (one per sign).
     ^/
    public void beginGroup(Group group) {
        this.group = org.taumc.celeritas.impl.IoniumConfig.TEXT_CACHE ? group : null;
        if (this.group != null) {
            group.pending = 0;
            group.incomplete = false;
        }
    }

    /^* A layer of the group was drawn the vanilla way; the rest of the group is drawn layer by layer this time. ^/
    public void groupMiss() {
        if (this.group != null) {
            this.group.incomplete = true;
        }
    }

    /^* Adds a ready layer to the group being declared; false when there is none and the layer has to be drawn now. ^/
    public boolean addToGroup(Entry entry, float x, float y) {
        Group group = this.group;
        if (group == null) {
            return false;
        }
        if (group.pending == Group.MAX_LAYERS || entry.runs > 1) {
            group.incomplete = true;
            return false;
        }
        int i = group.pending++;
        group.pendingEntries[i] = entry;
        group.pendingX[i] = x;
        group.pendingY[i] = y;
        return true;
    }

    /^* Draws the layers declared since {@link #beginGroup}, from the buffer of the group when they are all known. ^/
    public void endGroup() {
        Group group = this.group;
        this.group = null;
        if (group == null || group.pending == 0) {
            return;
        }
        if (!group.incomplete && !group.matchesPending()) {
            this.buildGroup(group);
        }
        if (group.incomplete || group.separate) {
            for (int i = 0; i < group.pending; i++) {
                this.draw(group.pendingEntries[i], group.pendingX[i], group.pendingY[i]);
            }
            return;
        }
        group.lastUsed = this.now;
        if (group.vertexCount > 0) {
            EntityModelBatcher.beforeImmediateDraw();
            if (vertexArrays == 0) {
                vertexArrays = GL.getCapabilities().OpenGL30 ? 1 : -1;
            }
            if (vertexArrays > 0) {
                if (group.vao != 0) {
                    GL30.glBindVertexArray(group.vao);
                } else {
                    group.vao = GL30.glGenVertexArrays();
                    GL30.glBindVertexArray(group.vao);
                    setPointers(group.vbo);
                }
                GlStateManager.bindTexture(group.texture);
                GL11.glDrawArrays(GL11.GL_QUADS, 0, group.vertexCount);
                GL30.glBindVertexArray(0);
            } else {
                setPointers(group.vbo);
                GlStateManager.bindTexture(group.texture);
                GL11.glDrawArrays(GL11.GL_QUADS, 0, group.vertexCount);
                GL11.glDisableClientState(GL11.GL_VERTEX_ARRAY);
                GL11.glDisableClientState(GL11.GL_TEXTURE_COORD_ARRAY);
                GL11.glDisableClientState(GL11.GL_COLOR_ARRAY);
            }
        }
        Entry last = group.pendingEntries[group.pending - 1];
        GlStateManager.clearColor();
        GL11.glColor4f(last.red, last.green, last.blue, last.alpha);
    }

    /^* Puts the quads of the pending layers, moved to their positions, into the buffer of the group. ^/
    private void buildGroup(Group group) {
        group.count = group.pending;
        int vertices = 0;
        int texture = 0;
        boolean separate = false;
        for (int i = 0; i < group.pending; i++) {
            Entry entry = group.pendingEntries[i];
            group.entries[i] = entry;
            group.x[i] = group.pendingX[i];
            group.y[i] = group.pendingY[i];
            if (entry.vertexCount > 0) {
                // One draw call can only use one font texture.
                if (vertices > 0 && entry.runTexture[0] != texture) {
                    separate = true;
                }
                texture = entry.runTexture[0];
                vertices += entry.vertexCount;
            }
        }
        group.separate = separate;
        group.vertexCount = separate ? 0 : vertices;
        group.texture = texture;
        if (separate || vertices == 0) {
            return;
        }
        long bytes = (long) vertices * VERTEX_SIZE;
        long data = MemoryUtil.nmemAllocChecked(bytes);
        long target = data;
        for (int i = 0; i < group.pending; i++) {
            Entry entry = group.pendingEntries[i];
            if (entry.vertexCount == 0) {
                continue;
            }
            MemoryUtil.memCopy(entry.data, target, (long) entry.vertexCount * VERTEX_SIZE);
            for (int v = 0; v < entry.vertexCount; v++) {
                long vertex = target + (long) v * VERTEX_SIZE;
                MemoryUtil.memPutFloat(vertex, MemoryUtil.memGetFloat(vertex) + group.pendingX[i]);
                MemoryUtil.memPutFloat(vertex + 4, MemoryUtil.memGetFloat(vertex + 4) + group.pendingY[i]);
            }
            target += (long) entry.vertexCount * VERTEX_SIZE;
        }
        if (group.vbo == 0) {
            group.vbo = GL15.glGenBuffers();
        }
        GL15.glBindBuffer(GL15.GL_ARRAY_BUFFER, group.vbo);
        GL15.nglBufferData(GL15.GL_ARRAY_BUFFER, bytes, data, GL15.GL_STATIC_DRAW);
        GL15.glBindBuffer(GL15.GL_ARRAY_BUFFER, 0);
        MemoryUtil.nmemFree(data);
        if (!group.registered) {
            group.registered = true;
            this.groups.add(group);
        }
    }

    private static void setPointers(Entry entry) {
        setPointers(entry.vbo);
    }

    private static void setPointers(int vbo) {
        GL15.glBindBuffer(GL15.GL_ARRAY_BUFFER, vbo);
        GL11.glVertexPointer(3, GL11.GL_FLOAT, VERTEX_SIZE, 0L);
        GL11.glEnableClientState(GL11.GL_VERTEX_ARRAY);
        GLX.clientActiveTexture(GLX.GL_TEXTURE0);
        GL11.glTexCoordPointer(2, GL11.GL_FLOAT, VERTEX_SIZE, TEXTURE_OFFSET);
        GL11.glEnableClientState(GL11.GL_TEXTURE_COORD_ARRAY);
        GL11.glColorPointer(4, GL11.GL_UNSIGNED_BYTE, VERTEX_SIZE, COLOR_OFFSET);
        GL11.glEnableClientState(GL11.GL_COLOR_ARRAY);
        GL15.glBindBuffer(GL15.GL_ARRAY_BUFFER, 0);
    }

    private static void drawRuns(Entry entry) {
        for (int i = 0; i < entry.runs; i++) {
            GlStateManager.bindTexture(entry.runTexture[i]);
            GL11.glDrawArrays(GL11.GL_QUADS, entry.runFirst[i], entry.runCount[i]);
        }
    }

    private void sweep() {
        this.lastSweep = this.now;
        if (this.entries.size() > MAX_ENTRIES) {
            this.clear();
            return;
        }
        for (int i = this.groups.size() - 1; i >= 0; i--) {
            Group group = this.groups.get(i);
            if (this.now - group.lastUsed > KEEP_NANOS && group != this.group) {
                group.delete();
                this.groups.remove(i);
            }
        }
        Iterator<Entry> iterator = this.entries.values().iterator();
        while (iterator.hasNext()) {
            Entry entry = iterator.next();
            long idle = this.now - entry.lastUsed;
            if (idle > KEEP_NANOS || (!entry.ready && idle > KEEP_UNBUILT_NANOS)) {
                if (entry != this.capture) {
                    entry.delete();
                    iterator.remove();
                }
            }
        }
    }

    /^* Drops everything, for example when the font textures are reloaded. ^/
    public void clear() {
        for (Entry entry : this.entries.values()) {
            entry.delete();
        }
        this.entries.clear();
        this.capture = null;
        for (Group group : this.groups) {
            group.delete();
        }
        this.groups.clear();
        this.group = null;
    }

    /^* Several layers drawn at fixed places under one transform, with the buffer they share once they are all known. ^/
    public static final class Group {
        static final int MAX_LAYERS = 8;

        // what the buffer was built from
        final Entry[] entries = new Entry[MAX_LAYERS];
        final float[] x = new float[MAX_LAYERS];
        final float[] y = new float[MAX_LAYERS];
        int count;
        // what is being declared right now
        final Entry[] pendingEntries = new Entry[MAX_LAYERS];
        final float[] pendingX = new float[MAX_LAYERS];
        final float[] pendingY = new float[MAX_LAYERS];
        int pending;
        boolean incomplete;

        /^* The layers use more than one font texture, so they are drawn one by one. ^/
        boolean separate;
        boolean registered;
        long lastUsed;
        int vbo;
        int vao;
        int vertexCount;
        int texture;

        boolean matchesPending() {
            if (this.count != this.pending) {
                return false;
            }
            for (int i = 0; i < this.count; i++) {
                if (this.entries[i] != this.pendingEntries[i] || this.x[i] != this.pendingX[i] || this.y[i] != this.pendingY[i]) {
                    return false;
                }
            }
            return true;
        }

        void delete() {
            if (this.vbo != 0) {
                GL15.glDeleteBuffers(this.vbo);
                this.vbo = 0;
            }
            if (this.vao != 0) {
                GL30.glDeleteVertexArrays(this.vao);
                this.vao = 0;
            }
            this.count = 0;
            this.vertexCount = 0;
            this.registered = false;
            java.util.Arrays.fill(this.entries, null);
        }
    }

    public static final class Entry {
        int sightings;
        boolean uncacheable;
        boolean ready;
        long lastUsed;
        int vbo;
        int vao;
        /^* The quads in memory, for groups. ^/
        long data;
        int vertexCount;
        int runs;
        int[] runTexture, runFirst, runCount;
        float advance;
        float red, green, blue, alpha;

        public boolean isReady() {
            return this.ready;
        }

        /^* True from the second time the layer is drawn, until it is captured. ^/
        public boolean wantsCapture() {
            return !this.ready && this.sightings >= 1;
        }

        /^* How far the text position moves along x when the layer is drawn. ^/
        public float advance() {
            return this.advance;
        }

        void delete() {
            if (this.vbo != 0) {
                GL15.glDeleteBuffers(this.vbo);
                this.vbo = 0;
            }
            if (this.vao != 0) {
                GL30.glDeleteVertexArrays(this.vao);
                this.vao = 0;
            }
            if (this.data != 0L) {
                MemoryUtil.nmemFree(this.data);
                this.data = 0L;
            }
            this.ready = false;
        }
    }

    private static final class Key {
        String text;
        boolean shadow, unicode;
        float r, g, b, a;
        int hash;

        void set(String text, boolean shadow, boolean unicode, float r, float g, float b, float a) {
            this.text = text;
            this.shadow = shadow;
            this.unicode = unicode;
            this.r = r;
            this.g = g;
            this.b = b;
            this.a = a;
            int h = text.hashCode();
            h = h * 31 + Float.floatToIntBits(r);
            h = h * 31 + Float.floatToIntBits(g);
            h = h * 31 + Float.floatToIntBits(b);
            h = h * 31 + Float.floatToIntBits(a);
            this.hash = h * 4 + (shadow ? 2 : 0) + (unicode ? 1 : 0);
        }

        @Override
        public int hashCode() {
            return this.hash;
        }

        @Override
        public boolean equals(Object other) {
            if (!(other instanceof Key key)) {
                return false;
            }
            return this.hash == key.hash && this.shadow == key.shadow && this.unicode == key.unicode
                    && Float.floatToIntBits(this.r) == Float.floatToIntBits(key.r)
                    && Float.floatToIntBits(this.g) == Float.floatToIntBits(key.g)
                    && Float.floatToIntBits(this.b) == Float.floatToIntBits(key.b)
                    && Float.floatToIntBits(this.a) == Float.floatToIntBits(key.a)
                    && this.text.equals(key.text);
        }
    }
}
*///?}
