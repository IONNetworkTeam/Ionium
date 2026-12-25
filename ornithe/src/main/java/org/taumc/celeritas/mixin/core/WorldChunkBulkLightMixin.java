package org.taumc.celeritas.mixin.core;

//? if >=1.8 {
/*import net.minecraft.world.World;
import net.minecraft.world.chunk.WorldChunk;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Redirect;
import org.taumc.celeritas.impl.world.BulkBlockUpdates;

// The sky light and height map of the column a block is placed in; see BulkBlockUpdates.
@Mixin(WorldChunk.class)
public abstract class WorldChunkBulkLightMixin {
    private static final String SET_BLOCK_STATE = "setBlockState(Lnet/minecraft/util/math/BlockPos;Lnet/minecraft/block/state/BlockState;)Lnet/minecraft/block/state/BlockState;";

    @Shadow
    @Final
    private World world;

    @Shadow
    public abstract void populateSkylight();

    @Shadow
    private void resetLightAt(int localX, int y, int localZ) {
    }

    @Shadow
    private void queueLightUpdate(int localX, int localZ) {
    }

    @Redirect(method = SET_BLOCK_STATE, at = @At(value = "INVOKE", target = "Lnet/minecraft/world/chunk/WorldChunk;populateSkylight()V"))
    private void celeritas$deferSectionLight(WorldChunk chunk) {
        if (!BulkBlockUpdates.isDeferring(this.world)) {
            this.populateSkylight();
        }
    }

    @Redirect(method = SET_BLOCK_STATE, at = @At(value = "INVOKE", target = "Lnet/minecraft/world/chunk/WorldChunk;resetLightAt(III)V"))
    private void celeritas$deferColumnLight(WorldChunk chunk, int localX, int y, int localZ) {
        if (!BulkBlockUpdates.isDeferring(this.world)) {
            this.resetLightAt(localX, y, localZ);
        }
    }

    @Redirect(method = SET_BLOCK_STATE, at = @At(value = "INVOKE", target = "Lnet/minecraft/world/chunk/WorldChunk;queueLightUpdate(II)V"))
    private void celeritas$deferNeighbourLight(WorldChunk chunk, int localX, int localZ) {
        if (!BulkBlockUpdates.isDeferring(this.world)) {
            this.queueLightUpdate(localX, localZ);
        }
    }
}
*///?}
