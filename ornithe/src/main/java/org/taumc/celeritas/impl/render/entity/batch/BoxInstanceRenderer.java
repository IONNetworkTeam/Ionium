package org.taumc.celeritas.impl.render.entity.batch;

//? if >=1.8 {
/*import org.lwjgl.opengl.GL;
import org.lwjgl.opengl.GL11;
import org.lwjgl.opengl.GL15;
import org.lwjgl.opengl.GL20;
import org.lwjgl.opengl.GL30;
import org.lwjgl.opengl.GL33;
import org.lwjgl.opengl.GL42;
import org.lwjgl.opengl.GLCapabilities;
import org.lwjgl.system.MemoryUtil;
import org.taumc.celeritas.impl.render.terrain.fog.GLStateManagerFogService;

/^*
 * Draws the boxes of entity models as instances of one unit cube.
 *
 * Every box of a vanilla model is a cuboid with six textured faces, so a box on screen is fully described by where
 * its corner and its three edges end up in eye space, the texture rectangle of each face, a colour, the lightmap
 * coordinates, how bright the lights make each face, and the texture matrix (the enchantment glint scrolls it).
 * That is 188 bytes, against 24 vertices of 40 bytes when the vertices are written out, and the graphics card does
 * the per-vertex work.
 *
 * The cube mesh lists the 24 vertices in the order the vanilla box constructor creates them, so winding and the
 * vertex each texture corner lands on match the display list; a second copy has every face reversed, for mirrored
 * boxes. The shader only stands in for the fixed-function stages the instances cannot use: it places the vertices,
 * applies the texture matrix, multiplies texture, colour and lightmap, and applies fog. Lighting is worked out per
 * face when the box is recorded, and alpha test, blending and depth state stay fixed-function.
 *
 * Needs instanced arrays and base instance (OpenGL 4.2, or 3.3 with ARB_base_instance) in a compatibility context.
 * Where that is missing, or the shader does not build, the batcher keeps writing vertices.
 ^/
final class BoxInstanceRenderer {
    // three rows of the box transform (48), six texture rectangles (96), colour (4), two groups of unsigned shorts
    // holding three face brightnesses and one lightmap coordinate each (16), two rows of the texture matrix (24)
    static final int STRIDE = 188;
    static final int OFFSET_UV = 48;
    static final int OFFSET_COLOR = 144;
    static final int OFFSET_SHADE_A = 148;
    static final int OFFSET_SHADE_B = 156;
    static final int OFFSET_TEXTURE_MATRIX = 164;

    /^*
     * The stored value of a face brightness of 1. Two lights and the ambient term can add up to 1.6, so the unsigned
     * short holds the brightness times this, which keeps 1 (no lighting) exact.
     ^/
    static final float BRIGHTNESS_ONE = 32768.0F;
    /^* 65535 / 32768: turns the normalised attribute back into the brightness. ^/
    private static final String BRIGHTNESS_SCALE = "1.999969482421875";

    /^* Which of the two corners each of the eight box vertices takes its x, y and z from, in vanilla numbering. ^/
    static final int[][] CORNERS = {
            {1, 0, 0}, {1, 1, 0}, {0, 1, 0}, {0, 0, 1}, {1, 0, 1}, {1, 1, 1}, {0, 1, 1}, {0, 0, 0}
    };
    /^* The four vertices of each face, as the vanilla box constructor lists them. ^/
    static final int[][] FACES = {
            {4, 0, 1, 5}, {7, 3, 6, 2}, {4, 3, 7, 0}, {1, 2, 6, 5}, {0, 7, 2, 1}, {3, 4, 5, 6}
    };
    /^* Which end of the texture rectangle each vertex of a face gets: u2 or u1, then v2 or v1. ^/
    private static final int[][] FACE_UV = {{1, 0}, {0, 0}, {0, 1}, {1, 1}};

    private static final int VERTICES_PER_BOX = 24;
    private static final int CUBE_STRIDE = 24;

    private static final int GL_FOG_DISTANCE_MODE_NV = 0x855A;
    private static final int GL_EYE_RADIAL_NV = 0x855B;

    private static final String VERTEX_SHADER = String.join("\n",
            "#version 120",
            "attribute vec3 a_Corner;",
            "attribute vec3 a_Face;",
            "attribute vec4 i_Row0;",
            "attribute vec4 i_Row1;",
            "attribute vec4 i_Row2;",
            "attribute vec4 i_Uv0;",
            "attribute vec4 i_Uv1;",
            "attribute vec4 i_Uv2;",
            "attribute vec4 i_Uv3;",
            "attribute vec4 i_Uv4;",
            "attribute vec4 i_Uv5;",
            "attribute vec4 i_Color;",
            "attribute vec4 i_ShadeA;",
            "attribute vec4 i_ShadeB;",
            "attribute vec3 i_TexRow0;",
            "attribute vec3 i_TexRow1;",
            "uniform float u_FogRadial;",
            "varying vec4 v_Color;",
            "varying vec2 v_Uv;",
            "varying vec2 v_Light;",
            "varying float v_FogCoord;",
            "void main() {",
            "    vec4 corner = vec4(a_Corner, 1.0);",
            "    vec3 eye = vec3(dot(i_Row0, corner), dot(i_Row1, corner), dot(i_Row2, corner));",
            "    gl_Position = gl_ProjectionMatrix * vec4(eye, 1.0);",
            "    vec4 uv;",
            "    float bright;",
            "    if (a_Face.x < 0.5) { uv = i_Uv0; bright = i_ShadeA.x; }",
            "    else if (a_Face.x < 1.5) { uv = i_Uv1; bright = i_ShadeA.y; }",
            "    else if (a_Face.x < 2.5) { uv = i_Uv2; bright = i_ShadeA.z; }",
            "    else if (a_Face.x < 3.5) { uv = i_Uv3; bright = i_ShadeB.x; }",
            "    else if (a_Face.x < 4.5) { uv = i_Uv4; bright = i_ShadeB.y; }",
            "    else { uv = i_Uv5; bright = i_ShadeB.z; }",
            "    vec3 texCoord = vec3(a_Face.y > 0.5 ? uv.z : uv.x, a_Face.z > 0.5 ? uv.w : uv.y, 1.0);",
            "    v_Uv = vec2(dot(i_TexRow0, texCoord), dot(i_TexRow1, texCoord));",
            "    v_Color = vec4(min(i_Color.rgb * (bright * " + BRIGHTNESS_SCALE + "), 1.0), i_Color.a);",
            "    v_Light = (gl_TextureMatrix[1] * vec4(i_ShadeA.w * 65535.0, i_ShadeB.w * 65535.0, 0.0, 1.0)).xy;",
            "    v_FogCoord = u_FogRadial > 0.5 ? length(eye) : abs(eye.z);",
            "}");

    private static final String FRAGMENT_SHADER = String.join("\n",
            "#version 120",
            "uniform sampler2D u_Texture;",
            "uniform sampler2D u_Lightmap;",
            "uniform float u_UseLightmap;",
            "uniform int u_FogMode;",
            "varying vec4 v_Color;",
            "varying vec2 v_Uv;",
            "varying vec2 v_Light;",
            "varying float v_FogCoord;",
            "void main() {",
            "    vec4 color = texture2D(u_Texture, v_Uv) * v_Color;",
            "    if (u_UseLightmap > 0.5) {",
            "        color *= texture2D(u_Lightmap, v_Light);",
            "    }",
            "    if (u_FogMode != 0) {",
            "        float fog;",
            "        if (u_FogMode == 1) {",
            "            fog = (gl_Fog.end - v_FogCoord) * gl_Fog.scale;",
            "        } else if (u_FogMode == 2) {",
            "            fog = exp(-gl_Fog.density * v_FogCoord);",
            "        } else {",
            "            float d = gl_Fog.density * v_FogCoord;",
            "            fog = exp(-d * d);",
            "        }",
            "        color.rgb = mix(gl_Fog.color.rgb, color.rgb, clamp(fog, 0.0, 1.0));",
            "    }",
            "    gl_FragColor = color;",
            "}");

    private static final String[] ATTRIBUTES = {
            "a_Corner", "a_Face", "i_Row0", "i_Row1", "i_Row2", "i_Uv0", "i_Uv1", "i_Uv2", "i_Uv3", "i_Uv4", "i_Uv5",
            "i_Color", "i_ShadeA", "i_ShadeB", "i_TexRow0", "i_TexRow1"
    };

    private static boolean initialized;
    private static boolean available;
    private static String unavailableReason;

    /^*
     * The instances of a flush go into the next of a few buffers in turn. The graphics card may still be reading
     * the ones used last, and writing into those would make the driver wait; asking for fresh storage every flush
     * avoids the wait too, but costs an allocation each time. Each buffer has its own vertex array object.
     ^/
    private static final int RING = 8;

    private static int program;
    private static int cubeBuffer;
    private static final int[] vertexArrays = new int[RING];
    private static final int[] instanceBuffers = new int[RING];
    private static final long[] instanceCapacity = new long[RING];
    private static int current;
    private static int uniformUseLightmap;
    private static int uniformFogMode;
    private static int uniformFogRadial;

    private static boolean fogDistanceExtension;
    private static boolean fogRadial;
    private static boolean bound;
    private static int boundLightmap = -1;

    private BoxInstanceRenderer() {
    }

    /^* Whether boxes can be drawn as instances here. Sets everything up on the first call; needs the GL context. ^/
    static boolean isAvailable() {
        if (!initialized) {
            initialized = true;
            try {
                available = init();
            } catch (RuntimeException e) {
                System.out.println("[Ionium] entity models are not drawn instanced: " + e.getMessage());
                available = false;
                unavailableReason = "shader error, see the log";
            }
            if (!available && unavailableReason == null) {
                unavailableReason = "needs OpenGL 3.3";
                System.out.println("[Ionium] entity models are not drawn instanced: this graphics driver has no"
                        + " OpenGL 3.3 with base instance (" + GL11.glGetString(GL11.GL_VERSION) + ")");
            }
        }
        return available;
    }

    /^* Why instances are not used, or null while they are (or have not been tried yet). ^/
    static String unavailableReason() {
        return available || !initialized ? null : unavailableReason;
    }

    /^* Stops using instances for good, after a check found GL state the recorded boxes do not account for. ^/
    static void disable(String reason) {
        if (available) {
            System.out.println("[Ionium] entity models are no longer drawn instanced: " + reason);
        }
        initialized = true;
        available = false;
        unavailableReason = "stopped, see the log";
    }

    private static boolean init() {
        GLCapabilities caps = GL.getCapabilities();
        if (!caps.OpenGL33 || !(caps.OpenGL42 || caps.GL_ARB_base_instance)) {
            return false;
        }
        if (GL11.glGetInteger(GL20.GL_MAX_VERTEX_ATTRIBS) < ATTRIBUTES.length) {
            return false;
        }
        fogDistanceExtension = caps.GL_NV_fog_distance;

        int vertex = compile(GL20.GL_VERTEX_SHADER, VERTEX_SHADER);
        int fragment = compile(GL20.GL_FRAGMENT_SHADER, FRAGMENT_SHADER);
        program = GL20.glCreateProgram();
        GL20.glAttachShader(program, vertex);
        GL20.glAttachShader(program, fragment);
        for (int i = 0; i < ATTRIBUTES.length; i++) {
            GL20.glBindAttribLocation(program, i, ATTRIBUTES[i]);
        }
        GL20.glLinkProgram(program);
        GL20.glDeleteShader(vertex);
        GL20.glDeleteShader(fragment);
        if (GL20.glGetProgrami(program, GL20.GL_LINK_STATUS) != GL11.GL_TRUE) {
            String log = GL20.glGetProgramInfoLog(program);
            GL20.glDeleteProgram(program);
            throw new IllegalStateException("the shader did not link: " + log);
        }
        uniformUseLightmap = GL20.glGetUniformLocation(program, "u_UseLightmap");
        uniformFogMode = GL20.glGetUniformLocation(program, "u_FogMode");
        uniformFogRadial = GL20.glGetUniformLocation(program, "u_FogRadial");
        GL20.glUseProgram(program);
        GL20.glUniform1i(GL20.glGetUniformLocation(program, "u_Texture"), 0);
        GL20.glUniform1i(GL20.glGetUniformLocation(program, "u_Lightmap"), 1);
        GL20.glUseProgram(0);

        // The cube in vanilla vertex order, then the same with every face reversed.
        long cube = MemoryUtil.nmemAlloc(2L * VERTICES_PER_BOX * CUBE_STRIDE);
        long p = cube;
        for (int flipped = 0; flipped < 2; flipped++) {
            for (int face = 0; face < 6; face++) {
                for (int i = 0; i < 4; i++) {
                    int vertex4 = flipped == 0 ? i : 3 - i;
                    int[] corner = CORNERS[FACES[face][vertex4]];
                    MemoryUtil.memPutFloat(p, corner[0]);
                    MemoryUtil.memPutFloat(p + 4, corner[1]);
                    MemoryUtil.memPutFloat(p + 8, corner[2]);
                    MemoryUtil.memPutFloat(p + 12, face);
                    MemoryUtil.memPutFloat(p + 16, FACE_UV[vertex4][0]);
                    MemoryUtil.memPutFloat(p + 20, FACE_UV[vertex4][1]);
                    p += CUBE_STRIDE;
                }
            }
        }

        cubeBuffer = GL15.glGenBuffers();
        GL15.glBindBuffer(GL15.GL_ARRAY_BUFFER, cubeBuffer);
        GL15.nglBufferData(GL15.GL_ARRAY_BUFFER, 2L * VERTICES_PER_BOX * CUBE_STRIDE, cube, GL15.GL_STATIC_DRAW);
        MemoryUtil.nmemFree(cube);

        for (int i = 0; i < RING; i++) {
            vertexArrays[i] = GL30.glGenVertexArrays();
            instanceBuffers[i] = GL15.glGenBuffers();
            GL30.glBindVertexArray(vertexArrays[i]);
            GL15.glBindBuffer(GL15.GL_ARRAY_BUFFER, cubeBuffer);
            GL20.glVertexAttribPointer(0, 3, GL11.GL_FLOAT, false, CUBE_STRIDE, 0L);
            GL20.glVertexAttribPointer(1, 3, GL11.GL_FLOAT, false, CUBE_STRIDE, 12L);
            GL20.glEnableVertexAttribArray(0);
            GL20.glEnableVertexAttribArray(1);

            GL15.glBindBuffer(GL15.GL_ARRAY_BUFFER, instanceBuffers[i]);
            int attribute = 2;
            for (int row = 0; row < 3; row++) {
                instanceAttribute(attribute++, 4, GL11.GL_FLOAT, false, row * 16L);
            }
            for (int face = 0; face < 6; face++) {
                instanceAttribute(attribute++, 4, GL11.GL_FLOAT, false, OFFSET_UV + face * 16L);
            }
            instanceAttribute(attribute++, 4, GL11.GL_UNSIGNED_BYTE, true, OFFSET_COLOR);
            instanceAttribute(attribute++, 4, GL11.GL_UNSIGNED_SHORT, true, OFFSET_SHADE_A);
            instanceAttribute(attribute++, 4, GL11.GL_UNSIGNED_SHORT, true, OFFSET_SHADE_B);
            instanceAttribute(attribute++, 3, GL11.GL_FLOAT, false, OFFSET_TEXTURE_MATRIX);
            instanceAttribute(attribute, 3, GL11.GL_FLOAT, false, OFFSET_TEXTURE_MATRIX + 12L);
        }

        GL30.glBindVertexArray(0);
        GL15.glBindBuffer(GL15.GL_ARRAY_BUFFER, 0);
        checkFogDistance();
        return true;
    }

    private static void instanceAttribute(int index, int size, int type, boolean normalized, long offset) {
        GL20.glVertexAttribPointer(index, size, type, normalized, STRIDE, offset);
        GL20.glEnableVertexAttribArray(index);
        GL33.glVertexAttribDivisor(index, 1);
    }

    private static int compile(int type, String source) {
        int shader = GL20.glCreateShader(type);
        GL20.glShaderSource(shader, source);
        GL20.glCompileShader(shader);
        if (GL20.glGetShaderi(shader, GL20.GL_COMPILE_STATUS) != GL11.GL_TRUE) {
            String log = GL20.glGetShaderInfoLog(shader);
            GL20.glDeleteShader(shader);
            throw new IllegalStateException("the shader did not compile: " + log);
        }
        return shader;
    }

    /^*
     * Fixed-function fog measures the distance along the view axis unless the game asked for the real distance
     * through NV_fog_distance, which vanilla does where the driver offers it. Read which one is in effect; called
     * about once a second, because glGet makes the driver wait.
     ^/
    static void checkFogDistance() {
        fogRadial = fogDistanceExtension && GL11.glGetInteger(GL_FOG_DISTANCE_MODE_NV) == GL_EYE_RADIAL_NV;
    }

    /^* Hands the instances of one flush to the driver, in the buffer that was used longest ago. ^/
    static void upload(long address, long bytes) {
        current = (current + 1) % RING;
        GL15.glBindBuffer(GL15.GL_ARRAY_BUFFER, instanceBuffers[current]);
        if (bytes > instanceCapacity[current]) {
            long capacity = Math.max(bytes + bytes / 2, 1L << 16);
            GL15.nglBufferData(GL15.GL_ARRAY_BUFFER, capacity, 0L, GL15.GL_STREAM_DRAW);
            instanceCapacity[current] = capacity;
        }
        GL15.nglBufferSubData(GL15.GL_ARRAY_BUFFER, 0L, bytes, address);
        GL15.glBindBuffer(GL15.GL_ARRAY_BUFFER, 0);
    }

    /^* Switches to the shader and the instance arrays; a no-op while they are bound. ^/
    static void bind() {
        if (bound) {
            return;
        }
        bound = true;
        boundLightmap = -1;
        GL20.glUseProgram(program);
        GL30.glBindVertexArray(vertexArrays[current]);
        int fogMode = 0;
        if (GLStateManagerFogService.fogEnabled) {
            switch (GLStateManagerFogService.fogMode) {
                case GL11.GL_LINEAR -> fogMode = 1;
                case GL11.GL_EXP -> fogMode = 2;
                default -> fogMode = 3;
            }
        }
        GL20.glUniform1i(uniformFogMode, fogMode);
        GL20.glUniform1f(uniformFogRadial, fogRadial ? 1.0F : 0.0F);
    }

    /^* Back to the fixed-function pipeline and the default vertex arrays. ^/
    static void unbind() {
        if (!bound) {
            return;
        }
        bound = false;
        GL30.glBindVertexArray(0);
        GL20.glUseProgram(0);
    }

    /^* Draws a run of instances; mirrored boxes use the reversed cube. The GL state of the batch is set by the caller. ^/
    static void draw(int firstInstance, int count, boolean mirrored, boolean lightmap) {
        int useLightmap = lightmap ? 1 : 0;
        if (boundLightmap != useLightmap) {
            boundLightmap = useLightmap;
            GL20.glUniform1f(uniformUseLightmap, useLightmap);
        }
        GL42.glDrawArraysInstancedBaseInstance(GL11.GL_QUADS, mirrored ? VERTICES_PER_BOX : 0, VERTICES_PER_BOX, count, firstInstance);
    }
}
*///?}
