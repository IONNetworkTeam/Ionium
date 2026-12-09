package org.taumc.celeritas.mixin.core;

import net.minecraft.world.World;
import net.minecraft.world.chunk.WorldChunk;
import org.embeddedt.embeddium.impl.render.chunk.map.ChunkStatus;
import org.embeddedt.embeddium.impl.render.chunk.map.ChunkTrackerHolder;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

//? if >=1.3 {
//@Mixin(net.minecraft.client.world.chunk.ClientChunkCache.class)
//?} else
@Mixin(net.minecraft.client.world.chunk.MultiplayerChunkCache.class)
public class MultiplayerChunkCacheMixin {
    @Shadow
    private World world;

    @Inject(method = "generateChunk", at = @At("RETURN"))
    private void afterLoadChunkFromPacket(int x, int z, CallbackInfoReturnable<WorldChunk> cir) {
        //? if >=1.8
        //this.celeritas$recentChunks[celeritas$slot(x, z)] = null;
        ChunkTrackerHolder.get(this.world).onChunkStatusAdded(x, z, ChunkStatus.FLAG_ALL);
    }

    @Inject(method = "unloadChunk", at = @At("RETURN"))
    private void afterUnloadChunk(int x, int z, CallbackInfo ci) {
        //? if >=1.8
        //this.celeritas$recentChunks[celeritas$slot(x, z)] = null;
        ChunkTrackerHolder.get(this.world).onChunkStatusRemoved(x, z, ChunkStatus.FLAG_ALL);
    }

    //? if >=1.8 {
    /*/^*
     * The chunks looked up last, one slot per position in a 32x32 pattern, which is every chunk in view up to a
     * render distance of 15 without two of them sharing a slot. Block, light and biome reads on the client thread
     * (entity brightness, particles, sky colour, light updates, collision) all start with a chunk lookup in a
     * chained hash map. A slot holds the chunk
     * itself and is checked against the position the chunk carries, so a reader on another thread can at worst
     * miss, never get the wrong chunk.
     ^/
    @org.spongepowered.asm.mixin.Unique
    private final WorldChunk[] celeritas$recentChunks = new WorldChunk[1024];

    @org.spongepowered.asm.mixin.Unique
    private static int celeritas$slot(int x, int z) {
        return (x & 31) | (z & 31) << 5;
    }

    @org.spongepowered.asm.mixin.injection.Redirect(method = "getChunk(II)Lnet/minecraft/world/chunk/WorldChunk;",
            at = @At(value = "INVOKE", target = "Lnet/minecraft/util/Long2ObjectHashMap;get(J)Ljava/lang/Object;"))
    private Object celeritas$getRecentChunk(net.minecraft.util.Long2ObjectHashMap<WorldChunk> chunksByPos, long pos) {
        // ChunkPos.toLong: x in the low half, z in the high half
        int x = (int) pos;
        int z = (int) (pos >>> 32);
        int slot = celeritas$slot(x, z);
        WorldChunk chunk = this.celeritas$recentChunks[slot];

        if (chunk != null && chunk.chunkX == x && chunk.chunkZ == z) {
            return chunk;
        }

        chunk = chunksByPos.get(pos);

        if (chunk != null) {
            this.celeritas$recentChunks[slot] = chunk;
        }

        return chunk;
    }
    *///?}
}
