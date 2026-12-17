package dev.emerald.funnel;

import static org.junit.jupiter.api.Assertions.*;
import org.junit.jupiter.api.Test;

class SwingTimingTest {
    @Test void hammerLoadsThenAcceleratesAcrossTheTarget() {
        assertEquals(0,SwingTiming.sweep(0),1e-8);
        assertTrue(SwingTiming.sweep(.08)<0);
        assertEquals(.5,SwingTiming.sweep(.5),1e-8);
        assertTrue(SwingTiming.sweep(.6)-SwingTiming.sweep(.4)>.36);
        assertEquals(1,SwingTiming.sweep(1),1e-8);
    }
    @Test void chainTakesUpSlackThenSlowsNearTheHand() {
        assertTrue(SwingTiming.recall(0,7)<SwingTiming.recall(3,7));
        assertTrue(SwingTiming.recall(4,.5)<SwingTiming.recall(4,3));
        assertEquals(.1,SwingTiming.recall(6,.1),1e-8);
    }
}
