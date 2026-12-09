package org.taumc.celeritas.impl.render.entity.batch;

//? if >=1.8 {
/*/^*
 * A copy of the GlStateManager state the entity model batcher needs, kept up to date by GlStateMirrorMixin.
 *
 * GlStateManager keeps this state in package-private classes whose field names differ between the Forge and the
 * Ornithe runtime, so instead of reading them the mixin stores the argument of every setter. The setters skip calls
 * that would not change anything, so the stored request always equals what GlStateManager has cached. The initial
 * values are the ones GlStateManager starts with.
 ^/
public final class GlStateMirror {
    public static boolean alphaTest;
    public static int alphaFunc = 519;
    public static float alphaRef = -1.0F;
    public static boolean lighting;
    public static boolean colorMaterial;
    public static boolean depthTest;
    public static int depthFunc = 513;
    public static boolean depthMask = true;
    public static boolean blend;
    public static int blendSrc = 1, blendDst = 0, blendSrcAlpha = 1, blendDstAlpha = 0;
    public static boolean cull;
    public static int cullMode = 1029;
    public static boolean polygonOffset;
    public static boolean colorLogicOp;
    public static int texGenEnabled;
    public static int activeUnit;
    public static final boolean[] textureEnabled = new boolean[8];
    public static final int[] boundTexture = new int[8];
    public static boolean normalize;
    public static boolean rescaleNormal;
    public static int shadeModel = 7425;
    public static boolean colorMaskAll = true;
    public static float red = 1.0F, green = 1.0F, blue = 1.0F, alpha = 1.0F;

    /^* GL_MODELVIEW (5888), GL_PROJECTION or GL_TEXTURE. ^/
    public static int matrixMode = 5888;

    /^*
     * Copies of the modelview stack and of the texture matrix stack of unit 0, so the batcher never has to ask GL for
     * a matrix (glGet makes the driver wait for the GPU, which cost more than the batching saved). Each level knows
     * whether it is trustworthy: changes that bypass GlStateManager (Forge multiplies item transforms in with GL11,
     * mods call GL11 directly) mark the current level unknown, and the batcher reads that one level back from GL.
     * Popping returns to the level below, which is still right.
     ^/
    public static final MatrixStack MODELVIEW = new MatrixStack();
    /^* The enchantment glint and the creeper charge scroll this one. ^/
    public static final MatrixStack TEXTURE0 = new MatrixStack();

    /^* The lightmap coordinates last set on texture unit 1, the per-entity brightness. ^/
    public static float lightmapU, lightmapV;

    /^*
     * What GL itself has for lighting, as opposed to what GlStateManager believes. The two part ways whenever
     * vanilla turns the lights off between pushLightingAttributes and popAttributes (item frames, held items):
     * popping puts the GL state back, but GlStateManager keeps thinking the lights are off and skips the calls that
     * would turn them off again. Fixed-function draws follow GL; boxes drawn as instances have their lighting worked
     * out here, so they need to know what GL has. A GlStateManager setter reaches GL exactly when its argument
     * differs from the cached value, and the attribute stack is followed below.
     ^/
    public static boolean lightingGl, colorMaterialGl, light0Gl, light1Gl;
    private static final boolean[] lightCache = new boolean[8];

    /^* The directions of the two lights in eye space, normalised, when known. ^/
    public static boolean lightsKnown;
    public static float light0X, light0Y, light0Z, light1X, light1Y, light1Z;

    private static final int ATTRIBUTE_STACK_SIZE = 16;
    private static final int[] savedFlags = new int[ATTRIBUTE_STACK_SIZE];
    private static final float[] savedLights = new float[ATTRIBUTE_STACK_SIZE * 6];
    private static int attributeDepth;

    public static void setLighting(boolean enabled) {
        if (lighting != enabled) {
            lighting = enabled;
            lightingGl = enabled;
        }
    }

    public static void setColorMaterial(boolean enabled) {
        if (colorMaterial != enabled) {
            colorMaterial = enabled;
            colorMaterialGl = enabled;
        }
    }

    public static void setLight(int light, boolean enabled) {
        if (light < 0 || light >= lightCache.length || lightCache[light] == enabled) {
            return;
        }
        lightCache[light] = enabled;
        if (light == 0) {
            light0Gl = enabled;
        } else if (light == 1) {
            light1Gl = enabled;
        }
    }

    public static void setLights(float x0, float y0, float z0, float x1, float y1, float z1) {
        light0X = x0;
        light0Y = y0;
        light0Z = z0;
        light1X = x1;
        light1Y = y1;
        light1Z = z1;
        lightsKnown = true;
    }

    /^* glPushAttrib with the enable and lighting bits, the only form GlStateManager offers. ^/
    public static void pushAttributes() {
        if (attributeDepth < ATTRIBUTE_STACK_SIZE) {
            savedFlags[attributeDepth] = (lightingGl ? 1 : 0) | (colorMaterialGl ? 2 : 0) | (light0Gl ? 4 : 0)
                    | (light1Gl ? 8 : 0) | (lightsKnown ? 16 : 0);
            int at = attributeDepth * 6;
            savedLights[at] = light0X;
            savedLights[at + 1] = light0Y;
            savedLights[at + 2] = light0Z;
            savedLights[at + 3] = light1X;
            savedLights[at + 4] = light1Y;
            savedLights[at + 5] = light1Z;
        }
        attributeDepth++;
    }

    public static void popAttributes() {
        if (attributeDepth == 0) {
            lightsKnown = false;
            return;
        }
        attributeDepth--;
        if (attributeDepth >= ATTRIBUTE_STACK_SIZE) {
            lightsKnown = false;
            return;
        }
        int flags = savedFlags[attributeDepth];
        lightingGl = (flags & 1) != 0;
        colorMaterialGl = (flags & 2) != 0;
        light0Gl = (flags & 4) != 0;
        light1Gl = (flags & 8) != 0;
        lightsKnown = (flags & 16) != 0;
        int at = attributeDepth * 6;
        light0X = savedLights[at];
        light0Y = savedLights[at + 1];
        light0Z = savedLights[at + 2];
        light1X = savedLights[at + 3];
        light1Y = savedLights[at + 4];
        light1Z = savedLights[at + 5];
    }

    private GlStateMirror() {
    }

    /^* The stack GL matrix calls currently go to, or null for one that is not tracked. ^/
    public static MatrixStack current() {
        if (matrixMode == 5888) {
            return MODELVIEW;
        }
        if (matrixMode == 5890 && activeUnit == 0) {
            return TEXTURE0;
        }
        return null;
    }

    public static final class MatrixStack {
        private static final int SIZE = 64;
        private final org.joml.Matrix4f[] matrices = new org.joml.Matrix4f[SIZE];
        private final boolean[] known = new boolean[SIZE];
        private final org.joml.Matrix4f scratch = new org.joml.Matrix4f();
        private int depth;
        /^* Bumped by every change of the current matrix, for callers that derive something from it. ^/
        public int version;

        MatrixStack() {
            for (int i = 0; i < SIZE; i++) {
                this.matrices[i] = new org.joml.Matrix4f();
            }
        }

        /^* The current matrix, or null when it is not known (read it from GL and hand it to {@link #set}). ^/
        public org.joml.Matrix4f get() {
            return this.known[this.depth] ? this.matrices[this.depth] : null;
        }

        public void set(org.joml.Matrix4f matrix) {
            this.matrices[this.depth].set(matrix);
            this.known[this.depth] = true;
            this.version++;
        }

        /^* The current level was changed behind GlStateManager. ^/
        public void forget() {
            this.known[this.depth] = false;
            this.version++;
        }

        public void push() {
            if (this.depth + 1 < SIZE) {
                this.matrices[this.depth + 1].set(this.matrices[this.depth]);
                this.known[this.depth + 1] = this.known[this.depth];
                this.depth++;
            } else {
                this.known[this.depth] = false;
            }
        }

        public void pop() {
            if (this.depth > 0) {
                this.depth--;
            } else {
                // Popped below where tracking started; unknown until read again.
                this.known[0] = false;
            }
            this.version++;
        }

        public void loadIdentity() {
            this.matrices[this.depth].identity();
            this.known[this.depth] = true;
            this.version++;
        }

        public void translate(float x, float y, float z) {
            this.matrices[this.depth].translate(x, y, z);
            this.version++;
        }

        public void rotate(float angle, float x, float y, float z) {
            float len = (float) Math.sqrt(x * x + y * y + z * z);
            if (len != 0.0F) {
                this.matrices[this.depth].rotate((float) Math.toRadians(angle), x / len, y / len, z / len);
            }
            this.version++;
        }

        public void scale(float x, float y, float z) {
            this.matrices[this.depth].scale(x, y, z);
            this.version++;
        }

        public void multiply(java.nio.FloatBuffer matrix) {
            this.matrices[this.depth].mul(this.scratch.set(matrix));
            this.version++;
        }

        public void ortho(double l, double r, double b, double t, double n, double f) {
            this.matrices[this.depth].ortho((float) l, (float) r, (float) b, (float) t, (float) n, (float) f);
            this.version++;
        }
    }
}
*///?}
