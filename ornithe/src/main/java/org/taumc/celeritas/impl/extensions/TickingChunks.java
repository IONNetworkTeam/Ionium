package org.taumc.celeritas.impl.extensions;

//? if >=1.8 {
/*import net.minecraft.util.math.ChunkPos;
import net.minecraft.world.chunk.WorldChunk;

import java.util.Set;

/^* What the client world needs from its superclass to schedule the chunks it ticks, see the World mixin. ^/
public interface TickingChunks {
    Set<ChunkPos> celeritas$getTickingChunks();

    /^* Whether the set was filled anew this tick; false when it was found to be the same as last tick. ^/
    boolean celeritas$tickingChunksChanged();

    void celeritas$tickAmbienceAndLight(int x, int z, WorldChunk chunk);
}
*///?}
