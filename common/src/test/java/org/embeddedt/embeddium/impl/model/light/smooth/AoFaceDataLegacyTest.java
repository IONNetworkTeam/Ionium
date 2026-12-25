package org.embeddedt.embeddium.impl.model.light.smooth;

import org.embeddedt.embeddium.impl.model.light.data.LightDataAccess;
import org.embeddedt.embeddium.impl.model.quad.properties.ModelQuadFacing;
import org.junit.jupiter.api.Test;

import java.util.Random;

import static org.embeddedt.embeddium.impl.model.light.data.LightDataAccess.*;
import static org.junit.jupiter.api.Assertions.assertArrayEquals;
import static org.junit.jupiter.api.Assertions.assertEquals;

/**
 * The legacy mode of the face data, which lights a face by the rules of the Minecraft 1.8 renderer. The rules are
 * written out a second time here, as plainly as possible, and the two are compared on random surroundings; three
 * small scenes with numbers worked out by hand pin down the points where legacy and corrected mode part ways.
 */
class AoFaceDataLegacyTest {
    private static final int X = 8, Y = 8, Z = 8;

    private static final int AIR_SKY = word(false, false, false, 1.0f, 0, 15, 0);
    private static final int STONE = word(true, true, true, 0.2f, 0, 0, 0);

    private static int word(boolean fullCube, boolean fullOpaque, boolean opaqueMaterial, float ao, int emitted, int sky, int block) {
        return packFC(fullCube) | packFO(fullOpaque) | packOP(opaqueMaterial) | packAO(ao) | packLU(emitted) | packSL(sky) | packBL(block);
    }

    /** A few blocks around the one under test, each given as its packed word. */
    private static final class World extends LightDataAccess {
        final int[] words = new int[20 * 20 * 20];

        World(int fill) {
            java.util.Arrays.fill(this.words, fill);
            this.reset(0, 0, 0);
        }

        void set(int x, int y, int z, int word) {
            this.words[index(x, y, z)] = word;
            // drop what the cache of the parent may hold
            this.reset(0, 0, 0);
        }

        private static int index(int x, int y, int z) {
            return ((x + 2) * 20 + (y + 2)) * 20 + (z + 2);
        }

        @Override
        protected int compute(int x, int y, int z) {
            return this.words[index(x, y, z)];
        }
    }

    private static int[] step(int x, int y, int z, ModelQuadFacing... directions) {
        for (ModelQuadFacing direction : directions) {
            x += direction.getStepX();
            y += direction.getStepY();
            z += direction.getStepZ();
        }
        return new int[]{x, y, z};
    }

    private static int at(World world, ModelQuadFacing... directions) {
        int[] pos = step(X, Y, Z, directions);
        return world.get(pos[0], pos[1], pos[2]);
    }

    private static int legacyBlend(int a, int b, int c, int centre) {
        return ((a == 0 ? centre : a) + (b == 0 ? centre : b) + (c == 0 ? centre : c) + centre >> 2) & 0xFF00FF;
    }

    /** The rules of the 1.8 renderer for one face, without any of the sharing the real code does. */
    private static void reference(World world, ModelQuadFacing direction, boolean offset, int[] lightOut, float[] aoOut) {
        ModelQuadFacing[] sides = AoNeighborInfo.get(direction).faces;
        // The plane the samples are taken in: that of the block the face looks at, or that of the block itself
        ModelQuadFacing[] plane = offset ? new ModelQuadFacing[]{direction} : new ModelQuadFacing[0];

        int[] edgeLight = new int[4];
        float[] edgeAo = new float[4];
        boolean[] edgeClosed = new boolean[4];
        for (int i = 0; i < 4; i++) {
            int edge = at(world, concat(plane, sides[i]));
            edgeLight[i] = getLightmap(edge);
            edgeAo[i] = unpackAO(edge);
            // asked of the block one step further out along the face, not of the edge block itself
            edgeClosed[i] = unpackOP(at(world, concat(plane, sides[i], direction)));
        }

        // The corner between two edges: the first edge again when both are closed off, the diagonal block otherwise
        int[][] corners = {{0, 2}, {0, 3}, {1, 2}, {1, 3}};
        int[] cornerLight = new int[4];
        float[] cornerAo = new float[4];
        for (int i = 0; i < 4; i++) {
            int first = corners[i][0], second = corners[i][1];
            if (edgeClosed[second] && edgeClosed[first]) {
                cornerLight[i] = edgeLight[first];
                cornerAo[i] = edgeAo[first];
            } else {
                int diagonal = at(world, concat(plane, sides[first], sides[second]));
                cornerLight[i] = getLightmap(diagonal);
                cornerAo[i] = unpackAO(diagonal);
            }
        }

        // The middle is lit from the block the face looks at, unless the face lies inside and that block is a full
        // opaque cube; its shade is that of the block whose plane the samples are in
        int faced = at(world, direction);
        int centreLight = getLightmap(offset || !unpackFO(faced) ? faced : at(world));
        float centreAo = unpackAO(at(world, plane));

        aoOut[0] = (edgeAo[3] + edgeAo[0] + cornerAo[1] + centreAo) * 0.25f;
        aoOut[1] = (edgeAo[2] + edgeAo[0] + cornerAo[0] + centreAo) * 0.25f;
        aoOut[2] = (edgeAo[2] + edgeAo[1] + cornerAo[2] + centreAo) * 0.25f;
        aoOut[3] = (edgeAo[3] + edgeAo[1] + cornerAo[3] + centreAo) * 0.25f;

        lightOut[0] = legacyBlend(edgeLight[3], edgeLight[0], cornerLight[1], centreLight);
        lightOut[1] = legacyBlend(edgeLight[2], edgeLight[0], cornerLight[0], centreLight);
        lightOut[2] = legacyBlend(edgeLight[2], edgeLight[1], cornerLight[2], centreLight);
        lightOut[3] = legacyBlend(edgeLight[3], edgeLight[1], cornerLight[3], centreLight);
    }

    private static ModelQuadFacing[] concat(ModelQuadFacing[] first, ModelQuadFacing... more) {
        ModelQuadFacing[] all = java.util.Arrays.copyOf(first, first.length + more.length);
        System.arraycopy(more, 0, all, first.length, more.length);
        return all;
    }

    @Test
    void matchesTheRulesOnRandomSurroundings() {
        Random random = new Random(3);
        // air, stone, glass, leaves, a lamp, and a lit block of air
        for (int round = 0; round < 3000; round++) {
            World world = new World(AIR_SKY);
            for (int x = X - 2; x <= X + 2; x++) {
                for (int y = Y - 2; y <= Y + 2; y++) {
                    for (int z = Z - 2; z <= Z + 2; z++) {
                        int sky = random.nextInt(16), block = random.nextInt(16);
                        int kind = switch (random.nextInt(8)) {
                            case 0, 1, 2 -> word(false, false, false, 1.0f, 0, sky, block);
                            case 3, 4 -> STONE;
                            case 5 -> word(true, false, false, 1.0f, 0, sky, block);
                            case 6 -> word(true, false, true, 1.0f, 0, sky, block);
                            default -> random.nextBoolean() ? word(true, true, true, 0.2f, 15, 0, 0) : word(false, false, false, 1.0f, 0, 0, 0);
                        };
                        world.words[World.index(x, y, z)] = kind;
                    }
                }
            }

            int[] expectedLight = new int[4];
            float[] expectedAo = new float[4];
            for (ModelQuadFacing direction : ModelQuadFacing.DIRECTIONS) {
                for (boolean offset : new boolean[]{true, false}) {
                    reference(world, direction, offset, expectedLight, expectedAo);

                    AoFaceData data = new AoFaceData();
                    data.initLightData(world, X, Y, Z, direction, offset, true);

                    assertArrayEquals(expectedLight, data.lm, "light, " + direction + (offset ? " outside" : " inside") + ", round " + round);
                    assertArrayEquals(expectedAo, data.ao, 0.0f, "shade, " + direction + (offset ? " outside" : " inside") + ", round " + round);
                }
            }
        }
    }

    @Test
    void cornerIsClosedByTheBlocksBeyondTheEdges() {
        ModelQuadFacing up = ModelQuadFacing.POS_Y;
        ModelQuadFacing[] sides = AoNeighborInfo.get(up).faces;

        // Two stone blocks on the edges of the top face, a lit block of air on the diagonal between them
        World world = new World(AIR_SKY);
        int[] first = step(X, Y, Z, up, sides[0]), second = step(X, Y, Z, up, sides[2]), diagonal = step(X, Y, Z, up, sides[0], sides[2]);
        world.set(first[0], first[1], first[2], STONE);
        world.set(second[0], second[1], second[2], STONE);
        world.set(diagonal[0], diagonal[1], diagonal[2], word(false, false, false, 1.0f, 0, 0, 7));

        // Corrected mode: the two edges close the corner, so the diagonal is not looked at
        AoFaceData corrected = new AoFaceData();
        corrected.initLightData(world, X, Y, Z, up, true, false);
        assertEquals((0.2f + 0.2f + 0.2f + 1.0f) * 0.25f, corrected.ao[1]);

        // Legacy mode asks the blocks above the edges, which are air: the corner is open and the diagonal counts.
        // Its light is averaged with the middle of the face standing in for the two dark edges.
        AoFaceData legacy = new AoFaceData();
        legacy.initLightData(world, X, Y, Z, up, true, true);
        assertEquals((0.2f + 0.2f + 1.0f + 1.0f) * 0.25f, legacy.ao[1]);
        int sky15 = LightDataAccess.pack(0, 15), block7 = LightDataAccess.pack(7, 0);
        assertEquals((3 * sky15 + block7 >> 2) & 0xFF00FF, legacy.lm[1]);
        assertEquals(0xB4001C, legacy.lm[1]);

        // With stone above both edges the corner is closed in legacy mode too
        int[] aboveFirst = step(X, Y, Z, up, sides[0], up), aboveSecond = step(X, Y, Z, up, sides[2], up);
        world.set(aboveFirst[0], aboveFirst[1], aboveFirst[2], STONE);
        world.set(aboveSecond[0], aboveSecond[1], aboveSecond[2], STONE);
        legacy = new AoFaceData();
        legacy.initLightData(world, X, Y, Z, up, true, true);
        assertEquals((0.2f + 0.2f + 0.2f + 1.0f) * 0.25f, legacy.ao[1]);
    }

    @Test
    void middleOfAnInsetFaceIsLitFromTheNeighbourUnlessItIsSolid() {
        ModelQuadFacing up = ModelQuadFacing.POS_Y;
        ModelQuadFacing[] sides = AoNeighborInfo.get(up).faces;

        // The block itself holds sky light 3. Stone on all four sides and above those, so every sample is dark and
        // the light of each corner is the light of the middle alone.
        World world = new World(AIR_SKY);
        world.set(X, Y, Z, word(false, false, false, 1.0f, 0, 3, 0));
        for (ModelQuadFacing side : sides) {
            int[] edge = step(X, Y, Z, side), above = step(X, Y, Z, side, up);
            world.set(edge[0], edge[1], edge[2], STONE);
            world.set(above[0], above[1], above[2], STONE);
        }

        AoFaceData open = new AoFaceData();
        open.initLightData(world, X, Y, Z, up, false, true);
        assertArrayEquals(new int[]{pack(0, 15), pack(0, 15), pack(0, 15), pack(0, 15)}, open.lm);

        world.set(X, Y + 1, Z, STONE);
        AoFaceData covered = new AoFaceData();
        covered.initLightData(world, X, Y, Z, up, false, true);
        assertArrayEquals(new int[]{pack(0, 3), pack(0, 3), pack(0, 3), pack(0, 3)}, covered.lm);
    }

    @Test
    void shadeOfVanillaBlocksSurvivesPacking() {
        assertEquals(0.2f, unpackAO(packAO(0.2f)));
        assertEquals(1.0f, unpackAO(packAO(1.0f)));
        assertEquals(0.0f, unpackAO(packAO(0.0f)));
        // and the other fields are left alone
        int word = word(true, true, true, 0.2f, 9, 12, 5);
        assertEquals(5, unpackBL(word));
        assertEquals(12, unpackSL(word));
        assertEquals(9, unpackLU(word));
        assertEquals(true, unpackFC(word) && unpackFO(word) && unpackOP(word));
    }
}
