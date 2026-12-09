package org.taumc.celeritas.impl.gui;

//? if >=1.8 {
/*import net.minecraft.client.Minecraft;
import net.minecraft.client.options.GameOptions;
import org.taumc.celeritas.api.options.structure.OptionStorage;

// The vanilla options (options.txt).
public class GameOptionsStorage implements OptionStorage<GameOptions> {
    @Override
    public GameOptions getData() {
        return Minecraft.getInstance().options;
    }

    @Override
    public void save() {
        this.getData().save();
    }
}
*///?}
