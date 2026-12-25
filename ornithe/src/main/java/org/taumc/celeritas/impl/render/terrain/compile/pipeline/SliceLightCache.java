package org.taumc.celeritas.impl.render.terrain.compile.pipeline;

//? if >=1.8 {
/*import org.embeddedt.embeddium.impl.model.light.data.LightDataAccess;
import org.taumc.celeritas.impl.world.WorldSlice;

/^*
 * Hands the light pipeline the packed light and shape of the blocks of a section and its two block margin. The
 * slice works these out for the whole box while it unpacks the section, from a table per block state, so there is
 * nothing left to compute here and nothing to clear between sections.
 ^/
public final class SliceLightCache extends LightDataAccess {
    private WorldSlice slice;

    public void reset(WorldSlice slice) {
        this.slice = slice;
    }

    @Override
    public int get(int x, int y, int z) {
        return this.slice.getLightWord(x, y, z);
    }

    @Override
    protected int compute(int x, int y, int z) {
        return this.slice.getLightWord(x, y, z);
    }
}
*///?}
