package com.erul.industry;

import java.util.Arrays;
import static java.lang.Math.*;

/** Y counts up from the foundation, Z from the service gallery toward the back. */
final class MegaLayout {
    enum Kind {
        NIGHT(31913, "polar_night", "Polar Night Hyperdimensional Phase Center", 61, 37, 61, 11),
        STAR(31914, "star_etch", "Star Etch Phase Lithography Array", 41, 27, 95, 11),
        SKY(31915, "firmament", "Firmament Multicore Fusion Array", 85, 31, 85, 12),
        WORKS(31918, "artificer", "Artificer Ultra-Precision Assembly Center", 73, 29, 65, 11),
        MATTER(31919, "myriad", "Myriad Matter Reconstruction Center", 65, 41, 65, 11),
        MAGIC(31920, "arcana", "Arcana Industrial Matrix", 77, 45, 77, 11);

        final int id, width, height, depth, tier;
        final String key, title;

        Kind(int id, String key, String title, int width, int height, int depth, int tier) {
            this.id = id;
            this.key = key;
            this.title = title;
            this.width = width;
            this.height = height;
            this.depth = depth;
            this.tier = tier;
        }

        int top() { return height - 3; }
    }

    private static final int[] SIDES = {-1, 1};
    // The same centers drive both the projection and the thermal check. B increases downwards.
    static final int RETORT_HEATER_Y = 8;
    static final int[][] RETORTS = {{-24, 32}, {-12, 11}, {-12, 53}, {24, 32}, {12, 11}, {12, 53}};
    private final char[][][] blocks;
    private final Kind kind;

    private MegaLayout(Kind kind) {
        this.kind = kind;
        blocks = new char[kind.height][kind.depth][kind.width];
        for (char[][] floor : blocks) for (char[] row : floor) Arrays.fill(row, ' ');
    }

    static String[][] layers(Kind kind) {
        MegaLayout layout = new MegaLayout(kind);
        switch (kind) {
            case NIGHT: layout.night(); break;
            case STAR: layout.etch(); break;
            case SKY: layout.fusion(); break;
            case WORKS: layout.works(); break;
            case MATTER: layout.matter(); break;
            case MAGIC: layout.magic(); break;
        }
        layout.gallery();
        String[][] shape = new String[kind.height][kind.depth];
        for (int y = 0; y < kind.height; y++) {
            for (int z = 0; z < kind.depth; z++) shape[y][z] = new String(layout.blocks[y][z]);
        }
        return shape;
    }

    private void put(int x, int y, int z, char part) {
        blocks[kind.height - 1 - y][z][x + kind.width / 2] = part;
    }

    private void box(int x, int y, int z, int right, int top, int back, char part) {
        for (int i = x; i <= right; i++) for (int j = y; j <= top; j++) {
            for (int k = z; k <= back; k++) put(i, j, k, part);
        }
    }

    private void span(int x, int y, int z, int a, int b, int c, char part) {
        int count = max(1, max(abs(a - x), max(abs(b - y), abs(c - z))));
        int u = x, v = y, w = z;
        for (int step = 0; step <= count; step++) {
            u = x + (a - x) * step / count;
            put(u, v, w, part);
            v = y + (b - y) * step / count;
            put(u, v, w, part);
            w = z + (c - z) * step / count;
            put(u, v, w, part);
        }
    }

    private void ring(int cx, int y, int cz, int radius, char part) {
        // Include every square crossed by the circle. Pixel centers alone leave diagonal-only joins.
        int diameter2 = 4 * radius * radius;
        for (int x = -radius; x <= radius; x++) for (int z = -radius; z <= radius; z++) {
            int u = 2 * abs(x), v = 2 * abs(z);
            int nearX = max(0, u - 1), nearZ = max(0, v - 1);
            if (nearX * nearX + nearZ * nearZ <= diameter2 && (u + 1) * (u + 1) + (v + 1) * (v + 1) >= diameter2)
                put(cx + x, y, cz + z, part);
        }
    }

    private void gallery() {
        box(-10, 0, 0, 10, 0, 3, 'a');
        box(-10, 1, 0, 10, 3, 2, 'p');
        box(-9, 1, 0, 9, 3, 0, 'S');
        box(-10, 4, 0, 10, 4, 3, 'f');
        box(-7, 4, 0, 7, 4, 0, 'g');
        for (int s : SIDES) {
            box(10 * s, 1, 0, 10 * s, 3, 0, 'n');
            box(4 * s, 2, 3, 4 * s, 2, 9, 'v');
            put(4 * s, 2, 3, 'V');
        }
        put(0, 2, 0, '~');
    }

    // Two sealed clean lines under transverse gantries. Air returns run below the assembly rails.
    private void works() {
        for (int s : SIDES) {
            int x = 17 * s;
            span(4 * s, 2, 8, x, 2, 8, 'v');
            box(4 * s, 2, 9, 4 * s, 2, 64, 'v');
            for (int z = 8; z <= 64; z++) {
                box(x - 7, 2, z, x + 7, 2, z, 'C');
                box(x - 7, 10, z, x + 7, 10, z, 'C');
                boolean end = z == 8 || z == 64;
                if (end) box(x - 6, 3, z, x + 6, 9, z, 'g');
                for (int side : SIDES) {
                    int edge = x + 7 * side;
                    box(edge, 3, z, edge, 9, z, (z - 8) % 7 == 0 ? 'p' : 'g');
                    box(x + 5 * side, 0, z, x + 5 * side, 1, z, 'a');
                    put(x + 5 * side, 11, z, 'v');
                    put(x + 3 * side, 10, z, (z - 8) % 3 == 1 ? 'F' : 'C');
                    put(x + 2 * side, 4, z, 't');
                }
                box(x - 2, 3, z, x + 2, 3, z, 'A');
            }
            box(30 * s, 18, 8, 30 * s, 18, 64, 't');
            box(30 * s, 19, 8, 30 * s, 19, 64, 'f');
            for (int z = 15; z <= 57; z += 14) {
                span(4 * s, 2, z, x, 2, z, 'v');
                box(30 * s, 0, z - 1, 30 * s, 18, z + 1, 'f');
                span(36 * s, 0, z, 30 * s, 11, z, 'a');
                span(30 * s, 12, z, x, 20, z, 'f');
                span(30 * s, 20, z, x, 27, z, 'p');
                span(x, 27, z, 0, 20, z, 'f');
                box(x - 3, 19, z - 1, x + 3, 21, z + 1, 'p');
                box(x - 1, 11, z - 1, x + 1, 18, z + 1, 'd');
                box(x - 1, 8, z - 1, x + 1, 10, z + 1, 'P');
                put(x, 7, z, 'l');
                // One drive, precision module and rail segment per gantry.
                put(x, 11, z, 'D');
                put(x, 8, z, 'Z');
                put(x, 3, z, 'Y');
                put(x + 2, 4, z, 'J');
                put(x - 2, 4, z, 'J');
                for (int side : SIDES) {
                    int arm = x + side * 4;
                    span(arm, 3, z, arm, 7, z, 'd');
                    span(arm, 7, z, x + side * 2, 7, z, 'n');
                    put(x + side * 2, 6, z, 'X');
                    span(arm, 12, z, arm, 19, z, 'f');
                    span(arm, 12, z, x, 12, z, 'p');
                    span(x, 23, z, x + 8 * side, 20, z, 'm');
                    put(x + side * 2, 23, z, 'M');
                }
                box(x, 21, z, x, 27, z, 'n');
                // Separate supply cabinets outside the sealed cells. Outward faces stay clear.
                box(29 * s, 0, z + 2, 29 * s, 3, z + 6, 'a');
                box(30 * s, 1, z + 2, 30 * s, 3, z + 6, 'S');
                put(29 * s, 2, z + 1, 'v');
            }
            box(x, 28, 15, x, 28, 57, 'v');
        }
        for (int z = 15; z <= 57; z += 14) box(-30, 20, z, 30, 20, z, 't');
    }

    // Six jacketed retorts discharge into a common tower. The upper counterflow pipes
    // circle the column in opposite phases and return to the outer condensing collar.
    private void matter() {
        for (int y = 0; y <= 40; y++) {
            int r = y <= 5 ? 10 : y <= 8 ? 15 - y : y < 32 ? 7 : min(11, y - 24);
            ring(0, y, 32, r, y % 8 == 0 ? 'a' : y < 9 || y > 31 ? 'p' : 'g');
            if (y == 5 || y == 32) ring(0, y, 32, r + 1, 'f');
            if (y >= 9 && y <= 31) ring(0, y, 32, 5, y % 4 == 1 ? 'c' : 'm');
        }
        for (int s : SIDES) {
            span(s * 4, 2, 9, s * 4, 2, 23, 'v');
            span(s * 4, 2, 41, s * 4, 2, 64, 'v');
            span(s * 4, 0, 64, s * 4, 3, 64, 'a');
            span(s * 4, 3, 64, 0, 3, 64, 'p');
            for (int[] center : RETORTS) if (center[0] * s > 0) retort(center[0], center[1]);
            int x = s * 9, z = 32;
            for (int i = 1; i <= 120; i++) {
                double angle = i * PI / 30;
                int a = s * (int) round(9 * cos(angle)), b = 32 + s * (int) round(9 * sin(angle));
                span(x, 8 + (i - 1) / 5, z, a, 8 + i / 5, b, 'v');
                x = a;
                z = b;
            }
            for (int axis = 0; axis < 2; axis++) {
                int dx = axis == 0 ? s : 0, dz = axis == 0 ? 0 : s;
                span(5 * dx, 9, 32 + 5 * dz, 7 * dx, 9, 32 + 7 * dz, 'm');
                span(7 * dx, 31, 32 + 7 * dz, 11 * dx, 36, 32 + 11 * dz, 'f');
            }
        }
    }

    private void retort(int x, int z) {
        for (int y = 3; y <= 21; y++) {
            int r = y <= 7 ? y : y < 17 ? 7 : 23 - y;
            ring(x, y, z, r, y == 7 || y == 16 ? 'a' : y < 8 || y > 16 ? 'p' : 'g');
            if (y == 9 || y == 14) ring(x, y, z, 8, 'c');
        }
        for (int s : SIDES) {
            span(x + 7 * s, 0, z, x + 7 * s, 16, z, 'f');
            span(x, 0, z + 7 * s, x, 16, z + 7 * s, 'f');
            span(x + 7 * s, 3, z, x, 3, z, 'a');
            span(x, 3, z + 7 * s, x, 3, z, 'a');
            span(x, 12, z, x + 7 * s, 12, z, 'm');
            put(x + 4 * s, 12, z, 'X');
        }
        span(x, 2, z, x / 3, 2, 32 + (z - 32) / 3, 'v');
        box(x - 2, 21, z - 2, x + 2, 21, z + 2, 'p');
        span(x, 22, z, x / 3, 34, 32 + (z - 32) / 3, 'v');
        box(x, 3, z, x, 20, z, 'v');
        put(x, RETORT_HEATER_Y, z, 'E');
        put(x - 3, 10, z - 7, 'i');
        put(x, 7, z, 'V');
        put(x, 9, z + 8, 'I');
        put(x, 14, z - 8, 'I');
        put(x - 3, 12, z, 'M');
        put(x + 3, 12, z, 'M');
        put(x, 12, z, 'Q');
        put(x, 21, z, 'T');
    }

    // Platinum tracery above a bloodsteel floor. Four vaulted sanctums hold the
    // corners of a double pyramid inside two vertical meridians.
    private void magic() {
        for (int r : new int[]{10, 14, 28, 32}) ring(0, 1, 38, r, r == 28 ? 'b' : 'W');
        ring(0, 2, 38, 32, 'm');
        for (int s : SIDES) {
            span(s * 4, 2, 9, s * 4, 1, 28, 'v');
            for (int t : SIDES) {
                span(s * 32, 1, 38, 0, 1, 38 + t * 32, 'W');
                span(s * 28, 1, 38, 0, 1, 38 + t * 28, 'm');
                span(s * 10, 1, 38 + t * 10, s * 22, 1, 38 + t * 22, 'b');
                sanctum(s * 22, 38 + t * 22);
                // Rising ribs spring from each altar, meeting above the crystal.
                span(s * 22, 22, 38 + t * 22, s * 16, 34, 38 + t * 16, 'b');
                span(s * 16, 34, 38 + t * 16, s * 6, 42, 38 + t * 6, 'W');
                span(s * 6, 42, 38 + t * 6, 0, 44, 38, 'e');
            }
            for (int axis = 0; axis < 2; axis++) {
                int dx = axis == 0 ? s : 0, dz = axis == 0 ? 0 : s;
                span(0, 1, 38, 32 * dx, 1, 38 + 32 * dz, 'b');
                span(32 * dx, 2, 38 + 32 * dz, 38 * dx, 8, 38 + 38 * dz, 'W');
                span(32 * dx, 2, 38 + 32 * dz, 32 * dx, 10, 38 + 32 * dz, 'p');
                span(32 * dx, 10, 38 + 32 * dz, 38 * dx, 8, 38 + 38 * dz, 'b');
                put(38 * dx, 8, 38 + 38 * dz, 'u');
                int r = 0;
                for (int y = 5; y <= 40; y++) {
                    int next = (int) round(sqrt(324 - (y - 22) * (y - 22)));
                    span(dx * r, y - 1, 38 + dz * r, dx * next, y, 38 + dz * next, 'W');
                    r = next;
                }
                span(10 * dx, 22, 38 + 10 * dz, 18 * dx, 22, 38 + 18 * dz, 'm');
            }
        }
        box(0, 0, 38, 0, 44, 38, 'v');
        for (int y = 12; y <= 32; y++) {
            int r = 10 - abs(y - 22);
            for (int x = -r; x <= r; x++) for (int s : SIDES) {
                int z = 38 + s * (r - abs(x));
                char part = x == 0 || abs(x) == r ? 'W' : y == 22 ? 'e' : 'g';
                put(x, y, z, part);
                if (abs(x) < r) put(x, y, z - s, 'm');
            }
        }
        ring(0, 22, 38, 13, 'u');
        put(0, 44, 38, 'u');
        put(0, 10, 38, 'V');
        put(0, 34, 38, 'V');
        for (int s : SIDES) {
            put(s * 12, 22, 38, 'M');
            put(0, 22, 38 + s * 12, 'M');
        }
    }

    private void sanctum(int x, int z) {
        box(x - 8, 0, z - 8, x + 8, 0, z + 8, 'b');
        ring(x, 1, z, 8, 'W');
        ring(x, 2, z, 7, 'e');
        box(x - 3, 1, z - 3, x + 3, 2, z + 3, 'W');
        box(x - 2, 3, z - 2, x + 2, 3, z + 2, 'r');
        put(x, 4, z, 'u');
        put(x, 2, z, 'w');
        for (int s : SIDES) for (int t : SIDES) {
            int a = x + 6 * s, b = z + 6 * t;
            box(a - 1, 1, b - 1, a + 1, 3, b + 1, 'p');
            box(a, 4, b, a, 15, b, 'b');
            box(a, 5, b + t, a, 14, b + t, 'W');
            put(a, 8, b, 'X');
            put(a, 7, b, 'B');
            put(a, 9, b, 'B');
            put(a, 8, b + t, 'w');
            span(a, 15, b, x + s * 4, 19, z + t * 4, 'W');
            span(x + s * 4, 19, z + t * 4, x, 22, z, 'b');
            span(a, 15, b, a, 18, z, 'e');
            span(a, 15, b, x, 18, b, 'e');
            put(a, 15, b, 'h');
        }
    }

    // Four jacketed heat exchangers around a stepped central refrigeration column.
    private void night() {
        for (int x : SIDES) for (int z : SIDES) {
            int cx = x * 19, cz = 30 + z * 19;
            for (int y = 0; y <= 21; y++) {
                int r = y < 3 ? 10 : y > 17 ? 25 - y : 8;
                ring(cx, y, cz, r, y % 6 == 0 ? 'a' : y < 4 || y >= 17 ? 'p' : 'g');
                if (y % 4 == 1 && y < 18) ring(cx, y, cz, 9, 'c');
            }
            for (int s : SIDES) {
                span(cx, 0, cz, cx, 0, cz + 9 * s, 'v');
                span(cx, 0, cz, cx + 9 * s, 0, cz, 'v');
                box(cx + s * 9, 0, cz, cx + s * 9, 17, cz, 'f');
                box(cx, 0, cz + s * 9, cx, 17, cz + s * 9, 'f');
                span(cx, 17, cz + s * 9, cx, 22, cz + s * 4, 'f');
                box(cx + 4 * s, 0, cz, cx + 4 * s, 3, cz, 'a');
                box(cx, 0, cz + 4 * s, cx, 2, cz + 4 * s, 'a');
                put(cx + 4 * s, 4, cz, 'H');
                put(cx + 9 * s, 9, cz + 1, 'I');
                put(cx, 3, cz + 4 * s, 'X');
            }
            span(cx, 4, cz, x * 7, 8, 30 + z * 7, 'v');
            span(cx, 22, cz, x * 6, 29, 30 + z * 6, 'm');
            box(cx - 2, 21, cz - 2, cx + 2, 21, cz + 2, 'p');
            put(cx, 22, cz, 'l');
            box(cx, 3, cz, cx, 20, cz, 'v');
            put(cx, 20, cz, 'V');
            put(cx - x, 22, cz, 'M');
            ring(cx, 2, cz, 11, 'f');
        }
        for (int y = 0; y < 37; y++) {
            int r = y < 8 ? 11 : y < 29 ? 9 : 38 - y;
            ring(0, y, 30, r, y % 5 == 0 ? 'c' : y % 5 == 1 ? 'a' : 'p');
            if (y > 7 && y < 29) for (int s : SIDES) {
                put(0, y, 30 + s * 9, 'g');
                put(s * 9, y, 30, 'g');
            }
        }
        ring(0, 7, 30, 10, 'f');
        ring(0, 35, 30, 2, 'f');
        for (int r = 2; r <= 9; r++) ring(0, 29, 30, r, 'm');
        for (int s : SIDES) {
            box(4 * s, 2, 9, 4 * s, 2, 20, 'v');
            span(4 * s, 2, 8, 11 * s, 2, 11, 'f');
        }
    }

    // A straight optical bench with repeating octagonal lenses and wafer clean bays.
    private void etch() {
        for (int s : SIDES) {
            box(s * 5, 0, 3, s * 5, 1, 94, 'a');
            box(s * 4, 2, 4, s * 4, 2, 94, 'v');
            box(s * 12, 8, 7, s * 12, 8, 91, 't');
        }
        for (int z = 7; z <= 91; z += 12) {
            for (int s : SIDES) {
                span(5 * s, 1, z, 13 * s, 9, z, 'f');
                span(13 * s, 9, z, 13 * s, 20, z, 'p');
                span(13 * s, 20, z, 7 * s, 26, z, 'f');
                span(13 * s, 9, z, 20 * s, 0, z, 'a');
                box(s * 13, 13, z, s * 13, 16, z, 'n');
                put(12 * s, 15, z, 'X');
                put(11 * s, 15, z, 'L');
                put(12 * s, 8, z == 91 ? z - 1 : z + 1, 'J');
                int prev = 0;
                for (int y = 6; y <= 25; y++) {
                    int x = (int) round(sqrt(100 - (y - 15) * (y - 15)));
                    span(s * prev, y - 1, z, s * x, y, z, 'm');
                    prev = x;
                }
                put(10 * s, 15, z, 'M');
            }
            box(-7, 26, z, 7, 26, z, 'p');
            box(-5, 1, z, 5, 4, z, 'p');
            put(0, 4, z, 'l');
            put(0, 25, z, 'l');
            if (z == 91) break;
            for (int i = z + 2; i <= z + 10; i++) {
                box(-8, 3, i, 8, 3, i, 'p');
                box(-8, 9, i, 8, 9, i, 'g');
                for (int s : SIDES) box(8 * s, 4, i, 8 * s, 8, i, 'g');
                // Dedicated side rails leave a clear outward beam path even with all 128 target lanes equipped.
                if (i >= z + 3 && i <= z + 8) for (int s : SIDES) put(9 * s, 5, i, 'S');
                if (i == z + 2 || i == z + 10) box(-7, 4, i, 7, 8, i, 'g');
                box(-1, 4, i, 1, 4, i, 't');
                put(0, 9, i, 'm');
            }
            for (int s : SIDES) {
                put(4 * s, 9, z + 6, 'F');
                put(4 * s, 3, z + 6, 'P');
            }
        }
    }

    // Four toroidal ignition vessels with nested winding bands and a shared central mast.
    private void fusion() {
        for (int x : SIDES) for (int z : SIDES) {
            int cx = x * 23, cz = 42 + z * 23;
            for (int y = 4; y <= 16; y++) {
                int half = (int) round(sqrt(36 - (y - 10) * (y - 10)));
                char skin = y == 10 ? 'c' : abs(y - 10) <= 2 ? 'g' : 'G';
                ring(cx, y, cz, 13 + half, skin);
                ring(cx, y, cz, 13 - half, skin);
                if (half == 0) for (int r = 11; r <= 15; r++) ring(cx, y, cz, r, 'p');
            }
            ring(cx, 10, cz, 13, 'm');
            span(cx - x * 13, 17, cz, x * 4, 27, 42 + z * 4, 'm');
            span(cx, 1, cz - z * 13, x * 4, 2, 42 + z * 4, 'v');
            for (int s : SIDES) for (int n = 0; n < 2; n++) {
                int dx = n == 0 ? s : 0, dz = n == 0 ? 0 : s;
                span(cx + dx * 7, 1, cz + dz * 7, cx + dx * 19, 1, cz + dz * 19, 'f');
                span(cx + dx * 7, 17, cz + dz * 7, cx + dx * 19, 17, cz + dz * 19, 'c');
                for (int r : new int[]{7, 19}) {
                    int u = cx + dx * r, v = cz + dz * r;
                    box(u, 0, v, u, 17, v, 'f');
                    box(u, 8, v, u, 12, v, 'c');
                    put(u, 10, v, r == 7 ? 'X' : 'l');
                }
                span(cx + dx * 8, 10, cz + dz * 8, cx + dx * 12, 10, cz + dz * 12, 'v');
                put(cx + dx * 13, 10, cz + dz * 13, 'K');
                put(cx + dx * 13, 17, cz + dz * 13, 'R');
                put(cx + dx * 7, 9, cz + dz * 7, 'I');
                put(cx + dx * 12, 10, cz + dz * 12, 'V');
                put(cx + dx * 13 + dz, 10, cz + dz * 13 + dx, 'M');
            }
        }
        for (int y = 0; y <= 30; y++) ring(0, y, 42, y > 27 ? 32 - y : 6, y % 4 == 0 ? 'c' : 'p');
        for (int r = 4; r <= 6; r++) ring(0, 28, 42, r, 'f');
        ring(0, 29, 42, 2, 'f');
        for (int s : SIDES) box(4 * s, 2, 4, 4 * s, 2, 38, 'v');
    }
}
