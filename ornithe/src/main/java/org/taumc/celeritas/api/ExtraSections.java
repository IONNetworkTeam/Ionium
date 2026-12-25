package org.taumc.celeritas.api;

//? if >=1.8 {
/*import net.minecraft.world.World;
import net.minecraft.world.chunk.WorldChunk;
import net.minecraft.world.chunk.WorldChunkSection;

/^*
 * Chunk sections above and below the sixteen that a 1.8 chunk has. The game knows none, and neither does this class:
 * a mod that keeps some, as ION Client does for servers with taller worlds, changes what these methods return with a
 * mixin. Everything that meshes, culls or lights a section asks here for the ones outside the chunk array.
 *
 * The height of a world is read when its renderer is made, so the mod reloads the renderer after changing it.
 ^/
public final class ExtraSections {
    /^* The number of sections of a chunk in the game itself. ^/
    private static final int VANILLA_SECTIONS = 16;

    private ExtraSections() {
    }

    /^* Whether a mod answers here. A mod can also call this to find out if its mixin was applied. ^/
    public static boolean isProvided() {
        return false;
    }

    /^* The lowest section of the world. ^/
    public static int minSection(World world) {
        return 0;
    }

    /^* One more than the highest section of the world. ^/
    public static int maxSection(World world) {
        return world.getHeight() >> 4;
    }

    /^* A section outside the chunk array, or null where there is none, which is open sky. Asked on the render thread. ^/
    public static WorldChunkSection outside(WorldChunk chunk, int y) {
        return null;
    }

    /^* Any section of a chunk, or null for one without blocks. ^/
    public static WorldChunkSection get(WorldChunk chunk, int y) {
        return isOutside(y) ? outside(chunk, y) : chunk.getSections()[y];
    }

    public static boolean isOutside(int y) {
        return y < 0 || y >= VANILLA_SECTIONS;
    }
}
*///?}
