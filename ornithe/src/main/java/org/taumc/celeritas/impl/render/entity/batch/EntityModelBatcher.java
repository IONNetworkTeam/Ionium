package org.taumc.celeritas.impl.render.entity.batch;

//? if >=1.8 {
/*import com.mojang.blaze3d.platform.GLX;
import com.mojang.blaze3d.platform.GlStateManager;
import net.minecraft.client.render.entity.EntityRenderer;
import net.minecraft.client.render.model.Box;
import net.minecraft.client.render.model.ModelPart;
import net.minecraft.client.render.model.Quad;
import net.minecraft.client.render.model.Vertex;
import net.minecraft.client.render.entity.LivingEntityRenderer;
import net.minecraft.client.render.entity.PlayerRenderer;
import net.minecraft.entity.Entity;
import net.minecraft.entity.living.LivingEntity;
import net.minecraft.util.math.Vec3d;
import org.joml.Matrix3f;
import org.joml.Matrix4f;
import org.lwjgl.opengl.GL11;
import org.lwjgl.opengl.GL15;
import org.lwjgl.system.MemoryUtil;
import org.taumc.celeritas.mixin.core.BoxAccessor;
import org.taumc.celeritas.mixin.core.EntityRendererInvoker;
import org.taumc.celeritas.mixin.core.QuadAccessor;

import java.nio.ByteBuffer;
import java.nio.FloatBuffer;
import java.util.ArrayList;
import java.util.List;

/^*
 * Draws the box models of entities (mobs, players, armor) in a few large draw calls instead of thousands of display
 * lists.
 *
 * Vanilla draws every model part by moving the GL matrix and calling the display list of the part, one draw call
 * per part per entity, several for each layer on top (armor, saddles, wool, skin overlays). With a few hundred mobs or
 * a crowded server lobby those draws are a large part of the frame, mostly for the driver and the GPU.
 *
 * While the entity pass runs, a part draw is recorded instead: the part transform that vanilla would apply to the GL
 * matrix is applied in Java to the current modelview (read once per entity and kept while only GlStateManager touches
 * it), and the vertices of its boxes are written in eye space, with eye-space normals, the current colour and the
 * lightmap coordinates of the entity. Parts recorded under the same texture and GL state form a batch. Batches are
 * drawn with the fixed-function pipeline under an identity modelview, which yields the same lighting, fog and lightmap
 * as vanilla because those are all computed in eye space.
 *
 * Drawing later than vanilla is only safe for opaque, depth-tested draws. So before any draw that blends, skips the
 * depth test or depends on depth already written (the enchantment glint, spider eyes, invisible players), and before
 * the lights or the fog change, the batches are drawn first; vanilla order is kept for everything that depends on it.
 * Name tags, which would otherwise interrupt the batches once per entity, are drawn after them at the end of the pass.
 *
 * Where the graphics card can do it, a box is not written out as 24 vertices but recorded as one instance of a
 * unit cube, see {@link BoxInstanceRenderer}. That is what makes batching pay off for players, whose models have too
 * many boxes to transform and upload every frame; without it players are left to vanilla.
 *
 * Only vanilla renderer and layer classes are recorded. Parts drawn under state a batch does not carry (texture
 * generation, the hurt colour) are drawn by vanilla.
 ^/
public final class EntityModelBatcher {
    // position 3 floats, texture 2 floats, colour 4 bytes, normal 3 floats, lightmap 2 shorts
    private static final int STRIDE = 40;
    private static final int OFFSET_UV = 12;
    private static final int OFFSET_COLOR = 20;
    private static final int OFFSET_NORMAL = 24;
    private static final int OFFSET_LIGHTMAP = 36;

    private static final ClassValue<Boolean> VANILLA = new ClassValue<>() {
        @Override
        protected Boolean computeValue(Class<?> type) {
            return type.getName().startsWith("net.minecraft.");
        }
    };

    /^*
     * -Dionium.debug.skip=nametags,items,shadows,entities,models leaves those out of the picture, to measure what
     * each of them costs. For measuring only.
     ^/
    private static final String SKIP = "," + System.getProperty("ionium.debug.skip", "") + ",";
    public static final boolean SKIP_NAME_TAGS = SKIP.contains(",nametags,");
    public static final boolean SKIP_ITEMS = SKIP.contains(",items,");
    public static final boolean SKIP_SHADOWS = SKIP.contains(",shadows,");
    public static final boolean SKIP_ENTITIES = SKIP.contains(",entities,");
    public static final boolean SKIP_MODELS = SKIP.contains(",models,");

    /^* -Dionium.debug.batchStats=true prints what the batcher did every five seconds. ^/
    private static final boolean STATS = Boolean.getBoolean("ionium.debug.batchStats");
    private static final java.util.Map<String, Integer> FLUSH_REASONS = new java.util.HashMap<>();
    private static long statsStart, statsPasses, statsFlushes, statsVertices, statsInstances, statsLightReads;

    private static void countFlush() {
        StackTraceElement[] st = new Throwable().getStackTrace();
        StringBuilder sb = new StringBuilder();
        for (int i = 2; i < Math.min(st.length, 7); i++) {
            sb.append(st[i].getClassName().replaceAll(".*\\.", "")).append('.').append(st[i].getMethodName()).append('<');
        }
        FLUSH_REASONS.merge(sb.toString(), 1, Integer::sum);
        statsFlushes++;
        statsVertices += pendingVertices;
        statsInstances += pendingInstances;
    }

    private static void printStats() {
        statsPasses++;
        long now = System.nanoTime();
        if (statsStart == 0) {
            statsStart = now;
        } else if (now - statsStart > 5_000_000_000L) {
            System.out.println("[ionium-batch] passes " + statsPasses + " flushes/pass " + (statsFlushes / (double) statsPasses)
                    + " vertices/pass " + (statsVertices / statsPasses) + " instances/pass " + (statsInstances / statsPasses)
                    + " batches " + BATCHES.size() + " lightReads " + statsLightReads + " instancing " + instancing
                    + " reasons " + FLUSH_REASONS);
            FLUSH_REASONS.clear();
            statsPasses = statsFlushes = statsVertices = statsInstances = statsLightReads = 0;
            statsStart = now;
        }
    }

    // Lighting.turnOn: ambient light of the scene and the diffuse colour of both lights
    private static final float LIGHT_AMBIENT = 0.4F;
    private static final float LIGHT_DIFFUSE = 0.6F;

    private static final float[] AXIS_LIGHT0 = new float[3];
    private static final float[] AXIS_LIGHT1 = new float[3];

    /^* Boxes are recorded as instances; decided when a pass begins. ^/
    private static boolean instancing;
    /^* Set per recorded part: its boxes go out as instances, and whether those are lit. ^/
    private static boolean instancedNow, litNow;

    private static boolean passActive;
    private static boolean rendererAllowed;
    private static boolean layerAllowed = true;
    private static boolean overlayActive;
    private static boolean inShadow;
    /^* A model part is compiling its display list: GL calls now go into the list, so nothing may be drawn. ^/
    private static int compiling;

    private static final List<Batch> BATCHES = new ArrayList<>();
    private static Batch lastBatch;
    private static int pendingVertices;
    private static int pendingInstances;

    private static final List<NameTag> NAME_TAGS = new ArrayList<>();

    /^* Implemented by model parts through a mixin: the part keeps its mesh, built on its first draw. ^/
    public interface MeshHolder {
        Object celeritas$getMesh();

        void celeritas$setMesh(Object mesh);
    }

    private static final int MAX_IDLE_FLUSHES = 4096;

    private static final FloatBuffer MATRIX_BUFFER = MemoryUtil.memAllocFloat(16);
    private static final Matrix4f BASE = new Matrix4f();
    private static final Matrix4f[] STACK = new Matrix4f[16];
    /^*
     * The normal matrices that go with STACK: the inverse transpose of the modelview is worked out once per
     * modelview, and the rotations of the parts are applied to it like they are to the modelview (the inverse
     * transpose of a rotation is the rotation). NORMAL is the one of the part being written.
     ^/
    private static final Matrix3f[] NORMAL_STACK = new Matrix3f[16];
    private static Matrix3f NORMAL = new Matrix3f();
    private static int normalVersion = -1;
    private static final Matrix4f TEXTURE = new Matrix4f();
    private static final Matrix4f IDENTITY = new Matrix4f();
    private static int textureVersion = -1;
    private static boolean textureIdentity = true;

    private static int vbo;
    private static long staging;
    private static long stagingCapacity;
    private static long instanceStaging;
    private static long instanceStagingCapacity;

    /^* Once a second the modelview copy is checked against GL; if they ever differ, it is read every pass instead. ^/
    private static long lastModelviewCheck;
    private static boolean resyncEveryPass;

    static {
        for (int i = 0; i < STACK.length; i++) {
            STACK[i] = new Matrix4f();
            NORMAL_STACK[i] = new Matrix3f();
        }
    }

    private EntityModelBatcher() {
    }

    /^* How entity models are being drawn, for the F3 screen. ^/
    public static String describeMode() {
        if (!org.taumc.celeritas.impl.IoniumConfig.ENTITY_BATCHING) {
            return "vanilla";
        }
        if (!org.taumc.celeritas.impl.IoniumConfig.ENTITY_INSTANCING) {
            return "batched";
        }
        String reason = BoxInstanceRenderer.unavailableReason();
        return reason == null ? "instanced" : "batched (" + reason + ")";
    }

    // ---------------------------------------------------------------- pass control

    /^* Called before the entity loop of a render pass. ^/
    public static void beginPass() {
        passActive = org.taumc.celeritas.impl.IoniumConfig.ENTITY_BATCHING;
        if (!passActive) {
            return;
        }
        instancing = org.taumc.celeritas.impl.IoniumConfig.ENTITY_INSTANCING && BoxInstanceRenderer.isAvailable();
        if (STATS) {
            printStats();
        }
        // The copies follow every GlStateManager matrix call, and the camera setup loads the modelview fresh every
        // frame, so they are normally known here. Read them from GL only when they are not (a glGet makes the driver
        // wait for the GPU), and check the modelview against GL once a second in case something bypassed them.
        long now = System.nanoTime();
        boolean check = now - lastModelviewCheck > 1_000_000_000L;
        if (check) {
            lastModelviewCheck = now;
        }
        if (GlStateMirror.MODELVIEW.get() == null || resyncEveryPass) {
            resyncModelview();
        } else if (check && GlStateMirror.matrixMode == 5888) {
            MATRIX_BUFFER.clear();
            GL11.glGetFloatv(GL11.GL_MODELVIEW_MATRIX, MATRIX_BUFFER);
            if (!BASE.set(MATRIX_BUFFER).equals(GlStateMirror.MODELVIEW.get(), 2.0E-3F)) {
                System.out.println("[Ionium] the modelview changed behind GlStateManager; entity batching now reads it every pass");
                resyncEveryPass = true;
                GlStateMirror.MODELVIEW.set(BASE);
            }
        }
        if (check && instancing) {
            checkLighting();
        }
        if (GlStateMirror.TEXTURE0.get() == null && GlStateMirror.activeUnit == 0) {
            MATRIX_BUFFER.clear();
            GL11.glGetFloatv(GL11.GL_TEXTURE_MATRIX, MATRIX_BUFFER);
            GlStateMirror.TEXTURE0.set(TEXTURE.set(MATRIX_BUFFER));
            textureVersion = -1;
        }
    }

    /^* Called after the entity loop: draws the batches, then the deferred name tags. ^/
    public static void endPass() {
        passActive = false;
        rendererAllowed = false;
        flush();
        drawNameTags();
    }

    /^* Called around the draw of one entity with its renderer; only vanilla renderers are recorded. ^/
    public static void beginEntity(EntityRenderer<?> renderer) {
        // Players have too many boxes to write out as vertices every frame; they are only batched as instances.
        rendererAllowed = passActive && renderer != null && VANILLA.get(renderer.getClass())
                && (instancing || !(renderer instanceof PlayerRenderer));
        layerAllowed = true;
        overlayActive = false;
    }

    public static void endEntity(EntityRenderer<?> renderer) {
        if (renderer != null && !VANILLA.get(renderer.getClass())) {
            // A mod renderer may have moved the matrix with raw GL calls.
            resyncModelview();
        }
        rendererAllowed = false;
        overlayActive = false;
    }

    // Block entity renderers that draw nothing but box models under plain state. Signs draw text over their board
    // and beacons a blended beam, which would make the batches be drawn early for each of them; the spawner draws
    // an entity of any kind.
    private static final java.util.Set<Class<?>> BATCHED_BLOCK_ENTITY_RENDERERS = java.util.Set.of(
            net.minecraft.client.render.block.entity.ChestRenderer.class,
            net.minecraft.client.render.block.entity.EnderChestRenderer.class,
            net.minecraft.client.render.block.entity.SkullRenderer.class,
            net.minecraft.client.render.block.entity.BannerRenderer.class,
            net.minecraft.client.render.block.entity.EnchantingTableRenderer.class);

    /^* Called around the draw of one block entity with its renderer, inside a pass. ^/
    public static void beginBlockEntity(Object renderer) {
        rendererAllowed = passActive && renderer != null && org.taumc.celeritas.impl.IoniumConfig.BLOCK_ENTITY_BATCHING
                && BATCHED_BLOCK_ENTITY_RENDERERS.contains(renderer.getClass());
        layerAllowed = true;
        overlayActive = false;
    }

    public static void endBlockEntity(Object renderer) {
        if (renderer != null && !VANILLA.get(renderer.getClass())) {
            // A mod renderer may have moved the matrix with raw GL calls.
            resyncModelview();
        }
        rendererAllowed = false;
    }

    public static boolean enterLayer(Object layer) {
        boolean previous = layerAllowed;
        layerAllowed = previous && VANILLA.get(layer.getClass());
        return previous;
    }

    public static void exitLayer(boolean previous) {
        if (!layerAllowed) {
            // A mod layer may have moved the matrix with raw GL calls.
            resyncModelview();
        }
        layerAllowed = previous;
    }

    public static void setOverlayActive(boolean active) {
        if (active && !overlayActive) {
            // The overlay works through combiner state set right now; nothing recorded may be drawn under it.
            flush();
        }
        overlayActive = active;
    }

    public static void setInShadow(boolean shadow) {
        inShadow = shadow;
    }

    private static void resyncModelview() {
        if (GlStateMirror.matrixMode != 5888) {
            GlStateMirror.MODELVIEW.forget();
            return;
        }
        MATRIX_BUFFER.clear();
        GL11.glGetFloatv(GL11.GL_MODELVIEW_MATRIX, MATRIX_BUFFER);
        GlStateMirror.MODELVIEW.set(BASE.set(MATRIX_BUFFER));
    }

    // ---------------------------------------------------------------- lighting

    /^* Called before Lighting.turnOn points the two lights along the current modelview. ^/
    public static void onLightsOn(Vec3d light0, Vec3d light1) {
        flushVertices();
        Matrix4f modelview = GlStateMirror.MODELVIEW.get();
        if (modelview == null) {
            GlStateMirror.lightsKnown = false;
            return;
        }
        // glLight takes the direction through the modelview like a normal vector without translation.
        float x0 = (float) light0.x, y0 = (float) light0.y, z0 = (float) light0.z;
        float x1 = (float) light1.x, y1 = (float) light1.y, z1 = (float) light1.z;
        float ex0 = modelview.m00() * x0 + modelview.m10() * y0 + modelview.m20() * z0;
        float ey0 = modelview.m01() * x0 + modelview.m11() * y0 + modelview.m21() * z0;
        float ez0 = modelview.m02() * x0 + modelview.m12() * y0 + modelview.m22() * z0;
        float ex1 = modelview.m00() * x1 + modelview.m10() * y1 + modelview.m20() * z1;
        float ey1 = modelview.m01() * x1 + modelview.m11() * y1 + modelview.m21() * z1;
        float ez1 = modelview.m02() * x1 + modelview.m12() * y1 + modelview.m22() * z1;
        float len0 = (float) Math.sqrt(ex0 * ex0 + ey0 * ey0 + ez0 * ez0);
        float len1 = (float) Math.sqrt(ex1 * ex1 + ey1 * ey1 + ez1 * ez1);
        if (len0 == 0.0F || len1 == 0.0F) {
            GlStateMirror.lightsKnown = false;
            return;
        }
        GlStateMirror.setLights(ex0 / len0, ey0 / len0, ez0 / len0, ex1 / len1, ey1 / len1, ez1 / len1);
    }

    /^* Reads the light directions from GL; only when they were set in a way the copy could not follow. ^/
    private static void readLights() {
        statsLightReads++;
        float[] light = new float[6];
        for (int i = 0; i < 2; i++) {
            MATRIX_BUFFER.clear();
            GL11.glGetLightfv(GL11.GL_LIGHT0 + i, GL11.GL_POSITION, MATRIX_BUFFER);
            float x = MATRIX_BUFFER.get(0), y = MATRIX_BUFFER.get(1), z = MATRIX_BUFFER.get(2);
            float len = (float) Math.sqrt(x * x + y * y + z * z);
            if (len == 0.0F) {
                len = 1.0F;
            }
            light[i * 3] = x / len;
            light[i * 3 + 1] = y / len;
            light[i * 3 + 2] = z / len;
        }
        GlStateMirror.setLights(light[0], light[1], light[2], light[3], light[4], light[5]);
    }

    /^*
     * Once a second: is the lighting GL has still what the copy says? If not, something changes it past
     * GlStateManager, and the lighting of instances cannot be trusted; the batcher goes back to vertices.
     ^/
    private static void checkLighting() {
        BoxInstanceRenderer.checkFogDistance();
        if (GL11.glIsEnabled(GL11.GL_LIGHTING) != GlStateMirror.lightingGl) {
            BoxInstanceRenderer.disable("lighting was switched behind GlStateManager");
            instancing = false;
            return;
        }
        if (!GlStateMirror.lightingGl || !GlStateMirror.lightsKnown) {
            return;
        }
        float x0 = GlStateMirror.light0X, y0 = GlStateMirror.light0Y, z0 = GlStateMirror.light0Z;
        float x1 = GlStateMirror.light1X, y1 = GlStateMirror.light1Y, z1 = GlStateMirror.light1Z;
        readLights();
        statsLightReads--;
        float error = Math.abs(x0 - GlStateMirror.light0X) + Math.abs(y0 - GlStateMirror.light0Y) + Math.abs(z0 - GlStateMirror.light0Z)
                + Math.abs(x1 - GlStateMirror.light1X) + Math.abs(y1 - GlStateMirror.light1Y) + Math.abs(z1 - GlStateMirror.light1Z);
        MATRIX_BUFFER.clear();
        GL11.glGetLightfv(GL11.GL_LIGHT0, GL11.GL_DIFFUSE, MATRIX_BUFFER);
        float diffuse = MATRIX_BUFFER.get(0);
        MATRIX_BUFFER.clear();
        GL11.glGetFloatv(GL11.GL_LIGHT_MODEL_AMBIENT, MATRIX_BUFFER);
        float ambient = MATRIX_BUFFER.get(0);
        if (error > 6.0E-3F || Math.abs(diffuse - LIGHT_DIFFUSE) > 1.0E-3F || Math.abs(ambient - LIGHT_AMBIENT) > 1.0E-3F) {
            BoxInstanceRenderer.disable("the lights were changed behind GlStateManager");
            instancing = false;
        }
    }

    /^*
     * Decides whether the boxes of the part being recorded can go out as instances: when lit, only with the colour
     * as material, which is how vanilla lights entities.
     ^/
    private static boolean prepareInstancing() {
        if (!instancing) {
            return false;
        }
        litNow = GlStateMirror.lightingGl;
        if (litNow) {
            if (!GlStateMirror.colorMaterialGl) {
                return false;
            }
            if (!GlStateMirror.lightsKnown) {
                readLights();
            }
        }
        return true;
    }

    public static void beginCompile() {
        compiling++;
    }

    public static void endCompile() {
        compiling--;
    }

    // ---------------------------------------------------------------- recording

    /^* Records a part instead of drawing it; returns false when vanilla has to draw it. ^/
    public static boolean record(ModelPart part, float scale) {
        if (!rendererAllowed || !layerAllowed || overlayActive || !canRecordUnderCurrentState()) {
            return false;
        }
        if (part.invisible || !part.visible || SKIP_MODELS) {
            return true;
        }
        Matrix4f modelview = GlStateMirror.MODELVIEW.get();
        if (modelview == null) {
            MATRIX_BUFFER.clear();
            GL11.glGetFloatv(GL11.GL_MODELVIEW_MATRIX, MATRIX_BUFFER);
            BASE.set(MATRIX_BUFFER);
            GlStateMirror.MODELVIEW.set(BASE);
        } else {
            BASE.set(modelview);
        }

        // The enchantment glint and the creeper charge scroll texture unit 0; bake its matrix into the UVs.
        Matrix4f texture = GlStateMirror.TEXTURE0.get();
        if (texture == null) {
            MATRIX_BUFFER.clear();
            GL11.glGetFloatv(GL11.GL_TEXTURE_MATRIX, MATRIX_BUFFER);
            TEXTURE.set(MATRIX_BUFFER);
            GlStateMirror.TEXTURE0.set(TEXTURE);
            textureVersion = -1;
        }
        if (textureVersion != GlStateMirror.TEXTURE0.version) {
            TEXTURE.set(GlStateMirror.TEXTURE0.get());
            textureIdentity = TEXTURE.equals(IDENTITY, 0.0F);
            textureVersion = GlStateMirror.TEXTURE0.version;
        }

        Batch batch = batchForCurrentState();
        int color = (Math.round(GlStateMirror.alpha * 255.0F) << 24) | (Math.round(GlStateMirror.blue * 255.0F) << 16)
                | (Math.round(GlStateMirror.green * 255.0F) << 8) | Math.round(GlStateMirror.red * 255.0F);
        short lightU = (short) GlStateMirror.lightmapU;
        short lightV = (short) GlStateMirror.lightmapV;
        instancedNow = prepareInstancing();
        STACK[0].set(BASE);
        // The parts of a model are drawn one after the other under the same modelview.
        if (normalVersion != GlStateMirror.MODELVIEW.version) {
            BASE.normal(NORMAL_STACK[0]);
            normalVersion = GlStateMirror.MODELVIEW.version;
        }
        recordPart(part, scale, 0, batch, color, lightU, lightV);
        return true;
    }

    private static boolean canRecordUnderCurrentState() {
        // Blending, the depth function and the depth mask are part of the batch key; blended batches are drawn
        // after the opaque ones, so a glint or the eyes of a spider land on the geometry they were drawn over.
        return compiling == 0
                && GlStateMirror.matrixMode == 5888
                && GlStateMirror.depthTest
                && GlStateMirror.activeUnit == 0
                && GlStateMirror.textureEnabled[0]
                && GlStateMirror.boundTexture[0] != 0
                && !GlStateMirror.polygonOffset
                && !GlStateMirror.colorLogicOp
                && GlStateMirror.texGenEnabled == 0
                && GlStateMirror.colorMaskAll
                && GlStateMirror.red >= 0.0F;
    }

    /^* The transform of ModelPart.render, applied to STACK[depth], then the boxes and the children. ^/
    private static void recordPart(ModelPart part, float scale, int depth, Batch batch, int color, short lightU, short lightV) {
        if (part.invisible || !part.visible) {
            return;
        }
        if (depth + 1 >= STACK.length) {
            return;
        }
        Matrix4f m = STACK[depth + 1].set(STACK[depth]);
        Matrix3f n = NORMAL_STACK[depth + 1].set(NORMAL_STACK[depth]);
        if (part.translateX != 0.0F || part.translateY != 0.0F || part.translateZ != 0.0F) {
            m.translate(part.translateX, part.translateY, part.translateZ);
        }
        if (part.rotationX != 0.0F || part.rotationY != 0.0F || part.rotationZ != 0.0F) {
            m.translate(part.pivotX * scale, part.pivotY * scale, part.pivotZ * scale);
            if (part.rotationZ != 0.0F) {
                float angle = radians(part.rotationZ);
                m.rotateZ(angle);
                n.rotateZ(angle);
            }
            if (part.rotationY != 0.0F) {
                float angle = radians(part.rotationY);
                m.rotateY(angle);
                n.rotateY(angle);
            }
            if (part.rotationX != 0.0F) {
                float angle = radians(part.rotationX);
                m.rotateX(angle);
                n.rotateX(angle);
            }
        } else if (part.pivotX != 0.0F || part.pivotY != 0.0F || part.pivotZ != 0.0F) {
            m.translate(part.pivotX * scale, part.pivotY * scale, part.pivotZ * scale);
        }

        NORMAL = n;
        PartMesh mesh = (PartMesh) ((MeshHolder) part).celeritas$getMesh();
        if (mesh == null) {
            // Like the display list, the mesh is built with the scale of the first draw and kept.
            mesh = new PartMesh(part, scale);
            ((MeshHolder) part).celeritas$setMesh(mesh);
        }
        if (instancedNow) {
            // Boxes of the vanilla shape as instances, anything else as vertices.
            if (mesh.boxes.length > 0) {
                emitBoxes(batch, mesh, m, color, lightU, lightV);
            }
            if (mesh.otherVertexCount > 0) {
                emit(batch, mesh, mesh.otherVertexCount, m, color, lightU, lightV);
            }
        } else if (mesh.vertexCount > 0) {
            emit(batch, mesh, mesh.vertexCount, m, color, lightU, lightV);
        }
        List<ModelPart> children = part.children;
        if (children != null) {
            for (int i = 0; i < children.size(); i++) {
                recordPart(children.get(i), scale, depth + 1, batch, color, lightU, lightV);
            }
        }
    }

    /^* Vanilla turns radians into degrees for glRotatef, which turns them back; do the same round trip. ^/
    private static float radians(float angle) {
        return (float) Math.toRadians(angle * (180.0F / (float) Math.PI));
    }

    /^* Records the boxes of a part as cube instances: the box transform, texture rectangles and face brightness. ^/
    private static void emitBoxes(Batch batch, PartMesh mesh, Matrix4f m, int color, short lightU, short lightV) {
        boolean lit = litNow;
        boolean normalize = GlStateMirror.normalize;
        float rescale = 1.0F;
        Matrix3f NORMAL = EntityModelBatcher.NORMAL;
        if (lit) {
            // The normal transform of the fixed-function pipeline, see emit.
            if (GlStateMirror.rescaleNormal) {
                float len = (float) Math.sqrt(NORMAL.m20 * NORMAL.m20 + NORMAL.m21 * NORMAL.m21 + NORMAL.m22 * NORMAL.m22);
                rescale = len == 0.0F ? 1.0F : 1.0F / len;
            }
        }
        float light0 = GlStateMirror.light0Gl ? LIGHT_DIFFUSE : 0.0F;
        float light1 = GlStateMirror.light1Gl ? LIGHT_DIFFUSE : 0.0F;
        float m00 = m.m00(), m01 = m.m01(), m02 = m.m02();
        float m10 = m.m10(), m11 = m.m11(), m12 = m.m12();
        float m20 = m.m20(), m21 = m.m21(), m22 = m.m22();
        float m30 = m.m30(), m31 = m.m31(), m32 = m.m32();
        float t00 = 1.0F, t10 = 0.0F, t30 = 0.0F, t01 = 0.0F, t11 = 1.0F, t31 = 0.0F;
        if (!textureIdentity) {
            t00 = TEXTURE.m00();
            t10 = TEXTURE.m10();
            t30 = TEXTURE.m30();
            t01 = TEXTURE.m01();
            t11 = TEXTURE.m11();
            t31 = TEXTURE.m31();
        }

        BoxMesh[] boxes = mesh.boxes;
        for (BoxMesh box : boxes) {
            long p = (box.mirrored ? batch.mirrored : batch.instances).reserve(1);
            float ox = box.originX, oy = box.originY, oz = box.originZ;
            float sx = box.sizeX, sy = box.sizeY, sz = box.sizeZ;
            // Rows of the modelview times the box: a unit cube corner goes straight to eye space.
            MemoryUtil.memPutFloat(p, m00 * sx);
            MemoryUtil.memPutFloat(p + 4, m10 * sy);
            MemoryUtil.memPutFloat(p + 8, m20 * sz);
            MemoryUtil.memPutFloat(p + 12, m00 * ox + m10 * oy + m20 * oz + m30);
            MemoryUtil.memPutFloat(p + 16, m01 * sx);
            MemoryUtil.memPutFloat(p + 20, m11 * sy);
            MemoryUtil.memPutFloat(p + 24, m21 * sz);
            MemoryUtil.memPutFloat(p + 28, m01 * ox + m11 * oy + m21 * oz + m31);
            MemoryUtil.memPutFloat(p + 32, m02 * sx);
            MemoryUtil.memPutFloat(p + 36, m12 * sy);
            MemoryUtil.memPutFloat(p + 40, m22 * sz);
            MemoryUtil.memPutFloat(p + 44, m02 * ox + m12 * oy + m22 * oz + m32);
            float[] uv = box.uvs;
            for (int i = 0; i < 24; i++) {
                MemoryUtil.memPutFloat(p + BoxInstanceRenderer.OFFSET_UV + i * 4L, uv[i]);
            }
            MemoryUtil.memPutInt(p + BoxInstanceRenderer.OFFSET_COLOR, color);
            MemoryUtil.memPutShort(p + BoxInstanceRenderer.OFFSET_SHADE_A + 6, lightU);
            MemoryUtil.memPutShort(p + BoxInstanceRenderer.OFFSET_SHADE_B + 6, lightV);
            // The two rows of the texture matrix that reach a two-dimensional texture coordinate.
            MemoryUtil.memPutFloat(p + BoxInstanceRenderer.OFFSET_TEXTURE_MATRIX, t00);
            MemoryUtil.memPutFloat(p + BoxInstanceRenderer.OFFSET_TEXTURE_MATRIX + 4, t10);
            MemoryUtil.memPutFloat(p + BoxInstanceRenderer.OFFSET_TEXTURE_MATRIX + 8, t30);
            MemoryUtil.memPutFloat(p + BoxInstanceRenderer.OFFSET_TEXTURE_MATRIX + 12, t01);
            MemoryUtil.memPutFloat(p + BoxInstanceRenderer.OFFSET_TEXTURE_MATRIX + 16, t11);
            MemoryUtil.memPutFloat(p + BoxInstanceRenderer.OFFSET_TEXTURE_MATRIX + 20, t31);
            float[] nrm = box.normals;
            if (lit && box.axisNormals && !normalize) {
                // The six normals are the three axes and their opposites: transform three, light six.
                for (int axis = 0; axis < 3; axis++) {
                    float tx, ty, tz;
                    if (axis == 0) {
                        tx = NORMAL.m00; ty = NORMAL.m01; tz = NORMAL.m02;
                    } else if (axis == 1) {
                        tx = NORMAL.m10; ty = NORMAL.m11; tz = NORMAL.m12;
                    } else {
                        tx = NORMAL.m20; ty = NORMAL.m21; tz = NORMAL.m22;
                    }
                    AXIS_LIGHT0[axis] = (tx * GlStateMirror.light0X + ty * GlStateMirror.light0Y + tz * GlStateMirror.light0Z) * rescale;
                    AXIS_LIGHT1[axis] = (tx * GlStateMirror.light1X + ty * GlStateMirror.light1Y + tz * GlStateMirror.light1Z) * rescale;
                }
                for (int face = 0; face < 6; face++) {
                    int axis = box.faceAxis[face];
                    float sign = box.faceSign[face];
                    float brightness = LIGHT_AMBIENT + light0 * Math.max(0.0F, sign * AXIS_LIGHT0[axis]) + light1 * Math.max(0.0F, sign * AXIS_LIGHT1[axis]);
                    int stored = (int) (brightness * BoxInstanceRenderer.BRIGHTNESS_ONE + 0.5F);
                    long at = face < 3 ? BoxInstanceRenderer.OFFSET_SHADE_A + face * 2L : BoxInstanceRenderer.OFFSET_SHADE_B + (face - 3) * 2L;
                    MemoryUtil.memPutShort(p + at, (short) Math.min(stored, 65535));
                }
                continue;
            }
            for (int face = 0; face < 6; face++) {
                float brightness = 1.0F;
                if (lit) {
                    float nx = nrm[face * 3], ny = nrm[face * 3 + 1], nz = nrm[face * 3 + 2];
                    float tx = (NORMAL.m00 * nx + NORMAL.m10 * ny + NORMAL.m20 * nz) * rescale;
                    float ty = (NORMAL.m01 * nx + NORMAL.m11 * ny + NORMAL.m21 * nz) * rescale;
                    float tz = (NORMAL.m02 * nx + NORMAL.m12 * ny + NORMAL.m22 * nz) * rescale;
                    if (normalize) {
                        float len = (float) Math.sqrt(tx * tx + ty * ty + tz * tz);
                        if (len != 0.0F) {
                            tx /= len;
                            ty /= len;
                            tz /= len;
                        }
                    }
                    // Fixed-function lighting with the colour as ambient and diffuse material; the colour itself
                    // is multiplied in, and the result clamped, in the shader.
                    brightness = LIGHT_AMBIENT
                            + light0 * Math.max(0.0F, tx * GlStateMirror.light0X + ty * GlStateMirror.light0Y + tz * GlStateMirror.light0Z)
                            + light1 * Math.max(0.0F, tx * GlStateMirror.light1X + ty * GlStateMirror.light1Y + tz * GlStateMirror.light1Z);
                }
                int stored = (int) (brightness * BoxInstanceRenderer.BRIGHTNESS_ONE + 0.5F);
                // three faces in each group of shorts, the fourth short is a lightmap coordinate
                long at = face < 3 ? BoxInstanceRenderer.OFFSET_SHADE_A + face * 2L : BoxInstanceRenderer.OFFSET_SHADE_B + (face - 3) * 2L;
                MemoryUtil.memPutShort(p + at, (short) Math.min(stored, 65535));
            }
        }
        pendingInstances += boxes.length;
    }

    /^* Writes out the first {@code count} vertices of a part, transformed to eye space. ^/
    private static void emit(Batch batch, PartMesh mesh, int count, Matrix4f m, int color, short lightU, short lightV) {
        // GL transforms normals with the inverse transpose of the modelview, then GL_RESCALE_NORMAL scales them by
        // the length of the third row of the inverse (exact for the uniform scales entities use) and GL_NORMALIZE
        // normalises them. The batch is drawn with both off, so apply them here.
        Matrix3f NORMAL = EntityModelBatcher.NORMAL;
        float rescale = 1.0F;
        if (GlStateMirror.rescaleNormal) {
            float len = (float) Math.sqrt(NORMAL.m20 * NORMAL.m20 + NORMAL.m21 * NORMAL.m21 + NORMAL.m22 * NORMAL.m22);
            rescale = len == 0.0F ? 1.0F : 1.0F / len;
        }
        boolean normalize = GlStateMirror.normalize;
        boolean textured = !textureIdentity;
        Matrix4f t = TEXTURE;

        long address = batch.vertices.reserve(count);
        float[] pos = mesh.positions;
        float[] uv = mesh.uvs;
        float[] nrm = mesh.normals;
        for (int i = 0; i < count; i++) {
            float x = pos[i * 3], y = pos[i * 3 + 1], z = pos[i * 3 + 2];
            float ex = m.m00() * x + m.m10() * y + m.m20() * z + m.m30();
            float ey = m.m01() * x + m.m11() * y + m.m21() * z + m.m31();
            float ez = m.m02() * x + m.m12() * y + m.m22() * z + m.m32();
            float nx = nrm[i * 3], ny = nrm[i * 3 + 1], nz = nrm[i * 3 + 2];
            float tx = (NORMAL.m00 * nx + NORMAL.m10 * ny + NORMAL.m20 * nz) * rescale;
            float ty = (NORMAL.m01 * nx + NORMAL.m11 * ny + NORMAL.m21 * nz) * rescale;
            float tz = (NORMAL.m02 * nx + NORMAL.m12 * ny + NORMAL.m22 * nz) * rescale;
            if (normalize) {
                float len = (float) Math.sqrt(tx * tx + ty * ty + tz * tz);
                if (len != 0.0F) {
                    tx /= len;
                    ty /= len;
                    tz /= len;
                }
            }
            long v = address + (long) i * STRIDE;
            MemoryUtil.memPutFloat(v, ex);
            MemoryUtil.memPutFloat(v + 4, ey);
            MemoryUtil.memPutFloat(v + 8, ez);
            float u = uv[i * 2], w = uv[i * 2 + 1];
            if (textured) {
                float tu = t.m00() * u + t.m10() * w + t.m30();
                w = t.m01() * u + t.m11() * w + t.m31();
                u = tu;
            }
            MemoryUtil.memPutFloat(v + OFFSET_UV, u);
            MemoryUtil.memPutFloat(v + OFFSET_UV + 4, w);
            MemoryUtil.memPutInt(v + OFFSET_COLOR, color);
            MemoryUtil.memPutFloat(v + OFFSET_NORMAL, tx);
            MemoryUtil.memPutFloat(v + OFFSET_NORMAL + 4, ty);
            MemoryUtil.memPutFloat(v + OFFSET_NORMAL + 8, tz);
            MemoryUtil.memPutShort(v + OFFSET_LIGHTMAP, lightU);
            MemoryUtil.memPutShort(v + OFFSET_LIGHTMAP + 2, lightV);
        }
        pendingVertices += count;
    }

    private static Batch batchForCurrentState() {
        Batch last = lastBatch;
        if (last != null && last.matchesCurrentState()) {
            return last;
        }
        for (int i = 0; i < BATCHES.size(); i++) {
            Batch batch = BATCHES.get(i);
            if (batch.matchesCurrentState()) {
                lastBatch = batch;
                return batch;
            }
        }
        Batch batch = new Batch();
        BATCHES.add(batch);
        lastBatch = batch;
        return batch;
    }

    // ---------------------------------------------------------------- ordering

    /^*
     * Called before any draw that does not go through the batches. Opaque depth-tested draws may land before the
     * batched models (the depth test sorts them out); anything else has to see them, so they are drawn first.
     ^/
    public static void beforeImmediateDraw() {
        if ((pendingVertices | pendingInstances) == 0 || inShadow || compiling != 0) {
            return;
        }
        if (GlStateMirror.depthTest && GlStateMirror.depthFunc == 514) {
            // GL_EQUAL only touches pixels of geometry drawn at exactly that depth. Batched geometry has its glint
            // batched too, so this is the glint of something drawn directly, like a held item.
            return;
        }
        if (!GlStateMirror.depthTest || !GlStateMirror.depthMask
                || (GlStateMirror.depthFunc != 515 && GlStateMirror.depthFunc != 513) || !GlStateMirror.colorMaskAll) {
            flush();
            return;
        }
        // Vanilla draws held and dropped items with blending on but alpha-tested and writing depth, like cutout
        // geometry. Only their rare semi-transparent pixels (stained glass, ice) could show the background instead of
        // a batched model behind them, the same kind of ordering vanilla has between entities. Other blended draws
        // that write depth without an alpha test are treated as translucent.
        if (GlStateMirror.blend && !(GlStateMirror.alphaTest && GlStateMirror.alphaFunc == 516 && GlStateMirror.alphaRef >= 0.1F)) {
            flush();
        }
    }

    public static boolean deferNameTag(EntityRenderer<?> renderer, Entity entity, String name, double dx, double dy, double dz, int distance) {
        if (!passActive) {
            return false;
        }
        NAME_TAGS.add(new NameTag(renderer, entity, name, dx, dy, dz, distance, GlStateMirror.lightmapU, GlStateMirror.lightmapV));
        return true;
    }

    /^* The name tag of a living entity as a whole, with the checks and events vanilla runs for it. ^/
    public static boolean deferLivingNameTag(LivingEntityRenderer<?> renderer, LivingEntity entity, double dx, double dy, double dz) {
        if (!passActive) {
            return false;
        }
        NAME_TAGS.add(new NameTag(renderer, entity, null, dx, dy, dz, 0, GlStateMirror.lightmapU, GlStateMirror.lightmapV));
        return true;
    }

    @SuppressWarnings({"unchecked", "rawtypes"})
    private static void drawNameTags() {
        if (NAME_TAGS.isEmpty()) {
            return;
        }
        if (SKIP_NAME_TAGS) {
            NAME_TAGS.clear();
            return;
        }
        float lightU = GlStateMirror.lightmapU, lightV = GlStateMirror.lightmapV;
        for (int i = 0; i < NAME_TAGS.size(); i++) {
            NameTag tag = NAME_TAGS.get(i);
            GLX.multiTexCoord2f(GLX.GL_TEXTURE1, tag.lightU, tag.lightV);
            if (tag.name == null) {
                ((LivingEntityRenderer) tag.renderer).renderNameTag((LivingEntity) tag.entity, tag.dx, tag.dy, tag.dz);
            } else {
                ((EntityRendererInvoker) tag.renderer).celeritas$renderNameTag(tag.entity, tag.name, tag.dx, tag.dy, tag.dz, tag.distance);
            }
        }
        NAME_TAGS.clear();
        GLX.multiTexCoord2f(GLX.GL_TEXTURE1, lightU, lightV);
    }

    // ---------------------------------------------------------------- drawing

    /^* Draws what is recorded if any of it is written-out vertices, which depend on the lights GL has right now. ^/
    public static void flushVertices() {
        if (pendingVertices != 0) {
            flush();
        }
    }

    /^* Draws every recorded batch and restores the GL state it found. Cheap when nothing is recorded. ^/
    public static void flush() {
        if ((pendingVertices | pendingInstances) == 0 || compiling != 0) {
            return;
        }
        if (STATS) {
            countFlush();
        }
        int totalVertices = pendingVertices;
        int totalInstances = pendingInstances;
        pendingVertices = 0;
        pendingInstances = 0;
        lastBatch = null;

        // Gather the batches into one staging block and upload it with a single glBufferData: that hands the driver
        // fresh storage every time, so it never waits for the GPU to finish reading the previous flush (writing into a
        // buffer still in use with glBufferSubData did, and cost more than the batching saved).
        if (totalInstances > 0) {
            long bytes = (long) totalInstances * BoxInstanceRenderer.STRIDE;
            if (bytes > instanceStagingCapacity) {
                instanceStagingCapacity = Math.max(bytes, Math.max(1L << 18, instanceStagingCapacity * 2));
                instanceStaging = instanceStaging == 0L ? MemoryUtil.nmemAlloc(instanceStagingCapacity) : MemoryUtil.nmemRealloc(instanceStaging, instanceStagingCapacity);
            }
            int first = 0;
            for (int i = 0; i < BATCHES.size(); i++) {
                Batch batch = BATCHES.get(i);
                first = batch.instances.copyTo(instanceStaging, first);
                first = batch.mirrored.copyTo(instanceStaging, first);
            }
            BoxInstanceRenderer.upload(instanceStaging, bytes);
        }
        if (totalVertices > 0) {
            long bytes = (long) totalVertices * STRIDE;
            if (vbo == 0) {
                vbo = GL15.glGenBuffers();
            }
            if (bytes > stagingCapacity) {
                stagingCapacity = Math.max(bytes, Math.max(1L << 20, stagingCapacity * 2));
                staging = staging == 0L ? MemoryUtil.nmemAlloc(stagingCapacity) : MemoryUtil.nmemRealloc(staging, stagingCapacity);
            }
            int first = 0;
            for (int i = 0; i < BATCHES.size(); i++) {
                first = BATCHES.get(i).vertices.copyTo(staging, first);
            }
            GL15.glBindBuffer(GL15.GL_ARRAY_BUFFER, vbo);
            GL15.nglBufferData(GL15.GL_ARRAY_BUFFER, bytes, staging, GL15.GL_STREAM_DRAW);
        }

        // State the batches change, to put back afterwards.
        int activeUnit = GlStateMirror.activeUnit;
        int matrixMode = GlStateMirror.matrixMode;
        boolean alphaTest = GlStateMirror.alphaTest;
        int alphaFunc = GlStateMirror.alphaFunc;
        float alphaRef = GlStateMirror.alphaRef;
        // Lighting is switched on GL directly, past GlStateManager, whose idea of it can be out of step with GL
        // (see GlStateMirror.lightingGl); the batches carry what GL had when they were recorded.
        boolean lighting = GlStateMirror.lightingGl;
        boolean colorMaterial = GlStateMirror.colorMaterialGl;
        glLighting = lighting;
        glColorMaterial = colorMaterial;
        boolean depthTest = GlStateMirror.depthTest;
        int depthFunc = GlStateMirror.depthFunc;
        boolean depthMask = GlStateMirror.depthMask;
        boolean blend = GlStateMirror.blend;
        int blendSrc = GlStateMirror.blendSrc, blendDst = GlStateMirror.blendDst;
        int blendSrcAlpha = GlStateMirror.blendSrcAlpha, blendDstAlpha = GlStateMirror.blendDstAlpha;
        boolean cull = GlStateMirror.cull;
        int cullMode = GlStateMirror.cullMode;
        boolean polygonOffset = GlStateMirror.polygonOffset;
        boolean colorLogicOp = GlStateMirror.colorLogicOp;
        int texGen = GlStateMirror.texGenEnabled;
        boolean texture0 = GlStateMirror.textureEnabled[0];
        boolean texture1 = GlStateMirror.textureEnabled[1];
        int boundTexture0 = GlStateMirror.boundTexture[0];
        boolean normalize = GlStateMirror.normalize;
        boolean rescaleNormal = GlStateMirror.rescaleNormal;
        int shadeModel = GlStateMirror.shadeModel;
        float red = GlStateMirror.red, green = GlStateMirror.green, blue = GlStateMirror.blue, alpha = GlStateMirror.alpha;
        float lightU = GlStateMirror.lightmapU, lightV = GlStateMirror.lightmapV;

        GlStateManager.activeTexture(GLX.GL_TEXTURE0);
        // A scrolled texture matrix (glint) must not reach the batches; the vertices are already in eye space.
        GlStateManager.matrixMode(GL11.GL_TEXTURE);
        GlStateManager.pushMatrix();
        GlStateManager.loadIdentity();
        GlStateManager.matrixMode(GL11.GL_MODELVIEW);
        GlStateManager.pushMatrix();
        GlStateManager.loadIdentity();

        GlStateManager.enableDepthTest();
        GlStateManager.disablePolygonOffset();
        GlStateManager.disableColorLogicOp();
        for (GlStateManager.TexGenMode mode : GlStateManager.TexGenMode.values()) {
            if ((texGen & (1 << mode.ordinal())) != 0) {
                GlStateManager.disableTexGen(mode);
            }
        }
        GlStateManager.disableNormalize();
        GlStateManager.disableRescaleNormal();
        GlStateManager.enableTexture();

        if (totalVertices > 0) {
            GL11.glVertexPointer(3, GL11.GL_FLOAT, STRIDE, 0L);
            GL11.glEnableClientState(GL11.GL_VERTEX_ARRAY);
            GL11.glTexCoordPointer(2, GL11.GL_FLOAT, STRIDE, OFFSET_UV);
            GL11.glEnableClientState(GL11.GL_TEXTURE_COORD_ARRAY);
            GL11.glColorPointer(4, GL11.GL_UNSIGNED_BYTE, STRIDE, OFFSET_COLOR);
            GL11.glEnableClientState(GL11.GL_COLOR_ARRAY);
            GL11.glNormalPointer(GL11.GL_FLOAT, STRIDE, OFFSET_NORMAL);
            GL11.glEnableClientState(GL11.GL_NORMAL_ARRAY);
            GLX.clientActiveTexture(GLX.GL_TEXTURE1);
            GL11.glTexCoordPointer(2, GL11.GL_SHORT, STRIDE, OFFSET_LIGHTMAP);
            GL11.glEnableClientState(GL11.GL_TEXTURE_COORD_ARRAY);
            GLX.clientActiveTexture(GLX.GL_TEXTURE0);
            GL15.glBindBuffer(GL15.GL_ARRAY_BUFFER, 0);
        }

        // Opaque batches first, then blended ones (glint, eyes, translucent players) over them.
        for (int phase = 0; phase < 2; phase++) {
            for (int i = 0; i < BATCHES.size(); i++) {
                Batch batch = BATCHES.get(i);
                if (batch.isEmpty() || batch.blend != (phase == 1)) {
                    continue;
                }
                batch.apply();
                if (batch.vertices.count > 0) {
                    BoxInstanceRenderer.unbind();
                    GL11.glDrawArrays(GL11.GL_QUADS, batch.vertices.first, batch.vertices.count);
                }
                if (batch.instances.count > 0 || batch.mirrored.count > 0) {
                    BoxInstanceRenderer.bind();
                    if (batch.instances.count > 0) {
                        BoxInstanceRenderer.draw(batch.instances.first, batch.instances.count, false, batch.lightmap);
                    }
                    if (batch.mirrored.count > 0) {
                        BoxInstanceRenderer.draw(batch.mirrored.first, batch.mirrored.count, true, batch.lightmap);
                    }
                }
            }
        }
        BoxInstanceRenderer.unbind();

        // Batches are kept from flush to flush for their buffers; drop the ones whose texture or state is gone.
        for (int i = BATCHES.size() - 1; i >= 0; i--) {
            Batch batch = BATCHES.get(i);
            if (batch.isEmpty()) {
                if (++batch.idleFlushes > MAX_IDLE_FLUSHES) {
                    batch.free();
                    BATCHES.remove(i);
                }
            } else {
                batch.idleFlushes = 0;
                batch.clear();
            }
        }

        if (totalVertices > 0) {
            GL11.glDisableClientState(GL11.GL_VERTEX_ARRAY);
            GL11.glDisableClientState(GL11.GL_TEXTURE_COORD_ARRAY);
            GL11.glDisableClientState(GL11.GL_COLOR_ARRAY);
            GL11.glDisableClientState(GL11.GL_NORMAL_ARRAY);
            GLX.clientActiveTexture(GLX.GL_TEXTURE1);
            GL11.glDisableClientState(GL11.GL_TEXTURE_COORD_ARRAY);
            GLX.clientActiveTexture(GLX.GL_TEXTURE0);
        }

        // Put everything back the way the caller had it.
        GlStateManager.activeTexture(GLX.GL_TEXTURE1);
        setTexture(texture1);
        GlStateManager.activeTexture(GLX.GL_TEXTURE0);
        GlStateManager.bindTexture(boundTexture0);
        setTexture(texture0);
        if (alphaTest) GlStateManager.enableAlphaTest(); else GlStateManager.disableAlphaTest();
        GlStateManager.alphaFunc(alphaFunc, alphaRef);
        setGlLighting(lighting, colorMaterial);
        if (depthTest) GlStateManager.enableDepthTest(); else GlStateManager.disableDepthTest();
        GlStateManager.depthFunc(depthFunc);
        GlStateManager.depthMask(depthMask);
        if (blend) GlStateManager.enableBlend(); else GlStateManager.disableBlend();
        setBlendFunc(blendSrc, blendDst, blendSrcAlpha, blendDstAlpha);
        if (cull) GlStateManager.enableCull(); else GlStateManager.disableCull();
        GlStateManager.cullFace(cullMode);
        if (polygonOffset) GlStateManager.enablePolygonOffset();
        if (colorLogicOp) GlStateManager.enableColorLogicOp();
        for (GlStateManager.TexGenMode mode : GlStateManager.TexGenMode.values()) {
            if ((texGen & (1 << mode.ordinal())) != 0) {
                GlStateManager.enableTexGen(mode);
            }
        }
        if (normalize) GlStateManager.enableNormalize();
        if (rescaleNormal) GlStateManager.enableRescaleNormal();
        GlStateManager.shadeModel(shadeModel);
        // The colour array leaves the current colour undefined; set it again if it was known.
        GlStateManager.clearColor();
        if (red >= 0.0F) {
            GlStateManager.color4f(red, green, blue, alpha);
        }
        GLX.multiTexCoord2f(GLX.GL_TEXTURE1, lightU, lightV);

        GlStateManager.popMatrix();
        GlStateManager.matrixMode(GL11.GL_TEXTURE);
        GlStateManager.popMatrix();
        GlStateManager.matrixMode(matrixMode);
        GlStateManager.activeTexture(GLX.GL_TEXTURE0 + activeUnit);
    }

    /^* What the flush in progress has set GL lighting and colour material to. ^/
    private static boolean glLighting, glColorMaterial;

    private static void setGlLighting(boolean lighting, boolean colorMaterial) {
        if (glLighting != lighting) {
            glLighting = lighting;
            if (lighting) GL11.glEnable(GL11.GL_LIGHTING); else GL11.glDisable(GL11.GL_LIGHTING);
        }
        if (glColorMaterial != colorMaterial) {
            glColorMaterial = colorMaterial;
            if (colorMaterial) GL11.glEnable(GL11.GL_COLOR_MATERIAL); else GL11.glDisable(GL11.GL_COLOR_MATERIAL);
        }
    }

    private static void setBlendFunc(int src, int dst, int srcAlpha, int dstAlpha) {
        if (src == srcAlpha && dst == dstAlpha) {
            GlStateManager.blendFunc(src, dst);
        } else {
            GlStateManager.blendFuncSeparate(src, dst, srcAlpha, dstAlpha);
        }
    }

    private static void setTexture(boolean enabled) {
        if (enabled) {
            GlStateManager.enableTexture();
        } else {
            GlStateManager.disableTexture();
        }
    }

    /^* Recorded vertices that share a texture and every piece of GL state the fixed-function draw depends on. ^/
    private static final class Batch {
        final int texture = GlStateMirror.boundTexture[0];
        final boolean alphaTest = GlStateMirror.alphaTest;
        final int alphaFunc = GlStateMirror.alphaFunc;
        final float alphaRef = GlStateMirror.alphaRef;
        final boolean lighting = GlStateMirror.lightingGl;
        final boolean colorMaterial = GlStateMirror.colorMaterialGl;
        final int depthFunc = GlStateMirror.depthFunc;
        final boolean depthMask = GlStateMirror.depthMask;
        final boolean blend = GlStateMirror.blend;
        final int blendSrc = GlStateMirror.blendSrc, blendDst = GlStateMirror.blendDst;
        final int blendSrcAlpha = GlStateMirror.blendSrcAlpha, blendDstAlpha = GlStateMirror.blendDstAlpha;
        final boolean cull = GlStateMirror.cull;
        final int cullMode = GlStateMirror.cullMode;
        final boolean lightmap = GlStateMirror.textureEnabled[1];
        final int shadeModel = GlStateMirror.shadeModel;

        final NativeList vertices = new NativeList(STRIDE);
        final NativeList instances = new NativeList(BoxInstanceRenderer.STRIDE);
        /^* Instances of mirrored boxes, drawn with the reversed cube. ^/
        final NativeList mirrored = new NativeList(BoxInstanceRenderer.STRIDE);
        int idleFlushes;

        boolean isEmpty() {
            return this.vertices.count == 0 && this.instances.count == 0 && this.mirrored.count == 0;
        }

        void clear() {
            this.vertices.count = 0;
            this.instances.count = 0;
            this.mirrored.count = 0;
        }

        void free() {
            this.vertices.free();
            this.instances.free();
            this.mirrored.free();
        }

        boolean matchesCurrentState() {
            return this.texture == GlStateMirror.boundTexture[0]
                    && this.alphaTest == GlStateMirror.alphaTest
                    && this.alphaFunc == GlStateMirror.alphaFunc
                    && this.alphaRef == GlStateMirror.alphaRef
                    && this.lighting == GlStateMirror.lightingGl
                    && this.colorMaterial == GlStateMirror.colorMaterialGl
                    && this.depthFunc == GlStateMirror.depthFunc
                    && this.depthMask == GlStateMirror.depthMask
                    && this.blend == GlStateMirror.blend
                    && (!this.blend || (this.blendSrc == GlStateMirror.blendSrc && this.blendDst == GlStateMirror.blendDst
                        && this.blendSrcAlpha == GlStateMirror.blendSrcAlpha && this.blendDstAlpha == GlStateMirror.blendDstAlpha))
                    && this.cull == GlStateMirror.cull
                    && this.cullMode == GlStateMirror.cullMode
                    && this.lightmap == GlStateMirror.textureEnabled[1]
                    && this.shadeModel == GlStateMirror.shadeModel;
        }

        void apply() {
            GlStateManager.activeTexture(GLX.GL_TEXTURE1);
            setTexture(this.lightmap);
            GlStateManager.activeTexture(GLX.GL_TEXTURE0);
            GlStateManager.bindTexture(this.texture);
            if (this.alphaTest) GlStateManager.enableAlphaTest(); else GlStateManager.disableAlphaTest();
            GlStateManager.alphaFunc(this.alphaFunc, this.alphaRef);
            setGlLighting(this.lighting, this.colorMaterial);
            GlStateManager.depthFunc(this.depthFunc);
            GlStateManager.depthMask(this.depthMask);
            if (this.blend) {
                GlStateManager.enableBlend();
                setBlendFunc(this.blendSrc, this.blendDst, this.blendSrcAlpha, this.blendDstAlpha);
            } else {
                GlStateManager.disableBlend();
            }
            if (this.cull) GlStateManager.enableCull(); else GlStateManager.disableCull();
            GlStateManager.cullFace(this.cullMode);
            GlStateManager.shadeModel(this.shadeModel);
        }
    }

    /^* A growing block of native memory holding fixed-size records. ^/
    private static final class NativeList {
        final int stride;
        long address;
        int capacity;
        int count;
        /^* Where the records start in the buffer of the current flush. ^/
        int first;

        NativeList(int stride) {
            this.stride = stride;
        }

        long reserve(int records) {
            int needed = this.count + records;
            if (needed > this.capacity) {
                int grown = Math.max(needed, Math.max(64, this.capacity * 2));
                this.address = this.address == 0L ? MemoryUtil.nmemAlloc((long) grown * this.stride)
                        : MemoryUtil.nmemRealloc(this.address, (long) grown * this.stride);
                this.capacity = grown;
            }
            long at = this.address + (long) this.count * this.stride;
            this.count = needed;
            return at;
        }

        /^* Copies the records behind the first {@code first} records of the target; returns where the next list goes. ^/
        int copyTo(long target, int first) {
            this.first = first;
            if (this.count == 0) {
                return first;
            }
            MemoryUtil.memCopy(this.address, target + (long) first * this.stride, (long) this.count * this.stride);
            return first + this.count;
        }

        void free() {
            if (this.address != 0L) {
                MemoryUtil.nmemFree(this.address);
                this.address = 0L;
                this.capacity = 0;
            }
        }
    }

    /^*
     * A box of the shape the vanilla constructor builds, in the terms an instance needs: the corner all its vertices
     * are measured from, the three edge lengths (negative along x when mirrored), the texture rectangle of each
     * face as u1, v1, u2, v2, and the face normals as the display list has them.
     ^/
    private static final class BoxMesh {
        final boolean mirrored;
        final float originX, originY, originZ;
        final float sizeX, sizeY, sizeZ;
        final float[] uvs = new float[24];
        final float[] normals = new float[18];
        /^* Every face normal is an axis or its opposite, which is the case unless the box is flat. ^/
        final boolean axisNormals;
        final int[] faceAxis = new int[6];
        final float[] faceSign = new float[6];

        BoxMesh(Quad[] faces, boolean mirrored, Vec3d origin, Vec3d opposite, float scale) {
            this.mirrored = mirrored;
            this.originX = (float) (origin.x * scale);
            this.originY = (float) (origin.y * scale);
            this.originZ = (float) (origin.z * scale);
            this.sizeX = (float) (opposite.x * scale) - this.originX;
            this.sizeY = (float) (opposite.y * scale) - this.originY;
            this.sizeZ = (float) (opposite.z * scale) - this.originZ;
            for (int face = 0; face < 6; face++) {
                Vertex[] vertices = faces[face].vertices;
                Vertex first = vertices[mirrored ? 3 : 0];
                Vertex third = vertices[mirrored ? 1 : 2];
                this.uvs[face * 4] = third.u;
                this.uvs[face * 4 + 1] = first.v;
                this.uvs[face * 4 + 2] = first.u;
                this.uvs[face * 4 + 3] = third.v;
                quadNormal(faces[face], this.normals, face * 3);
            }
            boolean axes = true;
            for (int face = 0; face < 6; face++) {
                float x = this.normals[face * 3], y = this.normals[face * 3 + 1], z = this.normals[face * 3 + 2];
                if (Math.abs(x) == 1.0F && y == 0.0F && z == 0.0F) {
                    this.faceAxis[face] = 0;
                    this.faceSign[face] = x;
                } else if (x == 0.0F && Math.abs(y) == 1.0F && z == 0.0F) {
                    this.faceAxis[face] = 1;
                    this.faceSign[face] = y;
                } else if (x == 0.0F && y == 0.0F && Math.abs(z) == 1.0F) {
                    this.faceAxis[face] = 2;
                    this.faceSign[face] = z;
                } else {
                    axes = false;
                }
            }
            this.axisNormals = axes;
        }

        /^* The box as instance data, or null when it is not built the way the vanilla constructor does it. ^/
        static BoxMesh of(Box box, float scale) {
            if (box.getClass() != Box.class) {
                return null;
            }
            Quad[] faces = ((BoxAccessor) box).celeritas$getFaces();
            if (faces.length != 6) {
                return null;
            }
            for (Quad face : faces) {
                if (face.vertices.length != 4) {
                    return null;
                }
            }
            for (int pass = 0; pass < 2; pass++) {
                boolean mirrored = pass == 1;
                // vertex 7 of the constructor is the corner, vertex 5 the one diagonally across
                Vec3d origin = faces[1].vertices[mirrored ? 3 : 0].pos;
                Vec3d opposite = faces[0].vertices[mirrored ? 0 : 3].pos;
                if (matches(faces, mirrored, origin, opposite)) {
                    return new BoxMesh(faces, mirrored, origin, opposite, scale);
                }
            }
            return null;
        }

        private static boolean matches(Quad[] faces, boolean mirrored, Vec3d origin, Vec3d opposite) {
            for (int face = 0; face < 6; face++) {
                Vertex[] vertices = faces[face].vertices;
                for (int i = 0; i < 4; i++) {
                    int[] corner = BoxInstanceRenderer.CORNERS[BoxInstanceRenderer.FACES[face][mirrored ? 3 - i : i]];
                    Vec3d pos = vertices[i].pos;
                    if (pos.x != (corner[0] == 1 ? opposite.x : origin.x)
                            || pos.y != (corner[1] == 1 ? opposite.y : origin.y)
                            || pos.z != (corner[2] == 1 ? opposite.z : origin.z)) {
                        return false;
                    }
                }
                // The four texture corners have to span a rectangle in the order of the quad constructor.
                Vertex first = vertices[mirrored ? 3 : 0], second = vertices[mirrored ? 2 : 1];
                Vertex third = vertices[mirrored ? 1 : 2], fourth = vertices[mirrored ? 0 : 3];
                if (second.u != third.u || second.v != first.v || fourth.u != first.u || fourth.v != third.v) {
                    return false;
                }
            }
            return true;
        }
    }

    /^*
     * The normal the display list of a quad carries. Quad.compile takes (v2 - v1) x (v0 - v1), normalised, and
     * BufferBuilder.normal casts each component to int before scaling it to a byte, so only whole components survive.
     ^/
    static void quadNormal(Quad quad, float[] out, int at) {
        Vertex[] vertices = quad.vertices;
        double ax = vertices[1].pos.x - vertices[2].pos.x, ay = vertices[1].pos.y - vertices[2].pos.y, az = vertices[1].pos.z - vertices[2].pos.z;
        double bx = vertices[1].pos.x - vertices[0].pos.x, by = vertices[1].pos.y - vertices[0].pos.y, bz = vertices[1].pos.z - vertices[0].pos.z;
        double cx = ay * bz - az * by, cy = az * bx - ax * bz, cz = ax * by - ay * bx;
        double len = Math.sqrt(cx * cx + cy * cy + cz * cz);
        float nx = len < 1.0E-4 ? 0.0F : (float) (cx / len);
        float ny = len < 1.0E-4 ? 0.0F : (float) (cy / len);
        float nz = len < 1.0E-4 ? 0.0F : (float) (cz / len);
        if (((QuadAccessor) quad).celeritas$isFlipNormal()) {
            nx = -nx;
            ny = -ny;
            nz = -nz;
        }
        out[at] = (byte) ((int) nx * 127 & 0xFF) / 127.0F;
        out[at + 1] = (byte) ((int) ny * 127 & 0xFF) / 127.0F;
        out[at + 2] = (byte) ((int) nz * 127 & 0xFF) / 127.0F;
    }

    /^*
     * The geometry of a part as its display list holds it. Boxes of the vanilla shape are kept as {@link BoxMesh};
     * all quads are also kept as vertices (scaled positions, texture coordinates, normals), the ones of other boxes
     * first, for when instances cannot be used.
     ^/
    private static final class PartMesh {
        final BoxMesh[] boxes;
        final float[] positions;
        final float[] uvs;
        final float[] normals;
        final int vertexCount;
        /^* How many of the vertices, from the start, belong to boxes that have no {@link BoxMesh}. ^/
        final int otherVertexCount;

        PartMesh(ModelPart part, float scale) {
            List<BoxMesh> boxMeshes = new ArrayList<>();
            List<Quad> otherQuads = new ArrayList<>();
            List<Quad> boxQuads = new ArrayList<>();
            for (Box box : part.boxes) {
                BoxMesh boxMesh = BoxMesh.of(box, scale);
                Quad[] faces = ((BoxAccessor) box).celeritas$getFaces();
                if (boxMesh != null) {
                    boxMeshes.add(boxMesh);
                }
                for (Quad quad : faces) {
                    if (quad.vertices.length == 4) {
                        (boxMesh != null ? boxQuads : otherQuads).add(quad);
                    }
                }
            }
            this.boxes = boxMeshes.toArray(new BoxMesh[0]);
            this.otherVertexCount = otherQuads.size() * 4;
            otherQuads.addAll(boxQuads);
            this.vertexCount = otherQuads.size() * 4;
            this.positions = new float[this.vertexCount * 3];
            this.uvs = new float[this.vertexCount * 2];
            this.normals = new float[this.vertexCount * 3];
            float[] normal = new float[3];
            int v = 0;
            for (Quad quad : otherQuads) {
                quadNormal(quad, normal, 0);
                for (int i = 0; i < 4; i++) {
                    Vertex vertex = quad.vertices[i];
                    this.positions[v * 3] = (float) (vertex.pos.x * scale);
                    this.positions[v * 3 + 1] = (float) (vertex.pos.y * scale);
                    this.positions[v * 3 + 2] = (float) (vertex.pos.z * scale);
                    this.uvs[v * 2] = vertex.u;
                    this.uvs[v * 2 + 1] = vertex.v;
                    this.normals[v * 3] = normal[0];
                    this.normals[v * 3 + 1] = normal[1];
                    this.normals[v * 3 + 2] = normal[2];
                    v++;
                }
            }
        }
    }

    private record NameTag(EntityRenderer<?> renderer, Entity entity, String name, double dx, double dy, double dz,
                           int distance, float lightU, float lightV) {
    }
}
*///?}
