package org.taumc.celeritas.impl.gui;

//? if >=1.8 {
/*import com.mojang.blaze3d.platform.GlStateManager;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiElement;
import net.minecraft.client.render.TextRenderer;
import net.minecraft.client.render.Window;
import net.minecraft.client.render.texture.DynamicTexture;
import net.minecraft.client.resource.language.I18n;
import net.minecraft.resource.Identifier;
import net.minecraft.text.Formatting;
import org.embeddedt.embeddium.impl.gui.framework.DrawContext;
import org.embeddedt.embeddium.impl.gui.framework.TextComponent;
import org.embeddedt.embeddium.impl.gui.framework.TextFormattingStyle;
import org.lwjgl.opengl.GL11;
import org.taumc.celeritas.impl.Celeritas;

import javax.imageio.ImageIO;
import java.awt.image.BufferedImage;
import java.io.BufferedReader;
import java.io.IOException;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.stream.Collectors;

// Draws the shared options screen with the 1.8.9 font renderer and fill calls. The texts of the screen are not
// in the game language files (the jar is not a resource pack on Forge), so they come from a file in the jar.
public class IoniumDrawContext implements DrawContext {
    private static final String LANG_FILE = "/assets/ionium/lang/options_en_us.lang";
    private static final String LOGO_FILE = "/assets/ionium/icon.png";
    private static final String LOGO = "ionium:logo";
    private static final String FORMAT_CODES = "0123456789abcdef";

    private static Map<String, String> translations;
    private static Identifier logoTexture;
    private static boolean logoLoaded;

    private final TextRenderer font = Minecraft.getInstance().textRenderer;
    private final Map<TextComponent, String> compiled = new HashMap<>();

    private static Map<String, String> translations() {
        if (translations == null) {
            Map<String, String> map = new HashMap<>();
            try (InputStream in = IoniumDrawContext.class.getResourceAsStream(LANG_FILE)) {
                if (in != null) {
                    BufferedReader reader = new BufferedReader(new InputStreamReader(in, StandardCharsets.UTF_8));
                    String line;
                    while ((line = reader.readLine()) != null) {
                        int split = line.indexOf("=");
                        if (split > 0 && !line.startsWith("#")) {
                            map.put(line.substring(0, split), line.substring(split + 1).replace("\\n", "\n"));
                        }
                    }
                }
            } catch (IOException e) {
                System.out.println("[Ionium] could not read the option texts: " + e);
            }
            translations = map;
        }
        return translations;
    }

    private static String translate(List<String> keys, Object[] args) {
        String pattern = null;
        for (String key : keys) {
            pattern = translations().get(key);
            if (pattern != null) {
                break;
            }
            String vanilla = I18n.translate(key, args);
            if (!vanilla.equals(key)) {
                return vanilla;
            }
        }
        if (pattern == null) {
            return keys.get(0);
        }
        try {
            return String.format(pattern, args);
        } catch (RuntimeException e) {
            return pattern;
        }
    }

    private String convert(TextComponent component) {
        if (component instanceof TextComponent.Literal literal) {
            return literal.text();
        } else if (component instanceof TextComponent.Translatable translatable) {
            Object[] args = translatable.args().stream().map(a -> a instanceof TextComponent c ? (Object) compile(c) : a).toArray();
            return translate(translatable.keys(), args);
        } else if (component instanceof TextComponent.Styled styled) {
            StringBuilder codes = new StringBuilder();
            for (TextFormattingStyle style : styled.styles()) {
                codes.append("§");
                if (style.isColor()) {
                    codes.append(FORMAT_CODES.charAt(style.ordinal()));
                } else {
                    codes.append(switch (style) {
                        case STRIKETHROUGH -> "m";
                        case UNDERLINE -> "n";
                        case ITALIC -> "o";
                        default -> "r";
                    });
                }
            }
            return codes + compile(styled.inner()) + "§r";
        }
        throw new IllegalArgumentException("Unexpected component class: " + component.getClass().getName());
    }

    private String compile(TextComponent component) {
        String text = this.compiled.get(component);
        if (text == null) {
            text = convert(component);
            this.compiled.put(component, text);
        }
        return text;
    }

    @Override
    public void fill(int x1, int y1, int x2, int y2, int color) {
        GuiElement.fill(x1, y1, x2, y2, color);
    }

    @Override
    public int drawString(TextComponent str, int x, int y, int color, boolean shadow) {
        GlStateManager.enableBlend();
        GlStateManager.blendFuncSeparate(GL11.GL_SRC_ALPHA, GL11.GL_ONE_MINUS_SRC_ALPHA, GL11.GL_ONE, GL11.GL_ZERO);
        int end = this.font.draw(compile(str), (float) x, (float) y, color, shadow);
        GlStateManager.disableBlend();
        return end;
    }

    @Override
    public void blitWholeImage(String icon, int x, int y, int width, int height) {
        Identifier texture = LOGO.equals(icon) ? logoTexture : new Identifier(icon);
        if (texture == null) {
            return;
        }
        GlStateManager.color4f(1.0F, 1.0F, 1.0F, 1.0F);
        GlStateManager.enableBlend();
        GlStateManager.blendFuncSeparate(GL11.GL_SRC_ALPHA, GL11.GL_ONE_MINUS_SRC_ALPHA, GL11.GL_ONE, GL11.GL_ZERO);
        Minecraft.getInstance().getTextureManager().bind(texture);
        GuiElement.drawTexture(x, y, 0.0F, 0.0F, width, height, (float) width, (float) height);
        GlStateManager.disableBlend();
    }

    @Override
    public void pushMatrix() {
        GlStateManager.pushMatrix();
    }

    @Override
    public void translate(double x, double y, double z) {
        GlStateManager.translated(x, y, z);
    }

    @Override
    public void popMatrix() {
        GlStateManager.popMatrix();
    }

    @Override
    public void enableScissor(int x, int y, int x2, int y2) {
        int width = x2 - x + 1;
        int height = y2 - y + 1;
        Minecraft minecraft = Minecraft.getInstance();
        int scale = new Window(minecraft).getScale();
        GL11.glEnable(GL11.GL_SCISSOR_TEST);
        GL11.glScissor(x * scale, minecraft.height - (y + height) * scale, width * scale, height * scale);
    }

    @Override
    public void disableScissor() {
        GL11.glDisable(GL11.GL_SCISSOR_TEST);
    }

    @Override
    public int getStringWidth(TextComponent component) {
        return this.font.getWidth(compile(component));
    }

    @Override
    public String substrByWidth(String str, int maxWidth) {
        return this.font.trim(str, maxWidth);
    }

    @Override
    public List<TextComponent> split(TextComponent component, int maxWidth) {
        return this.font.split(compile(component), maxWidth).stream().map(TextComponent::literal).collect(Collectors.toList());
    }

    @Override
    public String extractString(TextComponent component) {
        return Formatting.strip(compile(component));
    }

    @Override
    public int lineHeight() {
        return this.font.fontHeight;
    }

    @Override
    public TextComponent getFriendlyModName(String modId) {
        if (Celeritas.MODID.equals(modId)) {
            return TextComponent.literal(Celeritas.NAME);
        }
        if ("minecraft".equals(modId)) {
            return TextComponent.literal("Minecraft");
        }
        return DrawContext.super.getFriendlyModName(modId);
    }

    @Override
    public String getModLogoPath(String modId) {
        if (!Celeritas.MODID.equals(modId)) {
            return null;
        }
        if (!logoLoaded) {
            logoLoaded = true;
            try (InputStream in = IoniumDrawContext.class.getResourceAsStream(LOGO_FILE)) {
                if (in != null) {
                    BufferedImage image = ImageIO.read(in);
                    logoTexture = Minecraft.getInstance().getTextureManager().register("ionium_logo", new DynamicTexture(image));
                }
            } catch (IOException | RuntimeException e) {
                System.out.println("[Ionium] could not load the logo: " + e);
            }
        }
        return logoTexture == null ? null : LOGO;
    }
}
*///?}
