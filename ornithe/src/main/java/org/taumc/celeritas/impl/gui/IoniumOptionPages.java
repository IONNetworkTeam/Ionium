package org.taumc.celeritas.impl.gui;

//? if >=1.8 {
/*import net.minecraft.client.Minecraft;
import net.minecraft.client.options.GameOptions;
import org.embeddedt.embeddium.impl.gui.framework.TextComponent;
import org.lwjgl.opengl.Display;
import org.taumc.celeritas.api.options.OptionIdentifier;
import org.taumc.celeritas.api.options.control.ControlValueFormatter;
import org.taumc.celeritas.api.options.control.CyclingControl;
import org.taumc.celeritas.api.options.control.SliderControl;
import org.taumc.celeritas.api.options.control.TickBoxControl;
import org.taumc.celeritas.api.options.structure.OptionFlag;
import org.taumc.celeritas.api.options.structure.OptionGroup;
import org.taumc.celeritas.api.options.structure.OptionImpact;
import org.taumc.celeritas.api.options.structure.OptionImpl;
import org.taumc.celeritas.api.options.structure.OptionPage;
import org.taumc.celeritas.api.options.structure.StandardOptions;
import org.taumc.celeritas.impl.Celeritas;
import org.taumc.celeritas.impl.IoniumConfig;

import java.util.ArrayList;
import java.util.List;
import java.util.function.BiConsumer;
import java.util.function.Function;

// The pages of the video settings on 1.8.9: the vanilla settings sorted the way Sodium sorts them, and one page
// with the Ionium switches.
public class IoniumOptionPages {
    private static final GameOptionsStorage vanillaOpts = new GameOptionsStorage();
    private static final IoniumConfigStorage ioniumOpts = new IoniumConfigStorage();

    private static final OptionIdentifier<Void> PAGE_IONIUM = OptionIdentifier.create(Celeritas.MODID, "ionium");
    private static final OptionIdentifier<Void> GROUP_ENTITIES = OptionIdentifier.create(Celeritas.MODID, "ionium_entities");
    private static final OptionIdentifier<Void> GROUP_TEXT = OptionIdentifier.create(Celeritas.MODID, "ionium_text");
    private static final OptionIdentifier<Void> GROUP_SKY = OptionIdentifier.create(Celeritas.MODID, "ionium_sky");
    private static final OptionIdentifier<Void> GROUP_CHUNKS = OptionIdentifier.create(Celeritas.MODID, "ionium_chunks");

    public static OptionPage general() {
        List<OptionGroup> groups = new ArrayList<>();
        groups.add(OptionGroup.createBuilder()
                .setId(StandardOptions.Group.RENDERING)
                .add(OptionImpl.createBuilder(int.class, vanillaOpts)
                        .setId(StandardOptions.Option.RENDER_DISTANCE.cast())
                        .setName(TextComponent.translatable("options.renderDistance"))
                        .setTooltip(TextComponent.translatable("sodium.options.view_distance.tooltip"))
                        .setControl(option -> new SliderControl(option, 2, 32, 1, ControlValueFormatter.translateVariable("ionium.options.chunks")))
                        .setBinding((options, value) -> options.viewDistance = value, options -> options.viewDistance)
                        .setImpact(OptionImpact.HIGH)
                        .setFlags(OptionFlag.REQUIRES_RENDERER_RELOAD)
                        .build())
                .add(OptionImpl.createBuilder(int.class, vanillaOpts)
                        .setId(StandardOptions.Option.BRIGHTNESS.cast())
                        .setName(TextComponent.translatable("options.gamma"))
                        .setTooltip(TextComponent.translatable("sodium.options.brightness.tooltip"))
                        .setControl(option -> new SliderControl(option, 0, 100, 1, ControlValueFormatter.brightness()))
                        .setBinding((options, value) -> options.gamma = value * 0.01F, options -> Math.round(options.gamma * 100.0F))
                        .build())
                .build());

        groups.add(OptionGroup.createBuilder()
                .setId(StandardOptions.Group.WINDOW)
                .add(OptionImpl.createBuilder(int.class, vanillaOpts)
                        .setId(StandardOptions.Option.GUI_SCALE.cast())
                        .setName(TextComponent.translatable("options.guiScale"))
                        .setTooltip(TextComponent.translatable("sodium.options.gui_scale.tooltip"))
                        .setControl(option -> new SliderControl(option, 0, 3, 1, ControlValueFormatter.guiScale()))
                        .setBinding((options, value) -> options.guiScale = value, options -> options.guiScale)
                        .build())
                .add(OptionImpl.createBuilder(boolean.class, vanillaOpts)
                        .setId(StandardOptions.Option.FULLSCREEN.cast())
                        .setName(TextComponent.translatable("options.fullscreen"))
                        .setTooltip(TextComponent.translatable("sodium.options.fullscreen.tooltip"))
                        .setControl(TickBoxControl::new)
                        .setBinding((options, value) -> {
                            // toggleFullscreen writes the mode the game ended up in back to the options
                            if (options.fullscreen != value) {
                                Minecraft.getInstance().toggleFullscreen();
                            }
                        }, options -> options.fullscreen)
                        .build())
                .add(OptionImpl.createBuilder(boolean.class, vanillaOpts)
                        .setId(StandardOptions.Option.VSYNC.cast())
                        .setName(TextComponent.translatable("options.vsync"))
                        .setTooltip(TextComponent.translatable("sodium.options.v_sync.tooltip"))
                        .setControl(TickBoxControl::new)
                        .setBinding((options, value) -> {
                            options.vsync = value;
                            Display.setVSyncEnabled(value);
                        }, options -> options.vsync)
                        .setImpact(OptionImpact.VARIES)
                        .build())
                .add(OptionImpl.createBuilder(int.class, vanillaOpts)
                        .setId(StandardOptions.Option.MAX_FRAMERATE.cast())
                        .setName(TextComponent.translatable("options.framerateLimit"))
                        .setTooltip(TextComponent.translatable("sodium.options.fps_limit.tooltip"))
                        .setControl(option -> new SliderControl(option, 10, 260, 10, ControlValueFormatter.fpsLimit()))
                        .setBinding((options, value) -> options.fpsLimit = value, options -> options.fpsLimit)
                        .build())
                .build());

        groups.add(OptionGroup.createBuilder()
                .setId(StandardOptions.Group.INDICATORS)
                .add(OptionImpl.createBuilder(boolean.class, vanillaOpts)
                        .setId(StandardOptions.Option.VIEW_BOBBING.cast())
                        .setName(TextComponent.translatable("options.viewBobbing"))
                        .setTooltip(TextComponent.translatable("sodium.options.view_bobbing.tooltip"))
                        .setControl(TickBoxControl::new)
                        .setBinding((options, value) -> options.viewBobbing = value, options -> options.viewBobbing)
                        .build())
                .build());

        return new OptionPage(StandardOptions.Pages.GENERAL, TextComponent.translatable("ionium.options.pages.general"), List.copyOf(groups));
    }

    public static OptionPage quality() {
        List<OptionGroup> groups = new ArrayList<>();

        groups.add(OptionGroup.createBuilder()
                .setId(StandardOptions.Group.GRAPHICS)
                .add(OptionImpl.createBuilder(boolean.class, vanillaOpts)
                        .setId(StandardOptions.Option.GRAPHICS_MODE.cast())
                        .setName(TextComponent.translatable("ionium.options.fancy_graphics.name"))
                        .setTooltip(TextComponent.translatable("ionium.options.fancy_graphics.tooltip"))
                        .setControl(TickBoxControl::new)
                        .setBinding((options, value) -> options.fancyGraphics = value, options -> options.fancyGraphics)
                        .setImpact(OptionImpact.HIGH)
                        .setFlags(OptionFlag.REQUIRES_RENDERER_RELOAD)
                        .build())
                .build());

        groups.add(OptionGroup.createBuilder()
                .setId(StandardOptions.Group.DETAILS)
                .add(OptionImpl.createBuilder(int.class, vanillaOpts)
                        .setId(StandardOptions.Option.CLOUDS.cast())
                        .setName(TextComponent.translatable("options.renderClouds"))
                        .setTooltip(TextComponent.translatable("sodium.options.clouds_quality.tooltip"))
                        .setControl(option -> new CyclingControl<>(option, new Integer[] { 0, 1, 2 }, new TextComponent[] {
                                TextComponent.translatable("options.off"),
                                TextComponent.translatable("options.clouds.fast"),
                                TextComponent.translatable("options.clouds.fancy") }))
                        .setBinding((options, value) -> options.cloudRenderMode = value, options -> options.cloudRenderMode)
                        .setImpact(OptionImpact.LOW)
                        .build())
                .add(OptionImpl.createBuilder(int.class, vanillaOpts)
                        .setId(StandardOptions.Option.PARTICLES.cast())
                        .setName(TextComponent.translatable("options.particles"))
                        .setTooltip(TextComponent.translatable("sodium.options.particle_quality.tooltip"))
                        .setControl(option -> new CyclingControl<>(option, new Integer[] { 0, 1, 2 }, new TextComponent[] {
                                TextComponent.translatable("options.particles.all"),
                                TextComponent.translatable("options.particles.decreased"),
                                TextComponent.translatable("options.particles.minimal") }))
                        .setBinding((options, value) -> options.particles = value, options -> options.particles)
                        .setImpact(OptionImpact.MEDIUM)
                        .build())
                .add(OptionImpl.createBuilder(int.class, vanillaOpts)
                        .setId(StandardOptions.Option.SMOOTH_LIGHT.cast())
                        .setName(TextComponent.translatable("options.ao"))
                        .setTooltip(TextComponent.translatable("sodium.options.smooth_lighting.tooltip"))
                        .setControl(option -> new CyclingControl<>(option, new Integer[] { 0, 1, 2 }, new TextComponent[] {
                                TextComponent.translatable("options.ao.off"),
                                TextComponent.translatable("options.ao.min"),
                                TextComponent.translatable("options.ao.max") }))
                        .setBinding((options, value) -> options.ambientOcclusion = value, options -> options.ambientOcclusion)
                        .setImpact(OptionImpact.LOW)
                        .setFlags(OptionFlag.REQUIRES_RENDERER_RELOAD)
                        .build())
                .add(OptionImpl.createBuilder(boolean.class, vanillaOpts)
                        .setId(StandardOptions.Option.ENTITY_SHADOWS.cast())
                        .setName(TextComponent.translatable("options.entityShadows"))
                        .setTooltip(TextComponent.translatable("sodium.options.entity_shadows.tooltip"))
                        .setControl(TickBoxControl::new)
                        // the mappings call the entity shadow field renderClouds
                        .setBinding((options, value) -> options.renderClouds = value, options -> options.renderClouds)
                        .setImpact(OptionImpact.LOW)
                        .build())
                .build());

        groups.add(OptionGroup.createBuilder()
                .setId(StandardOptions.Group.MIPMAPS)
                .add(OptionImpl.createBuilder(int.class, vanillaOpts)
                        .setId(StandardOptions.Option.MIPMAP_LEVEL.cast())
                        .setName(TextComponent.translatable("options.mipmapLevels"))
                        .setTooltip(TextComponent.translatable("sodium.options.mipmap_levels.tooltip"))
                        .setControl(option -> new SliderControl(option, 0, 4, 1, ControlValueFormatter.multiplier()))
                        .setBinding((options, value) -> options.mipmapLevels = value, options -> options.mipmapLevels)
                        .setImpact(OptionImpact.MEDIUM)
                        .setFlags(OptionFlag.REQUIRES_ASSET_RELOAD)
                        .build())
                .build());

        return new OptionPage(StandardOptions.Pages.QUALITY, TextComponent.translatable("sodium.options.pages.quality"), List.copyOf(groups));
    }

    public static OptionPage ionium() {
        List<OptionGroup> groups = new ArrayList<>();

        groups.add(OptionGroup.createBuilder()
                .setId(GROUP_ENTITIES)
                .add(toggle("entity_batching", OptionImpact.HIGH, (value) -> IoniumConfig.ENTITY_BATCHING = value, () -> IoniumConfig.ENTITY_BATCHING).build())
                .add(toggle("entity_instancing", OptionImpact.MEDIUM, (value) -> IoniumConfig.ENTITY_INSTANCING = value, () -> IoniumConfig.ENTITY_INSTANCING).build())
                .add(toggle("block_entity_batching", OptionImpact.MEDIUM, (value) -> IoniumConfig.BLOCK_ENTITY_BATCHING = value, () -> IoniumConfig.BLOCK_ENTITY_BATCHING).build())
                .add(toggle("entity_culling", OptionImpact.MEDIUM, (value) -> IoniumConfig.ENTITY_CULLING = value, () -> IoniumConfig.ENTITY_CULLING).build())
                .build());

        groups.add(OptionGroup.createBuilder()
                .setId(GROUP_TEXT)
                .add(toggle("text_cache", OptionImpact.HIGH, (value) -> IoniumConfig.TEXT_CACHE = value, () -> IoniumConfig.TEXT_CACHE).build())
                .add(toggle("fast_banners", OptionImpact.LOW, (value) -> IoniumConfig.FAST_BANNERS = value, () -> IoniumConfig.FAST_BANNERS).build())
                .add(toggle("animate_visible_only", OptionImpact.MEDIUM, (value) -> IoniumConfig.ANIMATE_VISIBLE_ONLY = value, () -> IoniumConfig.ANIMATE_VISIBLE_ONLY).build())
                .add(toggle("fast_particles", OptionImpact.MEDIUM, (value) -> IoniumConfig.FAST_PARTICLES = value, () -> IoniumConfig.FAST_PARTICLES).build())
                .build());

        groups.add(OptionGroup.createBuilder()
                .setId(GROUP_CHUNKS)
                .add(toggle("vanilla_chunk_lighting", OptionImpact.HIGH, (value) -> IoniumConfig.VANILLA_CHUNK_LIGHTING = value, () -> IoniumConfig.VANILLA_CHUNK_LIGHTING)
                        .setFlags(OptionFlag.REQUIRES_RENDERER_RELOAD)
                        .build())
                .add(toggle("fast_block_renderer", OptionImpact.HIGH, (value) -> IoniumConfig.FAST_BLOCK_RENDERER = value, () -> IoniumConfig.FAST_BLOCK_RENDERER)
                        .setFlags(OptionFlag.REQUIRES_RENDERER_RELOAD)
                        .build())
                .add(toggle("bulk_block_updates", OptionImpact.HIGH, (value) -> IoniumConfig.BULK_BLOCK_UPDATES = value, () -> IoniumConfig.BULK_BLOCK_UPDATES).build())
                .build());

        groups.add(OptionGroup.createBuilder()
                .setId(GROUP_SKY)
                .add(toggle("constant_sky", OptionImpact.LOW, (value) -> IoniumConfig.CONSTANT_SKY = value, () -> IoniumConfig.CONSTANT_SKY).build())
                .build());

        return new OptionPage(PAGE_IONIUM, TextComponent.literal(Celeritas.NAME), List.copyOf(groups));
    }

    private static OptionImpl.Builder<IoniumConfigStorage, Boolean> toggle(String name, OptionImpact impact,
                                                                           java.util.function.Consumer<Boolean> setter,
                                                                           java.util.function.Supplier<Boolean> getter) {
        BiConsumer<IoniumConfigStorage, Boolean> set = (storage, value) -> setter.accept(value);
        Function<IoniumConfigStorage, Boolean> get = storage -> getter.get();
        return OptionImpl.createBuilder(boolean.class, ioniumOpts)
                .setId(OptionIdentifier.create(Celeritas.MODID, "ionium_" + name, boolean.class))
                .setName(TextComponent.translatable("ionium.options." + name + ".name"))
                .setTooltip(TextComponent.translatable("ionium.options." + name + ".tooltip"))
                .setControl(TickBoxControl::new)
                .setImpact(impact)
                .setBinding(set, get);
    }
}
*///?}
