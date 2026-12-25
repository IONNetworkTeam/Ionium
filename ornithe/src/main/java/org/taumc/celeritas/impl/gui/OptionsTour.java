package org.taumc.celeritas.impl.gui;

//? if >=1.8 {
/*import net.minecraft.client.Minecraft;
import net.minecraft.client.util.ScreenshotUtils;

// -Dionium.debug.optionsTour="wait:200;open;wait:20;shot:general;click:120,60;wait:5;shot:tab" walks through the
// video settings without a person at the keyboard, for checking the screen on the benchmark machine. Steps:
// open, close, f3, fx (falling blocks and explosion particles in front of the camera), click:x,y (in scaled screen coordinates), shot:name (saved to the screenshots folder), wait:ticks.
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
            } else if (step.equals("fx") && minecraft.world != null && minecraft.player != null) {
                // A burst of falling blocks and explosion particles in front of the camera, client side only
                double yaw = Math.toRadians(minecraft.player.yaw), pitch = Math.toRadians(minecraft.player.pitch);
                double cx = minecraft.player.x - Math.sin(yaw) * Math.cos(pitch) * 8.0;
                double cy = minecraft.player.y + minecraft.player.getEyeHeight() - Math.sin(pitch) * 8.0;
                double cz = minecraft.player.z + Math.cos(yaw) * Math.cos(pitch) * 8.0;
                java.util.Random random = new java.util.Random(7);
                for (int i = 0; i < 16; i++) {
                    net.minecraft.entity.FallingBlockEntity block = new net.minecraft.entity.FallingBlockEntity(minecraft.world,
                            cx + random.nextGaussian() * 2.0, cy + random.nextGaussian() * 2.0, cz + random.nextGaussian() * 2.0,
                            (i % 2 == 0 ? net.minecraft.block.Blocks.STAINED_GLASS : net.minecraft.block.Blocks.WOOL).getStateFromMetadata(i));
                    block.velocityY = 0.3;
                    minecraft.world.addEntity(-1000 - i, block);
                }
                minecraft.world.addParticle(net.minecraft.entity.particle.ParticleType.EXPLOSION_LARGE, cx, cy, cz, 0.0, 0.0, 0.0);
                for (int i = 0; i < 40; i++) {
                    minecraft.world.addParticle(net.minecraft.entity.particle.ParticleType.EXPLOSION_NORMAL,
                            cx + random.nextGaussian(), cy + random.nextGaussian(), cz + random.nextGaussian(), 0.0, 0.0, 0.0);
                    minecraft.world.addParticle(net.minecraft.entity.particle.ParticleType.FIREWORKS_SPARK,
                            cx + random.nextGaussian(), cy + random.nextGaussian(), cz + random.nextGaussian(), 0.0, 0.1, 0.0);
                }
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
