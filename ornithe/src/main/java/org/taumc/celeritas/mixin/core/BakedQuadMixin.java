package org.taumc.celeritas.mixin.core;

//? if >=1.8 {
/*import net.minecraft.client.resource.model.BakedQuad;
import net.minecraft.util.math.Direction;
import org.embeddedt.embeddium.impl.model.quad.BakedQuadView;
import org.embeddedt.embeddium.impl.model.quad.properties.ModelQuadFacing;
import org.embeddedt.embeddium.impl.model.quad.properties.ModelQuadFlags;
import org.embeddedt.embeddium.impl.render.chunk.sprite.SpriteTransparencyLevel;
import org.embeddedt.embeddium.impl.util.ModelQuadUtil;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.Unique;
import org.taumc.celeritas.impl.render.terrain.compile.pipeline.IoniumBlockRenderer;
import org.taumc.celeritas.impl.render.terrain.compile.pipeline.IoniumQuad;

/^*
 * Lets the light pipeline and the block renderer read a baked quad in place, and keeps what they work out about it
 * (normal, facing, shape flags, animated sprite) on the quad, since the same quad is drawn for every block of its
 * kind. A 1.8 quad is four vertices of seven ints: x, y, z, colour, u, v and one unused or normal int.
 ^/
@Mixin(BakedQuad.class)
public abstract class BakedQuadMixin implements BakedQuadView, IoniumQuad {
    @Shadow
    @Final
    protected int tintIndex;

    @Shadow
    @Final
    protected Direction face;

    @Shadow
    public abstract int[] getVertices();

    @Unique
    private int ionium$flags;
    @Unique
    private int ionium$normal;
    @Unique
    private ModelQuadFacing ionium$normalFace;
    @Unique
    private Object ionium$spriteOwner;
    @Unique
    private Object ionium$sprite;

    @Override
    public int[] ionium$vertices() {
        return this.getVertices();
    }

    @Override
    public boolean ionium$knowsAnimatedSprite(Object owner) {
        return this.ionium$spriteOwner == owner;
    }

    @Override
    public Object ionium$animatedSprite(Object owner) {
        return this.ionium$sprite;
    }

    @Override
    public void ionium$setAnimatedSprite(Object owner, Object sprite) {
        this.ionium$sprite = sprite;
        this.ionium$spriteOwner = owner;
    }

    @Override
    public float getX(int idx) {
        return Float.intBitsToFloat(this.getVertices()[idx * 7]);
    }

    @Override
    public float getY(int idx) {
        return Float.intBitsToFloat(this.getVertices()[idx * 7 + 1]);
    }

    @Override
    public float getZ(int idx) {
        return Float.intBitsToFloat(this.getVertices()[idx * 7 + 2]);
    }

    @Override
    public int getColor(int idx) {
        return this.getVertices()[idx * 7 + 3];
    }

    @Override
    public float getTexU(int idx) {
        return Float.intBitsToFloat(this.getVertices()[idx * 7 + 4]);
    }

    @Override
    public float getTexV(int idx) {
        return Float.intBitsToFloat(this.getVertices()[idx * 7 + 5]);
    }

    @Override
    public int getLight(int idx) {
        return 0;
    }

    @Override
    public int getFlags() {
        int flags = this.ionium$flags;
        if ((flags & ModelQuadFlags.IS_POPULATED) == 0) {
            this.ionium$flags = flags = ModelQuadFlags.getQuadFlags(this, this.getLightFace(), flags);
        }
        return flags;
    }

    @Override
    public void addFlags(int flags) {
        this.ionium$flags |= flags;
    }

    @Override
    public int getColorIndex() {
        return this.tintIndex;
    }

    @Override
    public Object celeritas$getSprite() {
        return null;
    }

    // Quads of mods may come without a face
    @Override
    public ModelQuadFacing getLightFace() {
        Direction face = this.face;
        return face == null ? ModelQuadFacing.POS_Y : IoniumBlockRenderer.facing(face);
    }

    @Override
    public ModelQuadFacing getNormalFace() {
        ModelQuadFacing face = this.ionium$normalFace;
        if (face == null) {
            this.ionium$normalFace = face = ModelQuadUtil.findNormalFace(this.getComputedFaceNormal());
        }
        return face;
    }

    @Override
    public int getForgeNormal(int idx) {
        return 0;
    }

    @Override
    public int getComputedFaceNormal() {
        int normal = this.ionium$normal;
        if (normal == 0) {
            this.ionium$normal = normal = ModelQuadUtil.calculateNormal(this);
        }
        return normal;
    }

    // In 1.8 the shade of a face is part of the vertex colours, so there is none to add
    @Override
    public boolean hasShade() {
        return false;
    }

    @Override
    public int getVerticesCount() {
        return 4;
    }

    @Override
    public SpriteTransparencyLevel getTransparencyLevel() {
        return null;
    }
}
*///?}
