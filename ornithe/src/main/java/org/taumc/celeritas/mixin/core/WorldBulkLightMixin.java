package org.taumc.celeritas.mixin.core;

//? if >=1.8 {
/*import net.minecraft.util.math.BlockPos;
import net.minecraft.world.World;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Redirect;
import org.taumc.celeritas.impl.world.BulkBlockUpdates;

// The light around the block itself; see BulkBlockUpdates.
@Mixin(World.class)
public class WorldBulkLightMixin {
    @Redirect(method = "setBlockState(Lnet/minecraft/util/math/BlockPos;Lnet/minecraft/block/state/BlockState;I)Z",
            at = @At(value = "INVOKE", target = "Lnet/minecraft/world/World;checkLight(Lnet/minecraft/util/math/BlockPos;)Z"))
    private boolean celeritas$deferLight(World world, BlockPos pos) {
        return !BulkBlockUpdates.isDeferring(world) && world.checkLight(pos);
    }
}
*///?}
