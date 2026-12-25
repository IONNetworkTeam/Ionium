package org.taumc.celeritas.impl.render.particle;

/** What {@link FastParticles} keeps on every particle; implemented by the particle mixin. */
public interface FastParticle {
    /** Called when the particle manager takes the particle into one of its lists. */
    void ionium$markAdded();

    boolean ionium$wasAdded();

    /** Half the edge of a box around the particle that its quad cannot leave, or a negative number for a particle
     *  that must never be skipped. */
    float ionium$cullRadius();
}
