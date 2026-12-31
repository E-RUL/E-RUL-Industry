package com.erul.industry;

/** Local x is measured from the centreline, y from the pavement and z from the front step. */
final class ResearchLayout {
    static final int WIDTH = 23, HEIGHT = 12, DEPTH = 15;
    static final int LEFT = WIDTH / 2, TOP = HEIGHT - 2, FRONT = 6;

    private ResearchLayout() {}

    static String[][] layers() {
        String[][] rows = new String[DEPTH][HEIGHT];
        for (int z = 0; z < DEPTH; z++) for (int y = 0; y < HEIGHT; y++) {
            StringBuilder row = new StringBuilder(WIDTH);
            for (int x = -LEFT; x <= LEFT; x++) row.append(part(Math.abs(x), y, z));
            rows[z][HEIGHT - 1 - y] = row.toString();
        }
        return rows;
    }

    private static char part(int x, int y, int z) {
        if (x > 4) return wing(x, y, z);
        if (z < 4) {
            // Keep both entrance piers in place when moving the controller to the dais.
            if (x > 2 + Math.min(z, 2)) return ' ';
            if (y == 0) return x == 2 ? 'P' : x < 2 ? 'T' : 'S';
            if (z < 2) return y <= 3 && x < 3 ? 'X' : ' ';
            if (y <= 3) return x == 3 ? (y == 2 ? 'O' : 'E') : x < 3 ? 'X' : ' ';
            if (y == 4 && x == 3) return z == 2 ? 'P' : 'L';
            if (y == 5 && x == 3 && z == 3) return 'P';
            if (x < 3 && y <= 7) return 'X';
            return ' ';
        }
        if (z >= 13) return dock(x, y, z);
        if (y == 0) return x == 4 ? 'S' : x == 2 ? 'P' : 'T';

        // The outer piers rise past the wings, then step in around the roof lantern.
        if (y == 11) return x > 2 || z < 6 || z > 10 ? ' ' : x == 2 || z == 6 || z == 10 ? 'S' : 'G';
        if (y == 10) {
            if (x == 4 || z == 4 || z == 12) return ' ';
            return x == 3 || z == 5 || z == 11 ? 'T' : x == 0 && z == 8 ? 'C' : x == 2 ? 'B' : 'X';
        }
        if (y == 9) {
            if (x == 4 || z == 4 || z == 12) return 'S';
            if (x == 3 || z == 5 || z == 11) return 'P';
            if (x == 2 && z == 8) return 'O';
            return z == 8 && x == 0 ? 'B' : 'X';
        }
        if (x == 4) {
            if (z == 4 || z == 12) return y == 1 || y >= 8 ? 'S' : 'E';
            if (z == 5 || z == 11) return y <= 6 ? 'T' : 'O';
            if (y == 8) return 'T';
            if (y <= 3 && z >= 7 && z <= 9) return 'X';
            return y == 1 ? 'S' : 'G';
        }
        if (z == 4 || z == 12) {
            if (x == 3) return y <= 4 || y == 8 ? 'T' : 'O';
            if (y == 8) return x == 2 ? 'L' : 'P';
            if (z == 4 && y <= 3) return 'X';
            if (z == 4 && y == 4 && x == 2) return 'P';
            return y == 1 ? 'S' : 'G';
        }
        // Twin suspension rails and a vertical toroid with a luminous processor at its focus.
        int dz = Math.abs(z - 8);
        if (x == 3 && dz == 2) return y == 1 ? 'P' : y == 2 ? 'L' : 'O';
        if (x == 2 && dz == 0 && y == 8) return 'O';
        if (x <= 2 && dz <= 1 && y >= 3 && y <= 8) {
            int r = x + Math.abs(y - 6);
            if (dz == 0) {
                if (y == 3) return x == 0 ? 'C' : 'X';
                if (r <= 1) return r == 0 ? 'L' : 'B';
                if (r == 2) return 'C';
                if (r == 3) return 'K';
            } else if (r == 2) return 'K';
            else if (r == 0) return 'G';
        }
        if (y == 1 && x == 0 && z == FRONT) return '~';
        if (y == 1 && x + dz <= 2) return x + dz == 2 ? 'S' : x + dz == 1 ? 'P' : 'L';
        return 'X';
    }

    private static char wing(int x, int y, int z) {
        // Slotted eaves above alternating glazed bays and exposed service ribs.
        if (z < 4 || z > 12 || y > 6) return ' ';
        int d = Math.abs(z - 8);
        if (d == 4 && x >= 10) return ' ';
        if (y == 0) return d == 4 || x >= 10 ? 'S' : 'T';
        if (y == 6) {
            if (x == 6 && d <= 3) return d == 3 ? 'S' : 'T';
            if (x == 8 && d <= 2) return d == 2 ? 'S' : 'K';
            return ' ';
        }
        if (x == 11) {
            if (y == 5) return 'S';
            if (d == 3 || d == 0) return y == 1 ? 'S' : 'T';
            if (z > 8 && y <= 2) return 'U';
            return y == 1 || y == 4 ? 'S' : 'G';
        }
        if (y == 5) {
            if (d == 4) return 'T';
            if (x == 5 || x == 10) return 'S';
            return x == 7 && d == 0 ? 'L' : x == 9 && d <= 2 ? 'G' : 'T';
        }
        if (d == 4 || x == 10 && d == 3) {
            if (x == 5 || x >= 9) return y == 4 ? 'P' : 'S';
            if (y == 4) return 'P';
            return y == 1 ? 'S' : 'G';
        }
        if (x == 10 && d == 0) return y == 4 ? 'T' : 'O';
        if ((x == 6 || x == 8 || x == 9) && d == 2)
            return y == 4 ? 'T' : y == 1 ? 'S' : y == 3 ? 'B' : x == 8 ? 'C' : 'K';
        if (x == 6 && y == 4) return 'E';
        return 'X';
    }

    private static char dock(int x, int y, int z) {
        if (y > 4 || z == 14 && x == 4) return ' ';
        if (y == 0 || y == 4) return 'S';
        if (z == 14 && x > 0 && y <= 2) return 'U';
        if (x == 4) return 'T';
        if (y == 3) return z == 14 ? 'P' : 'E';
        return x == 0 || y == 2 ? 'B' : 'S';
    }
}
