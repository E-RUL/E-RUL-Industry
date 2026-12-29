package com.erul.industry;

import static java.lang.Math.*;

/** StructureLib rows run front to back and top to bottom. The controller is the front centre foot. */
final class UVLayout {
    static final int HALF_WIDTH = 7;
    static final int RESONATOR_Z = 7, INDUCER_Z = 6;
    static final int RESONATOR_TOP = 22, INDUCER_TOP = 10;
    static final int CRYSTAL_Y = 12, CHAMBER_Y = 5;

    static int halfDepth(boolean field) { return field ? RESONATOR_Z : INDUCER_Z; }
    static int top(boolean field) { return field ? RESONATOR_TOP : INDUCER_TOP; }

    static String[][] layers(boolean field) {
        int centre = halfDepth(field), top = top(field);
        String[][] layers = new String[2 * centre + 1][top + 1];
        for (int z = -centre; z <= centre; z++) {
            for (int y = 0; y <= top; y++) {
                StringBuilder row = new StringBuilder();
                for (int x = -HALF_WIDTH; x <= HALF_WIDTH; x++) {
                    if (x == 0 && y == 0 && z == -centre) row.append('~');
                    else row.append(field ? resonator(x, y, z) : inducer(abs(x), y, abs(z)));
                }
                layers[z + centre][top - y] = row.toString();
            }
        }
        return layers;
    }

    // Include both steps of a bevel so the windings stay face-connected, even as they climb.
    private static boolean rim(int a, int b, int radius, int flat) {
        int edge = radius + flat;
        return a <= radius && a + b <= edge && (a == radius || a + b >= edge - 1);
    }

    private static char winding(int offset, int level, char coil) {
        int rise = round(offset * .4f);
        if (level == rise) return coil;
        if (abs(offset) == 2 || abs(offset) == 4) {
            if (level == rise - Integer.signum(offset)) return 'O';
        }
        return ' ';
    }

    private static char resonator(int x, int y, int z) {
        int a = max(abs(x), abs(z)), b = min(abs(x), abs(z));
        if (y == 0) {
            if (a == 7 && b <= 2) return 'U';
            if (a == 6 && b <= 2) return 'P';
            if (a <= 5 && a + b <= 8) return b <= 1 ? 'E' : 'N';
        }
        if (y == 1 && a <= 5 && a + b <= 7) {
            if (a <= 2) return 'P';
            return b <= 1 ? 'E' : 'O';
        }
        if (y == 2 && a <= 3 && a + b <= 4) return a <= 1 ? 'C' : 'E';

        // The lower and upper closed windings tilt about perpendicular axes.
        if (rim(a, b, 5, 2)) {
            char ring = y < CRYSTAL_Y ? winding(x, y - 9, 'C') : winding(z, y - 14, 'K');
            if (ring != ' ') return ring;
        }
        if (a <= 2) {
            if (y == 3 && a <= 1) return b == 0 ? 'P' : 'K';
            if ((y == 4 || y == 19) && a <= 1) return a == 0 ? 'C' : 'E';
            if ((y == 5 || y == 18) && a + b <= 1) return 'K';
            if ((y == 6 || y == 17) && a + b <= 1) return 'G';
            if (y >= 7 && y <= 16) {
                if (y <= 8 || y >= 15) {
                    if (a == 0) return 'X';
                    return a == 1 ? 'G' : ' ';
                }
                if (a + b < 2) return 'X';
                if (a + b == 2 && b == 1 && y >= 10 && y <= 13) return 'X';
                if (a + b <= 3) return 'G';
            }
        }
        return wing(a, b, y);
    }

    // Four forked vanes bow out at the waist, then curl back to support the upper electrode.
    private static char wing(int a, int b, int y) {
        if (y < 2 || b > 2) return ' ';
        if (y >= 20 && a <= 2) {
            if (y == 20) return b == 0 ? 'P' : 'O';
            if (y == 21) return b <= 1 ? 'K' : ' ';
            return a <= 1 ? (a == 0 ? 'G' : 'P') : ' ';
        }
        if (y >= 6 && y <= 16) {
            if (a == 7 && b == 1) return y == 6 || y == 11 || y == 16 ? 'P' : 'E';
            if (a == 7 && b == 0 && (y <= 7 || y >= 15)) return 'G';
            if (a == 6 && b == 2) return 'N';
            if (a == 6 && b <= 1 && (y <= 7 || y >= 15 || y == 11)) return 'P';
            if (a == 6 && b == 1) return 'O';
            if (a == 6 && b == 0 && (y == 9 || y == 12 || y == 14)) return 'E';
            return ' ';
        }
        int reach = y <= 5 ? 4 + y / 2 : min(6, 24 - y);
        if (a == reach) return b == 0 ? 'P' : b == 1 ? 'E' : 'N';
        if (a == reach - 1 && b <= 1) return b == 0 ? 'K' : 'O';
        return ' ';
    }

    private static char inducer(int x, int y, int z) {
        int h = abs(y - CHAMBER_Y), a = max(h, z), b = min(h, z);
        if (y == 0) {
            if (z == 6 && x <= 3 || x == 7 && z <= 2) return 'U';
            if (x <= 6 && z <= 5 && x + z <= 9) return x >= 4 || z >= 4 ? 'E' : 'N';
        }
        if (y == 1 && x <= 6 && z <= 4 && x + z <= 9) {
            if (x >= 4) return z <= 2 ? 'P' : 'E';
            if (z == 4) return 'O';
            if (x <= 1 && z <= 2) return 'E';
        }

        // Two armoured pressure heads with recessed end windows and opposed injectors.
        if (x == 7 && a <= 2 && a + b <= 3) return a <= 1 ? 'G' : 'O';
        if (x == 6 && a <= 3 && a + b <= 4) return a <= 1 ? 'K' : 'E';
        if (x == 5 && a <= 4 && a + b <= 5) {
            if (a <= 1) return 'C';
            return rim(a, b, 4, 1) ? 'P' : 'G';
        }
        if (x <= 4) {
            if (rim(a, b, 2, 1)) return 'G';
            if (a <= 1) return 'X';
            if (rim(a, b, 3, 1) && (x == 2 || x == 4)) return x == 2 ? 'C' : 'K';
            if (h == 2 && z == 3) return x == 4 ? 'P' : 'N';
            if (h == 3 && z <= 1 && x <= 1) return z == 0 ? 'K' : 'O';
        }
        // Saddle braces carry the upper return loop over the clear central sightline.
        if (x >= 4 && x <= 5 && z == 4 && y >= 2 && y <= 6) return x == 5 ? 'E' : 'N';
        if (x == 4 && z == 3 && y == 2) return 'O';
        if (y == 9 && x <= 4 && z <= 1) return z == 0 ? 'P' : 'N';
        if (y == 10 && x <= 3 && z <= 1) return z == 0 ? 'G' : x == 3 ? 'P' : 'O';
        return ' ';
    }
}
