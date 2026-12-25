package org.taumc.celeritas.mixin.core;

//? if >=1.8 {
/*import net.minecraft.client.world.ClientWorld;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import org.taumc.celeritas.impl.gui.OptionsTour;

// Drives the scripted walk through the video settings (see OptionsTour). Does nothing without its system property.
@Mixin(ClientWorld.class)
public class OptionsTourMixin {
    @Inject(method = "tick", at = @At("HEAD"), require = 0)
    private void celeritas$optionsTour(CallbackInfo ci) {
        if (OptionsTour.ENABLED) {
            OptionsTour.tick();
        }
    }
}
*///?}
