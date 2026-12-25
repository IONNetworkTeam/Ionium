package org.taumc.celeritas.mixin.core;

//? if >=1.8 {
/*import net.minecraft.client.gui.screen.Screen;
import net.minecraft.client.gui.screen.options.OptionsScreen;
import net.minecraft.client.gui.widget.ButtonWidget;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import org.taumc.celeritas.impl.gui.IoniumVideoOptionsScreen;

// Video Settings opens the Ionium settings screen. With Shift held it opens the vanilla screen, for the settings
// other mods add there.
@Mixin(OptionsScreen.class)
public abstract class OptionsScreenMixin extends Screen {
    @Inject(method = "buttonClicked", at = @At("HEAD"), cancellable = true, require = 0)
    private void celeritas$openVideoOptions(ButtonWidget button, CallbackInfo ci) {
        if (button.active && button.id == 101 && !Screen.isShiftDown()) {
            this.minecraft.options.save();
            this.minecraft.openScreen(new IoniumVideoOptionsScreen(this));
            ci.cancel();
        }
    }
}
*///?}
