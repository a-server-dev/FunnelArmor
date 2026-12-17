package dev.emerald.funnel;

/** Normalized stroke and chain tension for the four hammer motions. */
final class SwingTiming {
    private SwingTiming() {}

    static double sweep(double phase) {
        double t=Math.clamp(phase,0.0,1.0);
        // Quintic ease with a short backswing and follow-through.
        return t*t*t*(10+t*(6*t-15))-.045*Math.sin(2*Math.PI*t);
    }

    static double recall(int ticks, double distance) {
        return Math.min(.26+.29*Math.min(ticks,5),Math.min(distance,.12+distance*.53));
    }
}
