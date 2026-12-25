package org.taumc.celeritas.mixin.core;

//? if >=1.8 {
/*import net.minecraft.client.gui.overlay.DebugOverlay;
import net.minecraft.text.Formatting;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;
import org.taumc.celeritas.impl.IoniumConfig;
import org.taumc.celeritas.impl.debug.CeleritasDebugStrings;
import org.taumc.celeritas.impl.render.entity.batch.EntityModelBatcher;

import java.util.List;

@Mixin(DebugOverlay.class)
public class DebugOverlayMixin {
    @Inject(method = "getSystemInfo", at = @At("RETURN"))
    private void appendCeleritasSystemInfo(CallbackInfoReturnable<List<String>> cir) {
        var strings = cir.getReturnValue();
        strings.add("");
        strings.addAll(CeleritasDebugStrings.getStringsToRender().stream().map(pair -> {
            // TODO
            if (pair.right() == 0xFF55FF55) {
                return Formatting.GREEN + pair.left();
            } else {
                return pair.left();
            }
        }).toList());
        // What a bug report needs besides the version: how entities are drawn, and which switches are off
        strings.add("Entity models: " + EntityModelBatcher.describeMode());
        strings.add("Block models: " + (!IoniumConfig.FAST_BLOCK_RENDERER ? "vanilla"
                : !IoniumConfig.VANILLA_CHUNK_LIGHTING && org.taumc.celeritas.impl.compat.ForgeCompat.PRESENT ? "vanilla (Forge lighting)" : "Ionium"));
        strings.add("Block entities: " + org.taumc.celeritas.impl.render.FrameStats.describeBlockEntities());
        strings.add("Particles: " + org.taumc.celeritas.impl.render.FrameStats.describeParticles());
        List<String> disabled = IoniumConfig.disabledOptions();
        if (!disabled.isEmpty()) {
            strings.add(Formatting.YELLOW + "Off: " + String.join(", ", disabled));
        }
    }
}
*///?}