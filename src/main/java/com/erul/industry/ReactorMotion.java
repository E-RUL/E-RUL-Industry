package com.erul.industry;

import static java.lang.Math.*;

/** Radii in blocks. Only the paid server progress advances the envelope. */
final class ReactorMotion {
    static double ramp(double t, double a, double b) {
        double q = max(0, min(1, (t - a) / (b - a)));
        return q*q*(3 - 2*q);
    }

    static double radius(double t, boolean release) {
        if (t < 40) return .5 + 1.5 * ramp(t, 0, 40);
        if (t < 220) return 2 + 10 * ramp(t, 40, 220);
        if (t < 280) return 12 + ramp(t, 220, 280);
        if (t < 340) return 13 - 11.5 * ramp(t, 280, 340);
        if (t < 350) return 1.5 - .7 * ramp(t, 340, 346);
        if (t < 366) return .8 + (release ? 34.2 : 20.2) * ramp(t, 350, 366);
        return release ? 35 + 15 * ramp(t, 366, 400) : 21 + 11 * ramp(t, 366, 390);
    }
}
