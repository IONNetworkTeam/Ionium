package org.taumc.celeritas.impl.gui;

//? if >=1.8 {
/*import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.screen.Screen;
import net.minecraft.client.sound.instance.SimpleSoundInstance;
import net.minecraft.resource.Identifier;
import org.embeddedt.embeddium.impl.gui.framework.InteractionContext;

public enum IoniumInteractionContext implements InteractionContext {
    INSTANCE;

    @Override
    public boolean isSpecialKeyDown(SpecialKey key) {
        return switch (key) {
            case SHIFT -> Screen.isShiftDown();
            case CTRL -> Screen.isControlDown();
            case ALT -> Screen.isAltDown();
        };
    }

    @Override
    public void playClickSound() {
        Minecraft.getInstance().getSoundManager().play(SimpleSoundInstance.of(new Identifier("gui.button.press"), 1.0F));
    }
}
*///?}
