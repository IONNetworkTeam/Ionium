package org.taumc.celeritas.impl.world.cloned;

import org.embeddedt.embeddium.impl.util.position.SectionPos;

/**
 * What a meshing task needs to know about the section it builds. Before 1.8 this is just the origin, and the task
 * reads the live world; from 1.8 on it also carries the cloned sections around the origin.
 */
public final class ChunkRenderContext {
    private final SectionPos origin;
    //? if >=1.8 {
    /*private final ClonedChunkSection[] sections;
    *///?}

    public ChunkRenderContext(SectionPos origin) {
        this.origin = origin;
        //? if >=1.8 {
        /*this.sections = null;
        *///?}
    }

    //? if >=1.8 {
    /*public ChunkRenderContext(SectionPos origin, ClonedChunkSection[] sections) {
        this.origin = origin;
        this.sections = sections;
    }

    /^* The cloned sections, indexed with {@code WorldSlice.getLocalSectionIndex}. ^/
    public ClonedChunkSection[] getSections() {
        return this.sections;
    }
    *///?}

    public SectionPos origin() {
        return this.origin;
    }
}
