package org.taumc.celeritas.impl;

import java.io.IOException;
import java.io.Reader;
import java.io.Writer;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;
import java.util.ArrayList;
import java.util.List;
import java.util.Properties;
import java.util.function.BooleanSupplier;

/**
 * The switches for everything Ionium does beyond terrain, kept in config/ionium.properties and shown on the Ionium
 * page of the video settings. Each of them replaces a piece of vanilla rendering, so when something looks wrong a
 * player can turn them off one at a time to find out which it is. The fields are read every frame, so a change
 * applies at once. A system property of the same name with "ionium." in front (-Dionium.textCache=false) sets the
 * value the game starts with, whatever the file says.
 */
public final class IoniumConfig {
    private static final String FILE = "ionium.properties";
    private static final List<Option> OPTIONS = new ArrayList<>();

    public static boolean ENTITY_BATCHING = option("entityBatching", true, () -> IoniumConfig.ENTITY_BATCHING,
            "Draw the models of all entities in a frame together instead of one model part at a time.",
            "Turn this off first when mobs, players or armour look wrong.");
    public static boolean ENTITY_INSTANCING = option("entityInstancing", true, () -> IoniumConfig.ENTITY_INSTANCING,
            "Let the graphics card build the entity models from one shared cube (needs OpenGL 3.3).",
            "With this off the models are still drawn together, just from plain vertices. No effect when",
            "entityBatching is off.");
    public static boolean BLOCK_ENTITY_BATCHING = option("blockEntityBatching", true, () -> IoniumConfig.BLOCK_ENTITY_BATCHING,
            "Draw the models of chests, skulls, banners and enchanting table books together, like those of",
            "entities. Turn this off when one of them looks wrong. No effect when entityBatching is off.");
    public static boolean ENTITY_CULLING = option("entityCulling", true, () -> IoniumConfig.ENTITY_CULLING,
            "Skip entities that are outside the view. Turn this off when entities vanish at the screen edge.");
    public static boolean TEXT_CACHE = option("textCache", true, () -> IoniumConfig.TEXT_CACHE,
            "Keep text that is drawn every frame (name tags, signs, the HUD) on the graphics card.",
            "Turn this off when text is missing, garbled or has the wrong colour.");
    public static boolean FAST_BANNERS = option("fastBanners", true, () -> IoniumConfig.FAST_BANNERS,
            "Build banner pattern textures on the graphics card.",
            "Turn this off when banner patterns look wrong.");
    public static boolean ANIMATE_VISIBLE_ONLY = option("animateVisibleOnly", true, () -> IoniumConfig.ANIMATE_VISIBLE_ONLY,
            "Only animate the textures (water, lava, fire, portals) that are on screen.",
            "Turn this off when an animated texture stands still.");
    public static boolean FAST_PARTICLES = option("fastParticles", true, () -> IoniumConfig.FAST_PARTICLES,
            "Look up the light of a particle once per tick instead of once per frame, write its corners to",
            "the graphics card in one go and skip particles outside the view.",
            "Turn this off when particles are missing, too dark or too bright.");
    public static boolean VANILLA_CHUNK_LIGHTING = option("vanillaChunkLighting", true, () -> IoniumConfig.VANILLA_CHUNK_LIGHTING,
            "Light blocks the way vanilla does instead of with the Forge light pipeline, which makes chunks",
            "build about twice as fast. Forge shades a few partial blocks and plants slightly differently;",
            "turn this off to get that look back.");
    public static boolean FAST_BLOCK_RENDERER = option("fastBlockRenderer", true, () -> IoniumConfig.FAST_BLOCK_RENDERER,
            "Build the blocks of a chunk with the block renderer of Ionium, which makes chunks build faster.",
            "Turn this off when blocks are missing or look wrong, or when a mod changes how block models",
            "are drawn. No effect when vanillaChunkLighting is off.");
    public static boolean BULK_BLOCK_UPDATES = option("bulkBlockUpdates", true, () -> IoniumConfig.BULK_BLOCK_UPDATES,
            "Light the blocks a server changes in large numbers (a pasted schematic) once at the end instead of",
            "after every block, which froze the game for up to a minute. Turn this off when light looks wrong",
            "after a paste.");
    public static boolean CONSTANT_SKY = option("constantSky", true, () -> IoniumConfig.CONSTANT_SKY,
            "Show the same sky at every height. Without this 1.8 darkens the sky and the fog when you are low",
            "in the world and paints the lower half of the sky black below sea level.");

    static {
        if (!isComplete()) {
            write();
        }
    }

    private IoniumConfig() {
    }

    /** The switches that are off, for the F3 screen and bug reports. Empty when everything is on. */
    public static List<String> disabledOptions() {
        List<String> disabled = new ArrayList<>();
        for (Option option : OPTIONS) {
            if (!option.current.getAsBoolean()) {
                disabled.add(option.key);
            }
        }
        return disabled;
    }

    /** Writes the switches as they are now to the file; called after they were changed in the settings screen. */
    public static void save() {
        for (Option option : OPTIONS) {
            option.inFile = option.current.getAsBoolean();
        }
        write();
    }

    private static Properties file;

    private static boolean option(String key, boolean fallback, BooleanSupplier current, String... comment) {
        if (file == null) {
            file = load();
        }
        String stored = file.getProperty(key);
        boolean inFile = stored == null ? fallback : !"false".equalsIgnoreCase(stored.trim());
        String override = System.getProperty("ionium." + key);
        boolean value = override == null ? inFile : !"false".equalsIgnoreCase(override.trim());
        OPTIONS.add(new Option(key, inFile, current, stored != null, comment));
        return value;
    }

    private static Path path() {
        return Paths.get("config", FILE);
    }

    private static Properties load() {
        Properties properties = new Properties();
        Path path = path();
        if (Files.isRegularFile(path)) {
            try (Reader reader = Files.newBufferedReader(path, StandardCharsets.UTF_8)) {
                properties.load(reader);
            } catch (IOException | IllegalArgumentException e) {
                System.out.println("[Ionium] could not read " + path + ", using the defaults: " + e);
            }
        }
        return properties;
    }

    /** False when the file is missing or does not list every switch yet; it is then written out in full. */
    private static boolean isComplete() {
        boolean complete = Files.isRegularFile(path());
        for (Option option : OPTIONS) {
            complete &= option.stored;
        }
        return complete;
    }

    private static void write() {
        StringBuilder text = new StringBuilder();
        text.append("# Ionium settings. The same switches are in the game under Options > Video Settings > Ionium.\n");
        text.append("# Changes made here apply the next time the game starts.\n");
        text.append("# Everything here is on by default. If something looks wrong, set one switch at a time to false\n");
        text.append("# to find the cause, and tell us which one it was: https://github.com/IONNetworkTeam/Ionium/issues\n");
        for (Option option : OPTIONS) {
            text.append('\n');
            for (String line : option.comment) {
                text.append("# ").append(line).append('\n');
            }
            text.append(option.key).append('=').append(option.inFile).append('\n');
        }
        try {
            Path path = path();
            Files.createDirectories(path.getParent());
            try (Writer writer = Files.newBufferedWriter(path, StandardCharsets.UTF_8)) {
                writer.write(text.toString());
            }
        } catch (IOException | RuntimeException e) {
            System.out.println("[Ionium] could not write " + path() + ": " + e);
        }
    }

    private static final class Option {
        final String key;
        boolean inFile;
        final BooleanSupplier current;
        final boolean stored;
        final String[] comment;

        Option(String key, boolean inFile, BooleanSupplier current, boolean stored, String[] comment) {
            this.key = key;
            this.inFile = inFile;
            this.current = current;
            this.stored = stored;
            this.comment = comment;
        }
    }
}
