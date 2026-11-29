package dev.emerald.funnel;

/**
 * Pure, testable local-space flight formations for 11 Aerial bits.
 * X is player's right, Y is up, Z is in front of the player.
 * All positions are world-block units, independent of display model scale.
 */
final class AerialFlightMath {
    static final int BITS = 11;
    private AerialFlightMath() {}

    record Offset(double side, double height, double forward) {}

    static double progress(long now, long start, int duration) {
        if (duration <= 0) return 1;
        double t = Math.max(0, Math.min(1, (now - start) / (double)duration));
        return t * t * (3 - 2 * t);
    }

    static Offset mix(Offset start, Offset end, double amount) {
        double a = Math.max(0, Math.min(1, amount));
        return new Offset(start.side() + (end.side() - start.side()) * a,
                start.height() + (end.height() - start.height()) * a,
                start.forward() + (end.forward() - start.forward()) * a);
    }

    static Offset free(long tick, int bit) {
        check(bit);
        // Non-uniform precession, unique phases, three different frequencies:
        // the bits wander rather than staying in a symmetric fixed formation.
        double t = tick * .045 + bit * 2.399963229728653;
        double phase = t + .34 * Math.sin(t * .47 + bit * 1.17);
        double radius = 1.55 + .33 * Math.sin(t * .61 + bit * 2.29);
        return new Offset(
                Math.cos(phase) * radius,
                1.85 + .52 * Math.sin(t * 1.23 + bit * .77) + .15 * Math.cos(t * .41),
                Math.sin(phase) * radius);
    }

    // Local displacements of the eleven detachable pieces in the assembled shield.
    private static final double[][] SHIELD_MOUNTS = {
        {0,12.4,1.045}, {-1.85369,12.8,.295}, {1.85369,12.8,.295},
        {0,7.595,1.11}, {-2.76575,8.52962,1.14}, {2.76575,8.52962,1.14},
        {-2.86893,.46,.2}, {2.86893,.46,.2}, {0,3.25,.8225},
        {-1.17767,-1.95,-.165}, {1.17767,-1.95,-.165}
    };

    static Offset shield(int bit) {
        check(bit);
        var mount = SHIELD_MOUNTS[bit];
        return new Offset(.48 + mount[0] / 16, .94 + mount[1] / 16, .76 - mount[2] / 16);
    }

    static double dockingProgress(double elapsed, int bit, boolean release) {
        check(bit);
        // Outer rails arrive first, then the shoulders and finally the center
        // lock. Releasing the assembly uses the opposite order.
        double delay = switch (bit) {
            case 6, 7, 9, 10 -> 0;
            case 1, 2, 4, 5 -> .18;
            default -> .34;
        };
        if (release) delay = .34 - delay;
        double t = Math.clamp((elapsed - delay) / .66, 0, 1);
        return t * t * (3 - 2 * t);
    }

    static Offset rifle(int bit) {
        check(bit);
        // Narrow converging multi-layer weapon dock at the aiming shoulder.
        int row = bit / 4;
        int column = bit % 4;
        return new Offset(.48 + (row - 1) * .10,
                1.55 + (column - 1.5) * .18, .86 + column * .22);
    }

    static double horizontalYaw(double dx, double dz) {
        return Math.toDegrees(Math.atan2(-dx, dz));
    }

    static double pitch(double dx, double dy, double dz) {
        return -Math.toDegrees(Math.atan2(dy, Math.hypot(dx, dz)));
    }

    private static void check(int bit) {
        if (bit < 0 || bit >= BITS) throw new IllegalArgumentException("Bit index: " + bit);
    }
}
