package com.erul.industry;

import static java.lang.Math.*;

/** Local coordinates of the receiver, the four pickup arms and the illuminated face.
 * Geometry is rebuilt on lock changes only. One step of a ray takes two ticks. */
final class CaptureField {
    static final int HIT = 14, TURN = 21, END = 36;
    static final double FOCUS = 6.85;
    private static final int[][] PICKUPS = {{7, 3}, {6, 14}, {16, 13}};
    static final Path[] ARMS = new Path[4];
    static {
        for (int arm = 0; arm < ARMS.length; arm++) {
            int sx = (arm & 1) == 0 ? 1 : -1, sy = (arm & 2) == 0 ? 1 : -1;
            Path path = ARMS[arm] = new Path(24);
            path.set(0, 0, 0, FOCUS);
            path.set(1, sx * 1.7, sy * 1.7, 5.8);
            // Outside the elbow of the three-block section in PlantLayout.dish().
            for (int n = 1; n <= 22; n++) {
                path.set(1 + n, sx * (2.1 + 16 * pow(n / 22., .78)),
                    sy * (2.1 + 16 * pow(n / 22., 1.18)), 2 + n);
            }
            path.set(24, sx * 16.6, sy * 16.6, 23.2);
        }
    }

    static final class Path {
        final double[] x, y, z;
        Path(int last) {
            x = new double[last + 1]; y = new double[last + 1]; z = new double[last + 1];
        }
        void set(int i, double u, double v, double w) {
            x[i] = u; y[i] = 36 + v; z[i] = w;
        }
    }

    final Path[] rays = new Path[4 * PICKUPS.length];
    final double centreX, centreY, centreZ;
    double minX, minY, minZ, maxX, maxY, maxZ;

    CaptureField(PlantSignal s) {
        centreX = s.x + .5 - s.dz * s.basis * 33;
        centreY = s.y + .5 + 36;
        centreZ = s.z + .5 + s.dx * s.basis * 33;
        minX = centreX - 28; maxX = centreX + 28;
        minY = centreY - 28; maxY = centreY + 28;
        minZ = centreZ - 28; maxZ = centreZ + 28;
        include(s, 0, 36, 0);
        for (int layer = 0; layer < PICKUPS.length; layer++) {
            int x = PICKUPS[layer][0], y = PICKUPS[layer][1];
            for (int quadrant = 0; quadrant < 4; quadrant++) {
                Path ray = ray(s, x, y, layer == 1 ? -1 : 1);
                rays[layer * 4 + quadrant] = ray;
                include(s, ray.x[0], ray.y[0], ray.z[0]);
                int next = -y;
                y = x; x = next;
            }
        }
    }

    private void include(PlantSignal s, double x, double y, double z) {
        double wx = s.x + .5 + s.dx * x - s.basis * s.dz * z;
        double wy = s.y + .5 + y;
        double wz = s.z + .5 + s.dz * x + s.basis * s.dx * z;
        minX = min(minX, wx - 4); maxX = max(maxX, wx + 4);
        minY = min(minY, wy - 4); maxY = max(maxY, wy + 4);
        minZ = min(minZ, wz - 4); maxZ = max(maxZ, wz + 4);
    }

    private static Path ray(PlantSignal s, int x, int y, int spin) {
        Path path = new Path(END);
        int square = x * x + y * y;
        double z = PlantLayout.bowl(square) - 1.05;
        // Clip each individual incident ray on its line to the actual target. Never overshoot a near rift.
        double dx = s.lockX - x, dy = s.lockY - y, dz = 33 + s.lockZ - z;
        double reach = min(1, 112 / sqrt(dx * dx + dy * dy + dz * dz));
        for (int i = 0; i <= HIT; i++) {
            double q = reach * (1 - i / (double)HIT);
            path.set(i, x + dx * q, y + dy * q, z + dz * q);
        }
        // Skim the paraboloid, then lift away from its tangent to a common focus behind the feed horn.
        double angle = atan2(y, x), radius = sqrt(square);
        for (int i = HIT + 1; i <= TURN; i++) {
            double q = (i - HIT) / (double)(TURN - HIT);
            double a = angle + spin * .36 * q, r = radius * (1 - .23 * q);
            path.set(i, r * cos(a), r * sin(a), z + (square - r * r) / 36 - 1.3 * q * q);
        }
        for (int i = TURN + 1; i <= END; i++) {
            double q = (i - TURN) / (double)(END - TURN);
            double a = angle + spin * (.36 + .54 * q);
            double r = radius * .77 * (1 - q) * (1 - .22 * q);
            path.set(i, r * cos(a), r * sin(a), path.z[TURN] + (FOCUS - path.z[TURN]) * pow(q, 1.45));
        }
        return path;
    }
}
