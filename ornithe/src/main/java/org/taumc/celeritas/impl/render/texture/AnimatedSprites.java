package org.taumc.celeritas.impl.render.texture;

//? if >=1.8 {
/*import net.minecraft.client.render.texture.TextureAtlasSprite;

import java.util.List;

/^*
 * Animates only the atlas sprites that are on screen.
 *
 * Vanilla uploads the next frame of every animated sprite of the block atlas every tick: water, lava, fire, portals,
 * sea lanterns, prismarine, with all their mipmap levels, whether or not any of them is in view. That is a fixed
 * cost on every tick, and ticks are what the slowest frames are made of.
 *
 * A sprite is animated while something asks for it: chunk sections in view that have quads of it, item and block
 * models drawn from the model cache, and any code that reads its texture coordinates while drawing (particles, the
 * fire on a burning entity, the portal overlay). A sprite nobody asked for since the last tick keeps its frame and
 * goes on from there when it comes back into view. Sprites with their own tick logic (clock, compass, sprites of
 * mods) are always ticked. animateVisibleOnly=false in the config animates everything, as vanilla does.
 *
 * This class finds the animated sprite, if any, under a texture coordinate of the atlas, for the chunk mesher and
 * the model cache, which only have vertices to go by.
 ^/
public final class AnimatedSprites {

    /^* Implemented by sprites through a mixin. ^/
    public interface Sprite {
        void celeritas$markActive();

        /^* Whether the sprite was asked for since the last call; clears the mark. ^/
        boolean celeritas$consumeActive();
    }

    /^* Implemented by the atlas through a mixin. ^/
    public interface Atlas {
        /^* The index of the sprites the atlas currently holds; replaced when the atlas is stitched again. ^/
        AnimatedSprites celeritas$getAnimatedSprites();
    }

    /^* -Dionium.debug.batchStats=true prints every ten seconds which sprites were animated. ^/
    private static final boolean STATS = Boolean.getBoolean("ionium.debug.batchStats");
    private static final java.util.TreeMap<String, Integer> TICKED = new java.util.TreeMap<>();
    private static int statsTicked, statsSkipped;
    private static long statsStart;

    public static void countTick(TextureAtlasSprite sprite, boolean ticked) {
        if (!STATS) {
            return;
        }
        if (ticked) {
            statsTicked++;
            TICKED.merge(sprite.getName(), 1, Integer::sum);
        } else {
            statsSkipped++;
        }
        long now = System.nanoTime();
        if (now - statsStart > 10_000_000_000L) {
            System.out.println("[ionium-sprites] ticked " + statsTicked + " skipped " + statsSkipped + " " + TICKED);
            TICKED.clear();
            statsTicked = statsSkipped = 0;
            statsStart = now;
        }
    }

    private static final AnimatedSprites EMPTY = new AnimatedSprites(List.of());
    private static final int CELL = 16;

    private final TextureAtlasSprite[] sprites;
    private final float[] bounds;
    /^* The sprite covering each 16 pixel cell of the atlas, when every animated sprite lines up with the cells. ^/
    private final TextureAtlasSprite[] grid;
    private final int gridWidth, gridHeight;
    private final float cellsPerU, cellsPerV;

    public static AnimatedSprites empty() {
        return EMPTY;
    }

    public AnimatedSprites(List<TextureAtlasSprite> animated) {
        this.sprites = animated.toArray(new TextureAtlasSprite[0]);
        this.bounds = new float[this.sprites.length * 4];
        int atlasWidth = 0, atlasHeight = 0;
        boolean aligned = this.sprites.length > 0;
        for (int i = 0; i < this.sprites.length; i++) {
            TextureAtlasSprite sprite = this.sprites[i];
            this.bounds[i * 4] = Math.min(sprite.getUMin(), sprite.getUMax());
            this.bounds[i * 4 + 1] = Math.max(sprite.getUMin(), sprite.getUMax());
            this.bounds[i * 4 + 2] = Math.min(sprite.getVMin(), sprite.getVMax());
            this.bounds[i * 4 + 3] = Math.max(sprite.getVMin(), sprite.getVMax());
            float du = this.bounds[i * 4 + 1] - this.bounds[i * 4], dv = this.bounds[i * 4 + 3] - this.bounds[i * 4 + 2];
            if (du <= 0.0F || dv <= 0.0F) {
                aligned = false;
                continue;
            }
            // The texture coordinates are inset by a hundredth of a pixel, so the atlas size is the nearest power
            // of two.
            atlasWidth = Math.max(atlasWidth, Integer.highestOneBit(Math.round(sprite.getWidth() / du * 1.4142F)));
            atlasHeight = Math.max(atlasHeight, Integer.highestOneBit(Math.round(sprite.getHeight() / dv * 1.4142F)));
            if (sprite.getWidth() % CELL != 0 || sprite.getHeight() % CELL != 0 || sprite.getX() % CELL != 0 || sprite.getY() % CELL != 0) {
                aligned = false;
            }
        }
        if (aligned && atlasWidth >= CELL && atlasHeight >= CELL && (long) atlasWidth * atlasHeight <= 16384L * 16384L) {
            this.gridWidth = atlasWidth / CELL;
            this.gridHeight = atlasHeight / CELL;
            this.grid = new TextureAtlasSprite[this.gridWidth * this.gridHeight];
            this.cellsPerU = this.gridWidth;
            this.cellsPerV = this.gridHeight;
            for (TextureAtlasSprite sprite : this.sprites) {
                for (int y = sprite.getY() / CELL; y < (sprite.getY() + sprite.getHeight()) / CELL && y < this.gridHeight; y++) {
                    for (int x = sprite.getX() / CELL; x < (sprite.getX() + sprite.getWidth()) / CELL && x < this.gridWidth; x++) {
                        this.grid[y * this.gridWidth + x] = sprite;
                    }
                }
            }
        } else {
            this.grid = null;
            this.gridWidth = this.gridHeight = 0;
            this.cellsPerU = this.cellsPerV = 0.0F;
        }
    }

    public boolean isEmpty() {
        return this.sprites.length == 0;
    }

    /^* The animated sprite that contains the texture coordinate, or null. ^/
    public TextureAtlasSprite find(float u, float v) {
        TextureAtlasSprite[] grid = this.grid;
        if (grid != null) {
            int x = (int) (u * this.cellsPerU), y = (int) (v * this.cellsPerV);
            if (x < 0 || y < 0 || x >= this.gridWidth || y >= this.gridHeight) {
                return null;
            }
            return grid[y * this.gridWidth + x];
        }
        float[] bounds = this.bounds;
        for (int i = 0; i < this.sprites.length; i++) {
            if (u >= bounds[i * 4] && u <= bounds[i * 4 + 1] && v >= bounds[i * 4 + 2] && v <= bounds[i * 4 + 3]) {
                return this.sprites[i];
            }
        }
        return null;
    }
}
*///?}
