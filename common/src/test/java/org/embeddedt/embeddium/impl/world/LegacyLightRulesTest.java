package org.embeddedt.embeddium.impl.world;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;

class LegacyLightRulesTest {
    @Test
    void packsSkyHighAndBlockLow() {
        assertEquals(15 << 20 | 7 << 4, LegacyLightRules.packLightColor(15, 7, 0));
    }

    @Test
    void ambientRaisesBlockLightOnly() {
        assertEquals(0 << 20 | 9 << 4, LegacyLightRules.packLightColor(0, 3, 9));
    }

    @Test
    void ambientBelowBlockLightChangesNothing() {
        assertEquals(4 << 20 | 11 << 4, LegacyLightRules.packLightColor(4, 11, 2));
    }

    @Test
    void neighbourLightTakesMaxOfSix() {
        // 3x3x3 grid around the origin: the centre is 0, east is 12, everything else is 4
        int[][][] grid = new int[3][3][3];
        for (int[][] plane : grid) {
            for (int[] row : plane) {
                java.util.Arrays.fill(row, 4);
            }
        }
        grid[1][1][1] = 0;
        grid[2][1][1] = 12;

        int light = LegacyLightRules.neighbourLight((x, y, z) -> grid[x + 1][y + 1][z + 1], 0, 0, 0);

        assertEquals(12, light);
    }

    @Test
    void neighbourLightIgnoresTheBlockItself() {
        int light = LegacyLightRules.neighbourLight((x, y, z) -> (x == 0 && y == 0 && z == 0) ? 15 : 3, 0, 0, 0);

        assertEquals(3, light);
    }

    @Test
    void skyLightAboveHeightmapIsFull() {
        assertEquals(15, LegacyLightRules.skyLightForEmptyColumn(64, 64));
        assertEquals(15, LegacyLightRules.skyLightForEmptyColumn(200, 64));
    }

    @Test
    void skyLightBelowHeightmapIsDark() {
        assertEquals(0, LegacyLightRules.skyLightForEmptyColumn(63, 64));
    }
}
