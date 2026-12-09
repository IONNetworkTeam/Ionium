package org.taumc.celeritas.impl.gui;

//? if >=1.8 {
/*import net.minecraft.client.Minecraft;
import net.minecraft.client.util.ScreenshotUtils;

// -Dionium.debug.optionsTour="wait:200;open;wait:20;shot:general;click:120,60;wait:5;shot:tab" walks through the
// video settings without a person at the keyboard, for checking the screen on the benchmark machine. Steps:
// open, close, f3, click:x,y (in scaled screen coordinates), shot:name (saved to the screenshots folder), wait:ticks.
public final class OptionsTour {
    private static final String SCRIPT = System.getProperty("ionium.debug.optionsTour");
    public static final boolean ENABLED = SCRIPT != null && !SCRIPT.isEmpty();

    private static final String[] STEPS = ENABLED ? SCRIPT.split(";") : new String[0];
    private static int next;
    private static int waiting;

    private OptionsTour() {
    }

    public static void tick() {
        if (waiting > 0) {
            waiting--;
            return;
        }
        if (next >= STEPS.length) {
            return;
        }
        String step = STEPS[next++].trim();
        String argument = step.contains(":") ? step.substring(step.indexOf(":") + 1) : "";
        Minecraft minecraft = Minecraft.getInstance();
        try {
            if (step.startsWith("wait")) {
                waiting = Integer.parseInt(argument);
            } else if (step.equals("open")) {
                minecraft.openScreen(new IoniumVideoOptionsScreen(null));
            } else if (step.equals("close")) {
                minecraft.openScreen(null);
            } else if (step.equals("f3")) {
                minecraft.options.debugEnabled = !minecraft.options.debugEnabled;
            } else if (step.startsWith("click") && minecraft.screen instanceof IoniumVideoOptionsScreen screen) {
                String[] at = argument.split(",");
                screen.click(Integer.parseInt(at[0].trim()), Integer.parseInt(at[1].trim()));
            } else if (step.startsWith("shot")) {
                ScreenshotUtils.saveScreenshot(minecraft.runDir, "ionium-" + argument + ".png", minecraft.width, minecraft.height,
                        minecraft.getRenderTarget());
            }
            System.out.println("[Ionium] options tour: " + step);
        } catch (RuntimeException e) {
            System.out.println("[Ionium] options tour step " + step + " failed: " + e);
        }
    }
}
*///?}
