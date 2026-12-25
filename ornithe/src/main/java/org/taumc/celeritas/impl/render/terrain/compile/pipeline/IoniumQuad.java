package org.taumc.celeritas.impl.render.terrain.compile.pipeline;

/** What the block renderer keeps on every baked quad besides the shared quad view; implemented by the quad mixin. */
public interface IoniumQuad {
    /**
     * The quad data, through the getter, because Forge has quads that only fill the array when asked. A vanilla quad
     * is four vertices of seven ints, 28 in all.
     */
    int[] ionium$vertices();

    /**
     * The animated sprite this quad shows, null for none. The answer is looked up once per quad and atlas; the
     * owner is the list of animated sprites the lookup was made in, which is replaced when the atlas is rebuilt.
     */
    Object ionium$animatedSprite(Object owner);

    void ionium$setAnimatedSprite(Object owner, Object sprite);

    boolean ionium$knowsAnimatedSprite(Object owner);
}
