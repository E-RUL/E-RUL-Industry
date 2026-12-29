package com.erul.industry;

import java.math.BigInteger;

/** All rounding is done on the whole lane. Even a discounted single operation costs at least one EU. */
final class MegaMath {
    private static final BigInteger HUNDRED = BigInteger.valueOf(100);

    static BigInteger total(int eut, int ticks, int count, int percent) {
        BigInteger work = BigInteger.valueOf((long) eut * ticks).multiply(BigInteger.valueOf(count));
        return work.multiply(BigInteger.valueOf(percent)).add(BigInteger.valueOf(99)).divide(HUNDRED);
    }

    static int fit(BigInteger budget, int eut, int ticks, int percent, long duration, int limit) {
        if (budget.signum() <= 0 || limit <= 0) return 0;
        BigInteger unit = BigInteger.valueOf((long) eut * ticks).multiply(BigInteger.valueOf(percent));
        return budget.multiply(BigInteger.valueOf(duration * 100)).divide(unit)
            .min(BigInteger.valueOf(limit)).intValue();
    }

    static long duration(int ticks, int speed) {
        return Math.max(1, (ticks + (long) speed - 1) / speed);
    }

    // Ionisation has an absolute energy floor. Rounding happens after multiplying the whole lane.
    static BigInteger plasmaPower(BigInteger energy, int count, long duration) {
        return energy.multiply(BigInteger.valueOf(count)).add(BigInteger.valueOf(duration - 1))
            .divide(BigInteger.valueOf(duration));
    }

    static int fitEnergy(BigInteger budget, BigInteger energy, long duration, int limit) {
        if (budget.signum() <= 0 || energy.signum() <= 0 || limit <= 0) return 0;
        return budget.multiply(BigInteger.valueOf(duration)).divide(energy).min(BigInteger.valueOf(limit)).intValue();
    }

    static long accepted(long offered, long taken) {
        return Math.max(0L, Math.min(offered, taken));
    }
}
