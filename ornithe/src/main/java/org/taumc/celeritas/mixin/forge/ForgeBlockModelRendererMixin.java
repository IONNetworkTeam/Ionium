package org.taumc.celeritas.mixin.forge;

//? if >=1.8 {
/*import com.mojang.blaze3d.vertex.BufferBuilder;
import net.minecraft.block.Block;
import net.minecraft.client.resource.model.BakedModel;
import net.minecraft.util.math.BlockPos;
import net.minecraft.world.WorldView;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Redirect;
import org.taumc.celeritas.impl.compat.ForgeCompat;
import org.taumc.celeritas.impl.world.WorldSlice;

/^*
 * Forge sends every block model through its light pipeline, which unpacks each quad, lights it per vertex from a
 * light matrix and packs it again. On the chunk builders that is more than half of the time a section takes. Forge
 * keeps the vanilla renderer around behind its forgeLightPipelineEnabled setting; this takes that branch while a
 * chunk is meshed from a world slice, which halves the meshing time. Blocks drawn elsewhere (pistons, falling
 * blocks) are not touched. Only applied on Forge.
 ^/
@Mixin(targets = "net.minecraftforge.client.model.pipeline.ForgeBlockModelRenderer", remap = false)
public class ForgeBlockModelRendererMixin {
    // renderModelStandard and renderModelAmbientOcclusion
    @Redirect(method = { "func_178258_b", "func_178265_a" },
            at = @At(value = "FIELD", target = "Lnet/minecraftforge/common/ForgeModContainer;forgeLightPipelineEnabled:Z"))
    private boolean celeritas$vanillaLightingForChunks(WorldView world, BakedModel model, Block block, BlockPos pos, BufferBuilder buffer, boolean cull) {
        if (org.taumc.celeritas.impl.IoniumConfig.VANILLA_CHUNK_LIGHTING && world instanceof WorldSlice) {
            return false;
        }
        return ForgeCompat.isLightPipelineEnabled();
    }
}
*///?}
