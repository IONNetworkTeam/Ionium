package org.taumc.celeritas.mixin.core;

//? if >=1.8 {
/*import com.mojang.blaze3d.platform.GLX;
import com.mojang.blaze3d.platform.GlStateManager;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import org.taumc.celeritas.impl.render.entity.batch.EntityModelBatcher;
import org.taumc.celeritas.impl.render.entity.batch.GlStateMirror;

/^*
 * Keeps {@link GlStateMirror} in step with GlStateManager, and flushes batched entity models before state they were
 * recorded under changes in a way their batch key does not cover (fog, matrices of other modes are fine).
 ^/
@Mixin(GlStateManager.class)
public class GlStateMirrorMixin {
    @Inject(method = "enableAlphaTest", at = @At("HEAD"))
    private static void celeritas$enableAlpha(CallbackInfo ci) { GlStateMirror.alphaTest = true; }

    @Inject(method = "disableAlphaTest", at = @At("HEAD"))
    private static void celeritas$disableAlpha(CallbackInfo ci) { GlStateMirror.alphaTest = false; }

    @Inject(method = "alphaFunc", at = @At("HEAD"))
    private static void celeritas$alphaFunc(int func, float ref, CallbackInfo ci) {
        GlStateMirror.alphaFunc = func;
        GlStateMirror.alphaRef = ref;
    }

    @Inject(method = "enableLighting", at = @At("HEAD"))
    private static void celeritas$enableLighting(CallbackInfo ci) { GlStateMirror.setLighting(true); }

    @Inject(method = "disableLighting", at = @At("HEAD"))
    private static void celeritas$disableLighting(CallbackInfo ci) { GlStateMirror.setLighting(false); }

    @Inject(method = "enableColorMaterial", at = @At("HEAD"))
    private static void celeritas$enableColorMaterial(CallbackInfo ci) { GlStateMirror.setColorMaterial(true); }

    @Inject(method = "disableColorMaterial", at = @At("HEAD"))
    private static void celeritas$disableColorMaterial(CallbackInfo ci) { GlStateMirror.setColorMaterial(false); }

    @Inject(method = "enableLight", at = @At("HEAD"))
    private static void celeritas$enableLight(int light, CallbackInfo ci) { GlStateMirror.setLight(light, true); }

    @Inject(method = "disableLight", at = @At("HEAD"))
    private static void celeritas$disableLight(int light, CallbackInfo ci) { GlStateMirror.setLight(light, false); }

    @Inject(method = "pushLightingAttributes", at = @At("HEAD"))
    private static void celeritas$pushAttributes(CallbackInfo ci) { GlStateMirror.pushAttributes(); }

    @Inject(method = "popAttributes", at = @At("HEAD"))
    private static void celeritas$popAttributes(CallbackInfo ci) {
        // Popping can bring back lights that fixed-function batches were not recorded under.
        EntityModelBatcher.flushVertices();
        GlStateMirror.popAttributes();
    }

    @Inject(method = "enableDepthTest", at = @At("HEAD"))
    private static void celeritas$enableDepth(CallbackInfo ci) { GlStateMirror.depthTest = true; }

    @Inject(method = "disableDepthTest", at = @At("HEAD"))
    private static void celeritas$disableDepth(CallbackInfo ci) { GlStateMirror.depthTest = false; }

    @Inject(method = "depthFunc", at = @At("HEAD"))
    private static void celeritas$depthFunc(int func, CallbackInfo ci) { GlStateMirror.depthFunc = func; }

    @Inject(method = "depthMask", at = @At("HEAD"))
    private static void celeritas$depthMask(boolean mask, CallbackInfo ci) { GlStateMirror.depthMask = mask; }

    @Inject(method = "enableBlend", at = @At("HEAD"))
    private static void celeritas$enableBlend(CallbackInfo ci) { GlStateMirror.blend = true; }

    @Inject(method = "disableBlend", at = @At("HEAD"))
    private static void celeritas$disableBlend(CallbackInfo ci) { GlStateMirror.blend = false; }

    @Inject(method = "blendFunc", at = @At("HEAD"))
    private static void celeritas$blendFunc(int src, int dst, CallbackInfo ci) {
        GlStateMirror.blendSrc = GlStateMirror.blendSrcAlpha = src;
        GlStateMirror.blendDst = GlStateMirror.blendDstAlpha = dst;
    }

    @Inject(method = "blendFuncSeparate", at = @At("HEAD"))
    private static void celeritas$blendFuncSeparate(int src, int dst, int srcAlpha, int dstAlpha, CallbackInfo ci) {
        GlStateMirror.blendSrc = src;
        GlStateMirror.blendDst = dst;
        GlStateMirror.blendSrcAlpha = srcAlpha;
        GlStateMirror.blendDstAlpha = dstAlpha;
    }

    @Inject(method = "enableCull", at = @At("HEAD"))
    private static void celeritas$enableCull(CallbackInfo ci) { GlStateMirror.cull = true; }

    @Inject(method = "disableCull", at = @At("HEAD"))
    private static void celeritas$disableCull(CallbackInfo ci) { GlStateMirror.cull = false; }

    @Inject(method = "cullFace", at = @At("HEAD"))
    private static void celeritas$cullFace(int mode, CallbackInfo ci) { GlStateMirror.cullMode = mode; }

    @Inject(method = "enablePolygonOffset", at = @At("HEAD"))
    private static void celeritas$enablePolygonOffset(CallbackInfo ci) { GlStateMirror.polygonOffset = true; }

    @Inject(method = "disablePolygonOffset", at = @At("HEAD"))
    private static void celeritas$disablePolygonOffset(CallbackInfo ci) { GlStateMirror.polygonOffset = false; }

    @Inject(method = "enableColorLogicOp", at = @At("HEAD"))
    private static void celeritas$enableLogicOp(CallbackInfo ci) { GlStateMirror.colorLogicOp = true; }

    @Inject(method = "disableColorLogicOp", at = @At("HEAD"))
    private static void celeritas$disableLogicOp(CallbackInfo ci) { GlStateMirror.colorLogicOp = false; }

    @Inject(method = "enableTexGen", at = @At("HEAD"))
    private static void celeritas$enableTexGen(GlStateManager.TexGenMode mode, CallbackInfo ci) {
        GlStateMirror.texGenEnabled |= 1 << mode.ordinal();
    }

    @Inject(method = "disableTexGen", at = @At("HEAD"))
    private static void celeritas$disableTexGen(GlStateManager.TexGenMode mode, CallbackInfo ci) {
        GlStateMirror.texGenEnabled &= ~(1 << mode.ordinal());
    }

    @Inject(method = "activeTexture", at = @At("HEAD"))
    private static void celeritas$activeTexture(int texture, CallbackInfo ci) {
        GlStateMirror.activeUnit = texture - GLX.GL_TEXTURE0;
    }

    @Inject(method = "enableTexture", at = @At("HEAD"))
    private static void celeritas$enableTexture(CallbackInfo ci) { GlStateMirror.textureEnabled[GlStateMirror.activeUnit] = true; }

    @Inject(method = "disableTexture", at = @At("HEAD"))
    private static void celeritas$disableTexture(CallbackInfo ci) { GlStateMirror.textureEnabled[GlStateMirror.activeUnit] = false; }

    @Inject(method = "bindTexture", at = @At("HEAD"))
    private static void celeritas$bindTexture(int texture, CallbackInfo ci) { GlStateMirror.boundTexture[GlStateMirror.activeUnit] = texture; }

    @Inject(method = "deleteTexture", at = @At("HEAD"))
    private static void celeritas$deleteTexture(int texture, CallbackInfo ci) {
        // GlStateManager forgets a deleted texture on every unit; batches recorded with it must be drawn first.
        EntityModelBatcher.flush();
        for (int i = 0; i < GlStateMirror.boundTexture.length; i++) {
            if (GlStateMirror.boundTexture[i] == texture) {
                GlStateMirror.boundTexture[i] = 0;
            }
        }
    }

    @Inject(method = "enableNormalize", at = @At("HEAD"))
    private static void celeritas$enableNormalize(CallbackInfo ci) { GlStateMirror.normalize = true; }

    @Inject(method = "disableNormalize", at = @At("HEAD"))
    private static void celeritas$disableNormalize(CallbackInfo ci) { GlStateMirror.normalize = false; }

    @Inject(method = "enableRescaleNormal", at = @At("HEAD"))
    private static void celeritas$enableRescaleNormal(CallbackInfo ci) { GlStateMirror.rescaleNormal = true; }

    @Inject(method = "disableRescaleNormal", at = @At("HEAD"))
    private static void celeritas$disableRescaleNormal(CallbackInfo ci) { GlStateMirror.rescaleNormal = false; }

    @Inject(method = "shadeModel", at = @At("HEAD"))
    private static void celeritas$shadeModel(int model, CallbackInfo ci) { GlStateMirror.shadeModel = model; }

    @Inject(method = "colorMask", at = @At("HEAD"))
    private static void celeritas$colorMask(boolean r, boolean g, boolean b, boolean a, CallbackInfo ci) {
        GlStateMirror.colorMaskAll = r && g && b && a;
    }

    @Inject(method = "color4f", at = @At("HEAD"))
    private static void celeritas$color(float r, float g, float b, float a, CallbackInfo ci) {
        GlStateMirror.red = r;
        GlStateMirror.green = g;
        GlStateMirror.blue = b;
        GlStateMirror.alpha = a;
    }

    @Inject(method = "clearColor()V", at = @At("HEAD"))
    private static void celeritas$forgetColor(CallbackInfo ci) {
        GlStateMirror.red = GlStateMirror.green = GlStateMirror.blue = GlStateMirror.alpha = -1.0F;
    }

    @Inject(method = "matrixMode", at = @At("HEAD"))
    private static void celeritas$matrixMode(int mode, CallbackInfo ci) { GlStateMirror.matrixMode = mode; }

    @Inject(method = "pushMatrix", at = @At("HEAD"))
    private static void celeritas$push(CallbackInfo ci) {
        GlStateMirror.MatrixStack stack = GlStateMirror.current();
        if (stack != null) stack.push();
    }

    @Inject(method = "popMatrix", at = @At("HEAD"))
    private static void celeritas$pop(CallbackInfo ci) {
        GlStateMirror.MatrixStack stack = GlStateMirror.current();
        if (stack != null) stack.pop();
    }

    @Inject(method = "loadIdentity", at = @At("HEAD"))
    private static void celeritas$loadIdentity(CallbackInfo ci) {
        GlStateMirror.MatrixStack stack = GlStateMirror.current();
        if (stack != null) stack.loadIdentity();
    }

    @Inject(method = "translatef", at = @At("HEAD"))
    private static void celeritas$translatef(float x, float y, float z, CallbackInfo ci) {
        GlStateMirror.MatrixStack stack = GlStateMirror.current();
        if (stack != null) stack.translate(x, y, z);
    }

    @Inject(method = "translated", at = @At("HEAD"))
    private static void celeritas$translated(double x, double y, double z, CallbackInfo ci) {
        GlStateMirror.MatrixStack stack = GlStateMirror.current();
        if (stack != null) stack.translate((float) x, (float) y, (float) z);
    }

    @Inject(method = "rotatef", at = @At("HEAD"))
    private static void celeritas$rotatef(float angle, float x, float y, float z, CallbackInfo ci) {
        GlStateMirror.MatrixStack stack = GlStateMirror.current();
        if (stack != null) stack.rotate(angle, x, y, z);
    }

    @Inject(method = "scalef", at = @At("HEAD"))
    private static void celeritas$scalef(float x, float y, float z, CallbackInfo ci) {
        GlStateMirror.MatrixStack stack = GlStateMirror.current();
        if (stack != null) stack.scale(x, y, z);
    }

    @Inject(method = "scaled", at = @At("HEAD"))
    private static void celeritas$scaled(double x, double y, double z, CallbackInfo ci) {
        GlStateMirror.MatrixStack stack = GlStateMirror.current();
        if (stack != null) stack.scale((float) x, (float) y, (float) z);
    }

    @Inject(method = "multMatrix", at = @At("HEAD"))
    private static void celeritas$multMatrix(java.nio.FloatBuffer matrix, CallbackInfo ci) {
        GlStateMirror.MatrixStack stack = GlStateMirror.current();
        if (stack != null) stack.multiply(matrix);
    }

    @Inject(method = "ortho", at = @At("HEAD"))
    private static void celeritas$ortho(double l, double r, double b, double t, double n, double f, CallbackInfo ci) {
        GlStateMirror.MatrixStack stack = GlStateMirror.current();
        if (stack != null) stack.ortho(l, r, b, t, n, f);
    }

    @Inject(method = { "enableFog", "disableFog", "fogMode", "fogDensity", "fogStart", "fogEnd" }, at = @At("HEAD"))
    private static void celeritas$fogChange(CallbackInfo ci) {
        // Fog is not part of a batch key; draw what was recorded under the old fog first.
        EntityModelBatcher.flush();
    }

    @Inject(method = "callList", at = @At("HEAD"))
    private static void celeritas$beforeCallList(int list, CallbackInfo ci) {
        EntityModelBatcher.beforeImmediateDraw();
    }
}
*///?}
