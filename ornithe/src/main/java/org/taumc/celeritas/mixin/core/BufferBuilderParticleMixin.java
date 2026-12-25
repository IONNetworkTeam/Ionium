package org.taumc.celeritas.mixin.core;

//? if >=1.8 {
/*import com.mojang.blaze3d.vertex.BufferBuilder;
import com.mojang.blaze3d.vertex.DefaultVertexFormat;
import com.mojang.blaze3d.vertex.VertexFormat;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.Unique;
import org.taumc.celeritas.impl.render.particle.ParticleQuadSink;

import java.nio.ByteBuffer;
import java.nio.ByteOrder;

/^*
 * Writes the four corners of a particle straight into the buffer. The vanilla way is twenty calls per particle, each
 * of which looks up the offset of its element in a list, switches on the element type and steps to the next element.
 * The bytes written here are the same ones those calls produce for the particle format.
 ^/
@Mixin(BufferBuilder.class)
public abstract class BufferBuilderParticleMixin implements ParticleQuadSink {
    @Unique
    private static final boolean IONIUM$LITTLE_ENDIAN = ByteOrder.nativeOrder() == ByteOrder.LITTLE_ENDIAN;
    @Unique
    private static final int IONIUM$VERTEX_BYTES = 28;

    @Shadow
    private ByteBuffer byteBuffer;
    @Shadow
    private int vertexCount;
    @Shadow
    private VertexFormat format;
    @Shadow
    private boolean uncolored;
    @Shadow
    private boolean building;
    @Shadow
    private double offsetX;
    @Shadow
    private double offsetY;
    @Shadow
    private double offsetZ;

    @Override
    public boolean ionium$particleQuad(float x0, float y0, float z0, float x1, float y1, float z1,
                                       float x2, float y2, float z2, float x3, float y3, float z3,
                                       float u0, float u1, float v0, float v1, int abgr, int light) {
        ByteBuffer buffer = this.byteBuffer;
        int at = this.vertexCount * IONIUM$VERTEX_BYTES;
        if (!this.building || this.format != DefaultVertexFormat.PARTICLE || this.uncolored || !IONIUM$LITTLE_ENDIAN
                || this.offsetX != 0.0 || this.offsetY != 0.0 || this.offsetZ != 0.0
                || this.format.getVertexSize() != IONIUM$VERTEX_BYTES || buffer.order() != ByteOrder.LITTLE_ENDIAN
                || at + 4 * IONIUM$VERTEX_BYTES > buffer.limit()) {
            return false;
        }
        ionium$vertex(buffer, at, x0, y0, z0, u1, v1, abgr, light);
        ionium$vertex(buffer, at + IONIUM$VERTEX_BYTES, x1, y1, z1, u1, v0, abgr, light);
        ionium$vertex(buffer, at + 2 * IONIUM$VERTEX_BYTES, x2, y2, z2, u0, v0, abgr, light);
        ionium$vertex(buffer, at + 3 * IONIUM$VERTEX_BYTES, x3, y3, z3, u0, v1, abgr, light);
        this.vertexCount += 4;
        return true;
    }

    @Override
    public int ionium$vertexCount() {
        return this.vertexCount;
    }

    @Override
    public void ionium$setVertexCount(int count) {
        this.vertexCount = count;
    }

    @Override
    public ByteBuffer ionium$buffer() {
        return this.byteBuffer;
    }

    // Position, texture, colour as four bytes (red first), then the light as two shorts: block light, sky light.
    @Unique
    private static void ionium$vertex(ByteBuffer buffer, int at, float x, float y, float z, float u, float v, int abgr, int light) {
        buffer.putFloat(at, x);
        buffer.putFloat(at + 4, y);
        buffer.putFloat(at + 8, z);
        buffer.putFloat(at + 12, u);
        buffer.putFloat(at + 16, v);
        buffer.putInt(at + 20, abgr);
        buffer.putInt(at + 24, light);
    }
}
*///?}
