package org.taumc.celeritas.mixin.core;

//? if >=1.8 {
/*import net.minecraft.block.state.BlockState;
import net.minecraft.client.world.ClientWorld;
import net.minecraft.util.math.BlockPos;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;
import org.taumc.celeritas.impl.world.BulkBlockUpdates;

@Mixin(ClientWorld.class)
public class ClientWorldBulkMixin {
    @Inject(method = "setBlockStateFromPacket", at = @At("HEAD"))
    private void celeritas$countBlockUpdate(BlockPos pos, BlockState state, CallbackInfoReturnable<Boolean> cir) {
        BulkBlockUpdates.beforeBlockUpdate((ClientWorld) (Object) this, pos);
    }
}
*///?}
