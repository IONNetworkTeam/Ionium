package org.taumc.ionium.launch;

import net.minecraft.launchwrapper.ITweaker;
import net.minecraft.launchwrapper.Launch;
import net.minecraft.launchwrapper.LaunchClassLoader;

import javax.swing.JFrame;
import javax.swing.JOptionPane;
import javax.swing.SwingUtilities;
import javax.swing.UIManager;
import java.awt.Desktop;
import java.awt.GraphicsEnvironment;
import java.awt.Toolkit;
import java.awt.datatransfer.StringSelection;
import java.io.File;
import java.net.URI;
import java.util.ArrayList;
import java.util.List;

/**
 * The jar's TweakClass. Everything else in the jar is Java 21 bytecode, so this class is compiled for Java 8: on a
 * stock Forge 1.8.9 install it still loads and can tell the player what is missing instead of failing with an
 * UnsupportedClassVersionError. When the setup is complete it hands over to Mixin's tweaker, which the manifest
 * used to name directly.
 */
public final class IoniumTweaker implements ITweaker {
    private static final String MIXIN_TWEAKER = "org.spongepowered.asm.launch.MixinTweaker";
    private static final String MIXINS = "org.spongepowered.asm.mixin.Mixins";
    private static final String MIXIN_CONFIG = "mixins.celeritas.json";
    private static final String LAUNCHER_URL = "https://launcher.ion-network.de";
    private static final String SETUP_URL = "https://github.com/IONNetworkTeam/Ionium#setting-it-up-yourself";
    private static final String PRISM_SETUP_URL = "https://github.com/IONNetworkTeam/Ionium#prism-launcher-and-multimc";

    /** Where the game was started from, so the dialog can say what to do about it there. */
    enum GameLauncher {
        PRISM("Prism Launcher"),
        MULTIMC("MultiMC"),
        MINECRAFT("the Minecraft Launcher"),
        UNKNOWN(null);

        final String displayName;

        GameLauncher(String displayName) {
            this.displayName = displayName;
        }

        static GameLauncher detect() {
            // Prism and MultiMC start the game through their own entry point class, which java records here
            String command = System.getProperty("sun.java.command", "");
            if (command.startsWith("org.prismlauncher.")) {
                return PRISM;
            }
            if (command.startsWith("org.multimc.")) {
                return MULTIMC;
            }
            // The official launcher, and the ones built on it like CurseForge, pass this
            if ("minecraft-launcher".equals(System.getProperty("minecraft.launcher.brand"))) {
                return MINECRAFT;
            }
            return UNKNOWN;
        }
    }

    @Override
    public void acceptOptions(List<String> args, File gameDir, File assetsDir, String profile) {
    }

    @Override
    public void injectIntoClassLoader(LaunchClassLoader classLoader) {
        List<String> setupProblems = findSetupProblems(classLoader);
        List<String> problems = new ArrayList<String>(setupProblems);
        // OptiFine's own tweakers; FML has already put every tweaker jar from the mods folder on the class path
        if (classLoader.getResource("optifine/OptiFineForgeTweaker.class") != null
                || classLoader.getResource("optifine/OptiFineTweaker.class") != null) {
            problems.add("OptiFine is installed. Ionium and OptiFine can't run together, so remove one of them.");
        }
        if (!problems.isEmpty()) {
            refuseToStart(problems, setupProblems.isEmpty() ? null : GameLauncher.detect());
        }
        // Not from the constructor: Launch is still iterating this list while it constructs tweakers.
        @SuppressWarnings("unchecked")
        List<String> tweakClasses = (List<String>) Launch.blackboard.get("TweakClasses");
        tweakClasses.add(MIXIN_TWEAKER);
        addMixinConfig(classLoader);
    }

    /**
     * Mixin only reads MixinConfigs from jars whose TweakClass is its own tweaker, so it never finds this jar's config.
     * And when another jar (8to25, ION Client) already brought MixinTweaker, the one queued above is dropped as a
     * duplicate. Register the config directly; Mixin is already running by now, started by that earlier tweaker.
     */
    private static void addMixinConfig(ClassLoader classLoader) {
        try {
            Class.forName(MIXINS, true, classLoader).getMethod("addConfiguration", String.class).invoke(null, MIXIN_CONFIG);
        } catch (Exception e) {
            throw new IllegalStateException("Ionium couldn't register its mixins", e);
        }
    }

    @Override
    public String getLaunchTarget() {
        return "net.minecraft.client.main.Main";
    }

    @Override
    public String[] getLaunchArguments() {
        return new String[0];
    }

    /** What the launcher has to change; an empty list when the launch setup itself is fine. */
    private static List<String> findSetupProblems(ClassLoader classLoader) {
        List<String> problems = new ArrayList<String>();
        int java = javaVersion();
        if (java < 21) {
            problems.add("The game is running on Java " + java + ", but Ionium needs Java 21 or newer.");
        }
        // LWJGL 2 has no org.lwjgl.Version; look the class file up so nothing gets loaded this early
        if (classLoader.getResource("org/lwjgl/Version.class") == null) {
            problems.add("LWJGL 3 isn't loaded. The game is using the old LWJGL 2.");
        }
        if (classLoader.getResource(MIXIN_TWEAKER.replace('.', '/') + ".class") == null) {
            problems.add("Mixin isn't loaded.");
        }
        return problems;
    }

    private static int javaVersion() {
        String spec = System.getProperty("java.specification.version", "0");
        if (spec.startsWith("1.")) {
            spec = spec.substring(2);
        }
        try {
            return Integer.parseInt(spec);
        } catch (NumberFormatException e) {
            return 0;
        }
    }

    /**
     * @param launcher where the game was started from, or null when nothing about the launch setup is wrong and only
     *                 the listed problems (OptiFine) need fixing
     */
    private static void refuseToStart(List<String> problems, GameLauncher launcher) {
        StringBuilder message = new StringBuilder("Ionium can't start:\n");
        for (String problem : problems) {
            message.append("\n\u2022 ").append(problem);
        }
        message.append("\n\n");
        if (launcher != null) {
            message.append(advice(launcher)).append("\n\n");
        }
        message.append("To play without Ionium, remove it from your mods folder. The game will close now.");
        System.err.println("[Ionium] " + message);

        if (!GraphicsEnvironment.isHeadless()) {
            try {
                showDialog(message.toString(), launcher);
            } catch (Throwable t) {
                System.err.println("[Ionium] Couldn't show the setup dialog: " + t);
            }
        }
        // FML's security manager blocks System.exit here, so stop the launch by failing it
        StringBuilder error = new StringBuilder("Ionium can't start:");
        for (String problem : problems) {
            error.append(' ').append(problem);
        }
        if (launcher != null) {
            error.append(" Setup steps: ").append(setupUrl(launcher));
        }
        throw new IllegalStateException(error.toString());
    }

    private static String advice(GameLauncher launcher) {
        switch (launcher) {
            case PRISM:
            case MULTIMC:
                return "Your " + launcher.displayName + " instance needs Java 21, RetroFuturaBootstrap and LWJGL 3.\n"
                        + "\"Setup steps\" shows how to change it. The ION Launcher does all of this for you.";
            case MINECRAFT:
                return "The Minecraft Launcher (and CurseForge, which uses it) can't swap LWJGL 2 for LWJGL 3.\n"
                        + "Use the ION Launcher, or Prism Launcher with the steps under \"Setup steps\".";
            default:
                return "The ION Launcher sets up everything Ionium needs. To use another launcher,\n"
                        + "see \"Setup steps\".";
        }
    }

    private static String setupUrl(GameLauncher launcher) {
        return launcher == GameLauncher.PRISM || launcher == GameLauncher.MULTIMC ? PRISM_SETUP_URL : SETUP_URL;
    }

    private static void showDialog(final String message, final GameLauncher launcher) throws Exception {
        SwingUtilities.invokeAndWait(new Runnable() {
            @Override
            public void run() {
                try {
                    UIManager.setLookAndFeel(UIManager.getSystemLookAndFeelClassName());
                } catch (Exception ignored) {
                }
                // An owner of our own instead of Swing's shared hidden frame: it gives the dialog a taskbar entry,
                // and once it's disposed AWT can shut down instead of keeping the JVM alive.
                JFrame owner = new JFrame("Ionium");
                try {
                    owner.setUndecorated(true);
                    owner.setIconImage(Toolkit.getDefaultToolkit().getImage(
                            IoniumTweaker.class.getResource("/assets/ionium/icon.png")));
                    owner.setLocationRelativeTo(null);
                    owner.setVisible(true);
                    if (launcher == null) {
                        JOptionPane.showMessageDialog(owner, message, "Ionium can't start", JOptionPane.ERROR_MESSAGE);
                        return;
                    }
                    // Prism and MultiMC players can fix the instance they already have, so lead with that
                    boolean instance = launcher == GameLauncher.PRISM || launcher == GameLauncher.MULTIMC;
                    Object[] options = instance
                            ? new Object[]{"Setup steps", "Get the ION Launcher", "Close"}
                            : new Object[]{"Get the ION Launcher", "Setup steps", "Close"};
                    int choice = JOptionPane.showOptionDialog(owner, message, "Ionium can't start",
                            JOptionPane.DEFAULT_OPTION, JOptionPane.ERROR_MESSAGE, null, options, options[0]);
                    if (choice == 0 || choice == 1) {
                        boolean setup = (choice == 0) == instance;
                        browse(owner, setup ? setupUrl(launcher) : LAUNCHER_URL);
                    }
                } finally {
                    owner.dispose();
                }
            }
        });
    }

    private static void browse(JFrame owner, String url) {
        try {
            if (Desktop.isDesktopSupported() && Desktop.getDesktop().isSupported(Desktop.Action.BROWSE)) {
                Desktop.getDesktop().browse(URI.create(url));
                return;
            }
        } catch (Exception ignored) {
        }
        String copied = "";
        try {
            Toolkit.getDefaultToolkit().getSystemClipboard().setContents(new StringSelection(url), null);
            copied = "\nThe link is on your clipboard.";
        } catch (Exception ignored) {
        }
        JOptionPane.showMessageDialog(owner, "Open " + url + " in your browser." + copied, "Ionium",
                JOptionPane.INFORMATION_MESSAGE);
    }
}
