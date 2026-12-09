package org.taumc.celeritas.mixin.core;

import net.minecraft.world.World;
import org.embeddedt.embeddium.impl.render.chunk.map.ChunkTracker;
import org.embeddedt.embeddium.impl.render.chunk.map.ChunkTrackerHolder;
import org.spongepowered.asm.mixin.Mixin;
//? if >=1.8 {
/*import it.unimi.dsi.fastutil.longs.LongOpenHashSet;
import net.minecraft.entity.living.player.PlayerEntity;
import net.minecraft.util.math.ChunkPos;
import net.minecraft.util.math.MathHelper;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Redirect;

import java.util.List;
import java.util.Set;
*///?}

@Mixin(World.class)
public abstract class WorldMixin implements ChunkTrackerHolder /*? if >=1.8 {*//*, org.taumc.celeritas.impl.extensions.TickingChunks*//*?}*/ {
    private final ChunkTracker celeritas$tracker = new ChunkTracker();

    @Override
    public ChunkTracker sodium$getTracker() {
        return celeritas$tracker;
    }

    //? if >=1.8 {
    /*@Shadow
    @Final
    public boolean isClient;

    @Shadow
    protected Set<ChunkPos> tickingChunks;

    @Shadow
    protected abstract int getChunkViewDistance();

    @Shadow
    protected abstract void tickAmbienceAndLight(int x, int z, net.minecraft.world.chunk.WorldChunk chunk);

    @Unique
    private LongOpenHashSet celeritas$playerChunks = new LongOpenHashSet();

    @Unique
    private LongOpenHashSet celeritas$lastPlayerChunks = new LongOpenHashSet();

    @Unique
    private final LongOpenHashSet celeritas$seenChunks = new LongOpenHashSet();

    @Unique
    private int celeritas$lastDistance = -1;

    @Unique
    private int celeritas$lastSize = -1;

    @Unique
    private boolean celeritas$tickingChunksKept;

    @Override
    public Set<ChunkPos> celeritas$getTickingChunks() {
        return this.tickingChunks;
    }

    @Override
    public boolean celeritas$tickingChunksChanged() {
        return !this.celeritas$tickingChunksKept;
    }

    @Override
    public void celeritas$tickAmbienceAndLight(int x, int z, net.minecraft.world.chunk.WorldChunk chunk) {
        this.tickAmbienceAndLight(x, z, chunk);
    }

    /^*
     * Every tick the client collects the chunks around every player it knows of, a square of the render distance
     * each, into a hash set: 625 positions per player at 12 chunks. On a server with 80 players in view that is
     * 50000 allocations and insertions per tick, nearly all of them duplicates, because the players stand in the
     * same few chunks. The set only depends on which chunks the players are in and on the render distance, so it
     * is kept as long as those stay the same, which is most ticks. Clearing is the first thing vanilla does to it.
     ^/
    @Redirect(method = "purgeTickingChunks", at = @At(value = "INVOKE", target = "Ljava/util/Set;clear()V", ordinal = 0))
    private void celeritas$keepTickingChunks(Set<ChunkPos> tickingChunks) {
        this.celeritas$tickingChunksKept = false;
        if (this.isClient) {
            LongOpenHashSet playerChunks = this.celeritas$lastPlayerChunks;
            this.celeritas$lastPlayerChunks = this.celeritas$playerChunks;
            this.celeritas$playerChunks = playerChunks;
            playerChunks.clear();
            List<PlayerEntity> players = ((World) (Object) this).players;
            for (int i = 0, count = players.size(); i < count; i++) {
                PlayerEntity player = players.get(i);
                playerChunks.add(ChunkPos.toLong(MathHelper.floor(player.x / 16.0), MathHelper.floor(player.z / 16.0)));
            }
            int distance = this.getChunkViewDistance();
            if (distance == this.celeritas$lastDistance && tickingChunks.size() == this.celeritas$lastSize
                    && playerChunks.equals(this.celeritas$lastPlayerChunks)) {
                this.celeritas$tickingChunksKept = true;
                return;
            }
            this.celeritas$lastDistance = distance;
        }
        tickingChunks.clear();
    }

    /^*
     * Fills the set when it was cleared: each player chunk once, and a position is only created the first time it
     * comes up. Returning 0 makes the vanilla loop that follows do nothing.
     ^/
    @Redirect(method = "purgeTickingChunks", at = @At(value = "INVOKE", target = "Ljava/util/List;size()I", ordinal = 0))
    private int celeritas$collectTickingChunks(List<PlayerEntity> players) {
        if (!this.isClient) {
            return players.size();
        }
        Set<ChunkPos> tickingChunks = this.tickingChunks;
        if (this.celeritas$tickingChunksKept) {
            // Forge adds its forced chunks before this point; with those in, the set has to be what it was.
            if (tickingChunks.size() == this.celeritas$lastSize) {
                return 0;
            }
            this.celeritas$tickingChunksKept = false;
        }

        LongOpenHashSet seenChunks = this.celeritas$seenChunks;
        seenChunks.clear();
        int distance = this.getChunkViewDistance();

        it.unimi.dsi.fastutil.longs.LongIterator iterator = this.celeritas$playerChunks.iterator();
        while (iterator.hasNext()) {
            long playerChunk = iterator.nextLong();
            // ChunkPos.toLong: x in the low half, z in the high half
            int chunkX = (int) playerChunk;
            int chunkZ = (int) (playerChunk >>> 32);
            for (int dx = -distance; dx <= distance; dx++) {
                for (int dz = -distance; dz <= distance; dz++) {
                    if (seenChunks.add(ChunkPos.toLong(chunkX + dx, chunkZ + dz))) {
                        tickingChunks.add(new ChunkPos(chunkX + dx, chunkZ + dz));
                    }
                }
            }
        }
        this.celeritas$lastSize = tickingChunks.size();
        return 0;
    }
    *///?}
}
