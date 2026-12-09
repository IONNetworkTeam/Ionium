package org.taumc.celeritas.impl.render.texture;

//? if >=1.8 {
/*import com.mojang.blaze3d.platform.TextureUtil;
import net.minecraft.block.material.MapColor;
import net.minecraft.client.render.texture.AbstractTexture;
import net.minecraft.client.resource.manager.ResourceManager;
import net.minecraft.item.DyeColor;
import net.minecraft.resource.Identifier;
import net.minecraft.util.math.MathHelper;

import java.awt.image.BufferedImage;
import java.io.IOException;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

/^*
 * Puts banner textures together without reading the same images over and over.
 *
 * A banner design is a texture of its own, made the first time the design is drawn: vanilla reads the base image
 * and one image per pattern from the resource pack, decodes them, colours each pattern pixel by pixel through the
 * slow single-pixel image calls, and layers the results. All of that runs on the render thread, so a room full of
 * different banners coming into view is a visible hitch.
 *
 * The images are the same few dozen files for every design. They are decoded once and kept with their pixels as
 * plain integers; a design is then coloured with array arithmetic and layered with the same image operation vanilla
 * uses, which gives the same texture. The images are dropped when resources are reloaded.
 ^/
public final class BannerLayers {

    private static final Map<String, Layer> LAYERS = new HashMap<>();

    private BannerLayers() {
    }

    private static final class Layer {
        final BufferedImage image;
        final int[] argb;
        final int width, height, type;

        Layer(BufferedImage image) {
            this.image = image;
            this.width = image.getWidth();
            this.height = image.getHeight();
            this.type = image.getType();
            this.argb = image.getRGB(0, 0, this.width, this.height, null, 0, this.width);
        }
    }

    public static void clear() {
        LAYERS.clear();
    }

    private static Layer layer(ResourceManager resources, Identifier location) throws IOException {
        String key = location.toString();
        Layer layer = LAYERS.get(key);
        if (layer == null) {
            layer = new Layer(TextureUtil.readImage(resources.getResource(location).asStream()));
            LAYERS.put(key, layer);
        }
        return layer;
    }

    /^*
     * Does what LayeredColorMaskTexture.load does after it has cleared its texture id. Returns false when an image
     * cannot be read, and vanilla then runs and reports it.
     ^/
    public static boolean load(AbstractTexture texture, ResourceManager resources, Identifier baseLocation, List<String> maskPaths, List<DyeColor> colors) {
        if (!org.taumc.celeritas.impl.IoniumConfig.FAST_BANNERS) {
            return false;
        }
        BufferedImage result;
        try {
            Layer base = layer(resources, baseLocation);
            int width = base.width, height = base.height;
            result = new BufferedImage(width, height, base.type == 0 ? 6 : base.type);
            result.getGraphics().drawImage(base.image, 0, 0, null);
            int[] pixels = null;

            for (int i = 0; i < 17 && i < maskPaths.size() && i < colors.size(); i++) {
                String path = maskPaths.get(i);
                MapColor color = colors.get(i).getMapColor();
                if (path == null) {
                    continue;
                }
                Layer mask = layer(resources, new Identifier(path));
                if (mask.width != width || mask.height != height || mask.type != 6) {
                    continue;
                }
                if (pixels == null) {
                    pixels = new int[width * height];
                }
                int[] maskPixels = mask.argb, basePixels = base.argb;
                for (int p = 0; p < pixels.length; p++) {
                    int maskPixel = maskPixels[p];
                    if ((maskPixel & 0xFF000000) != 0) {
                        // the red channel of the mask is the alpha of the layer, the base image times the dye its colour
                        int alpha = (maskPixel & 0xFF0000) << 8 & 0xFF000000;
                        pixels[p] = alpha | (MathHelper.mulARGB(basePixels[p], color.color) & 0xFFFFFF);
                    } else {
                        pixels[p] = maskPixel;
                    }
                }
                BufferedImage coloured = new BufferedImage(width, height, 6);
                coloured.setRGB(0, 0, width, height, pixels, 0, width);
                result.getGraphics().drawImage(coloured, 0, 0, null);
            }
        } catch (IOException | RuntimeException e) {
            return false;
        }
        TextureUtil.uploadTexture(texture.getGlId(), result);
        return true;
    }
}
*///?}
