package org.taumc.celeritas.impl.gui;

//? if >=1.8 {
/*import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.screen.Screen;
import net.minecraft.client.render.Window;
import org.embeddedt.embeddium.impl.gui.CeleritasVideoOptionsController;
import org.lwjgl.input.Mouse;
import org.taumc.celeritas.api.options.structure.OptionFlag;

import java.util.Arrays;
import java.util.Set;

// The video settings screen: the Sodium options layout from the shared code, on a 1.8.9 screen.
public class IoniumVideoOptionsScreen extends Screen {
    private final Screen parent;
    private final CeleritasVideoOptionsController controller;
    private final IoniumDrawContext drawContext = new IoniumDrawContext();

    private int lastMouseX = -1, lastMouseY = -1;
    private int shownGuiScale;

    public IoniumVideoOptionsScreen(Screen parent) {
        this.parent = parent;
        this.shownGuiScale = Minecraft.getInstance().options.guiScale;
        this.controller = new CeleritasVideoOptionsController(this::close, Arrays.asList(
                IoniumOptionPages.general(),
                IoniumOptionPages.quality(),
                IoniumOptionPages.ionium()
        ), this.drawContext) {
            @Override
            protected void applyFlagSideEffects(Set<OptionFlag> flags) {
                super.applyFlagSideEffects(flags);
                IoniumVideoOptionsScreen.this.applied(flags);
            }
        };
    }

    private void close() {
        this.minecraft.openScreen(this.parent);
    }

    private void applied(Set<OptionFlag> flags) {
        Minecraft client = this.minecraft;
        if (client.world != null && flags.contains(OptionFlag.REQUIRES_RENDERER_RELOAD)) {
            client.worldRenderer.reload();
        }
        if (flags.contains(OptionFlag.REQUIRES_ASSET_RELOAD)) {
            client.getBlocksAtlas().setMaxMipLevel(client.options.mipmapLevels);
            client.reloadResourcesSync();
        }
        if (client.options.guiScale != this.shownGuiScale) {
            // lay the screen out again for the new scale
            this.shownGuiScale = client.options.guiScale;
            Window window = new Window(client);
            this.init(client, window.getWidth(), window.getHeight());
        }
    }

    @Override
    public void init() {
        this.controller.init(this.width, this.height);
    }

    @Override
    public void render(int mouseX, int mouseY, float tickDelta) {
        this.renderBackground();
        this.controller.render(this.drawContext, mouseX, mouseY, tickDelta);
    }

    @Override
    protected void keyPressed(char chr, int key) {
        // Escape goes back to the options instead of closing every screen
        if (key == 1) {
            this.close();
        }
    }

    @Override
    protected void mouseClicked(int mouseX, int mouseY, int button) {
        this.controller.getFrame().mouseClicked(IoniumInteractionContext.INSTANCE, mouseX, mouseY, button);
        this.lastMouseX = mouseX;
        this.lastMouseY = mouseY;
    }

    @Override
    protected void mouseReleased(int mouseX, int mouseY, int button) {
        this.controller.getFrame().mouseReleased(IoniumInteractionContext.INSTANCE, mouseX, mouseY, button);
        this.lastMouseX = -1;
        this.lastMouseY = -1;
    }

    @Override
    protected void mouseDragged(int mouseX, int mouseY, int button, long duration) {
        if (this.lastMouseX != -1 && this.lastMouseY != -1) {
            this.controller.getFrame().mouseDragged(IoniumInteractionContext.INSTANCE, mouseX, mouseY, button,
                    mouseX - this.lastMouseX, mouseY - this.lastMouseY);
        }
        this.lastMouseX = mouseX;
        this.lastMouseY = mouseY;
    }

    // A click without a mouse, for OptionsTour.
    void click(int mouseX, int mouseY) {
        this.mouseClicked(mouseX, mouseY, 0);
        this.mouseReleased(mouseX, mouseY, 0);
    }

    @Override
    public void handleMouse() {
        super.handleMouse();
        int wheel = Mouse.getEventDWheel();
        if (wheel != 0) {
            int mouseX = Mouse.getEventX() * this.width / this.minecraft.width;
            int mouseY = this.height - Mouse.getEventY() * this.height / this.minecraft.height - 1;
            this.controller.getFrame().mouseScrolled(IoniumInteractionContext.INSTANCE, mouseX, mouseY, 0, wheel > 0 ? 1 : -1);
        }
    }
}
*///?}
