package dev.emerald.funnel;

/** Tick-based envelope shared by both arms. The burst timer starts after extension. */
final class NeoArmMotion {
    private long start, ready, end, next;
    private int draw, extend, release;
    private double initial;

    boolean trigger(long now, int windup, int reach, int retract, int burst) {
        boolean starting = now >= end;
        if (starting) {
            initial = amount(now);
            start = now;
            draw = initial > 0 ? 0 : windup;
            extend = Math.max(1, (int)Math.ceil(reach * (1 - initial)));
            ready = start + draw + extend;
            release = retract;
        }
        end = Math.max(now, ready) + burst;
        return starting;
    }

    boolean fire(long now, int interval) {
        if (now < ready || now >= end || now < next) return false;
        next = now + interval;
        return true;
    }

    double amount(long now) {
        if (now >= end + release) return 0;
        if (now >= end) return 1 - ease((now - end)/(double) release);
        long elapsed = now - start;
        if (elapsed < draw) return -.16 * ease(elapsed/(double) draw);
        if (now >= ready) return 1;
        double from = draw > 0 ? -.16 : initial;
        return from + (1-from)*ease((elapsed-draw)/(double) extend);
    }

    private static double ease(double t) {
        return t*t*(3-2*t);
    }
}
