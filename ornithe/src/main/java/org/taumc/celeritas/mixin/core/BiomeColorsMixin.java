package org.taumc.celeritas.mixin.core;

//? if >=1.8 {
/*import net.minecraft.client.world.color.BiomeColors;
import net.minecraft.util.math.BlockPos;
import net.minecraft.world.WorldView;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;
import org.taumc.celeritas.impl.world.WorldSlice;
import org.taumc.celeritas.impl.world.biome.BiomeTint;

/^*
 * Serves the blended grass, foliage and water colours from the slice cache while a chunk is being meshed. Vanilla
 * averages nine biome lookups per tinted block, each one a chunk lookup through the world.
 ^/
@Mixin(BiomeColors.class)
public class BiomeColorsMixin {
    @Inject(method = "getGrassColor", at = @At("HEAD"), cancellable = true)
    private static void celeritas$cachedGrassColor(WorldView world, BlockPos pos, CallbackInfoReturnable<Integer> cir) {
        if (world instanceof WorldSlice slice) {
            cir.setReturnValue(slice.getBlockTint(pos, BiomeTint.GRASS));
        }
    }

    @Inject(method = "getFoliageColor", at = @At("HEAD"), cancellable = true)
    private static void celeritas$cachedFoliageColor(WorldView world, BlockPos pos, CallbackInfoReturnable<Integer> cir) {
        if (world instanceof WorldSlice slice) {
            cir.setReturnValue(slice.getBlockTint(pos, BiomeTint.FOLIAGE));
        }
    }

    @Inject(method = "getWaterColor", at = @At("HEAD"), cancellable = true)
    private static void celeritas$cachedWaterColor(WorldView world, BlockPos pos, CallbackInfoReturnable<Integer> cir) {
        if (world instanceof WorldSlice slice) {
            cir.setReturnValue(slice.getBlockTint(pos, BiomeTint.WATER));
        }
    }
}
*///?}
