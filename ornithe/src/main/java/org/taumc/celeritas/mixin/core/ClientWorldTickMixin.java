package org.taumc.celeritas.mixin.core;

//? if >=1.8 {
/*import net.minecraft.client.world.ClientWorld;
import net.minecraft.util.math.ChunkPos;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import org.taumc.celeritas.impl.extensions.TickingChunks;

import java.util.Set;

/^*
 * Every tick the client picks ten of the chunks around the players for the ambience and light check, going through
 * all of them over time. Vanilla finds the ten by walking the whole set and asking a second hash set, for every
 * chunk, whether it has had its turn: a few thousand lookups per tick on a busy server, to pick ten chunks.
 *
 * The chunks still to be visited are kept in an array, in the order vanilla would find them, with a cursor. The
 * same chunks get their turn in the same order; the second set is kept up to date for anything that reads it.
 ^/
@Mixin(ClientWorld.class)
public abstract class ClientWorldTickMixin {
    @Shadow
    @Final
    private Set<ChunkPos> lastTickingChunks;

    @Unique
    private ChunkPos[] celeritas$queue = new ChunkPos[0];

    @Unique
    private int celeritas$queueLength;

    @Unique
    private int celeritas$cursor;

    // Not required: without it the vanilla loop runs, which does the same.
    @Inject(method = "tickChunks", at = @At(value = "INVOKE", target = "Ljava/util/Set;retainAll(Ljava/util/Collection;)Z"), cancellable = true, require = 0)
    private void celeritas$tickNextChunks(CallbackInfo ci) {
        ClientWorld world = (ClientWorld) (Object) this;
        TickingChunks ticking = (TickingChunks) this;
        Set<ChunkPos> tickingChunks = ticking.celeritas$getTickingChunks();
        Set<ChunkPos> visited = this.lastTickingChunks;

        boolean restart = false;
        if (ticking.celeritas$tickingChunksChanged() || this.celeritas$queue.length < tickingChunks.size()) {
            // The set is new: chunks that are gone lose their mark, the rest keep it, as in vanilla.
            visited.retainAll(tickingChunks);
            restart = true;
        }
        if (visited.size() == tickingChunks.size()) {
            // Every chunk has had its turn; start over.
            visited.clear();
            restart = true;
        } else if (this.celeritas$cursor >= this.celeritas$queueLength) {
            restart = true;
        }
        if (restart) {
            if (this.celeritas$queue.length < tickingChunks.size()) {
                this.celeritas$queue = new ChunkPos[Math.max(tickingChunks.size(), this.celeritas$queue.length * 2)];
            }
            int length = 0;
            for (ChunkPos pos : tickingChunks) {
                if (visited.isEmpty() || !visited.contains(pos)) {
                    this.celeritas$queue[length++] = pos;
                }
            }
            java.util.Arrays.fill(this.celeritas$queue, length, Math.max(length, this.celeritas$queueLength), null);
            this.celeritas$queueLength = length;
            this.celeritas$cursor = 0;
        }

        int end = Math.min(this.celeritas$cursor + 10, this.celeritas$queueLength);
        for (int i = this.celeritas$cursor; i < end; i++) {
            ChunkPos pos = this.celeritas$queue[i];
            world.profiler.push("getChunk");
            ticking.celeritas$tickAmbienceAndLight(pos.x * 16, pos.z * 16, world.getChunkAt(pos.x, pos.z));
            world.profiler.pop();
            visited.add(pos);
        }
        this.celeritas$cursor = end;
        ci.cancel();
    }
}
*///?}
