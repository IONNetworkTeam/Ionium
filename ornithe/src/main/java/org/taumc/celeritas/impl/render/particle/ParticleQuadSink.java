package org.taumc.celeritas.impl.render.particle;

/** Implemented by the vanilla buffer builder: takes a whole particle quad in one call. */
public interface ParticleQuadSink {
    /**
     * Appends one quad in the vanilla particle vertex format, in the vanilla corner order (u1 v1, u1 v0, u0 v0,
     * u0 v1). Returns false without writing anything when the builder is not collecting particle vertices in the
     * plain way, in which case the caller has to go through the vanilla calls.
     */
    boolean ionium$particleQuad(float x0, float y0, float z0, float x1, float y1, float z1,
                                float x2, float y2, float z2, float x3, float y3, float z3,
                                float u0, float u1, float v0, float v1, int abgr, int light);

    /** The three below are only for the self check in ParticleDebug, which draws a particle both ways. */
    int ionium$vertexCount();

    void ionium$setVertexCount(int count);

    java.nio.ByteBuffer ionium$buffer();
}
