package dev.emerald.funnel;

import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;

class NeoArmMotionTest {
    @Test void burstStartsAfterExtensionAndRetracts() {
        var motion = new NeoArmMotion();
        assertTrue(motion.trigger(100,3,8,14,9));
        assertTrue(motion.amount(103)<0);
        for(int i=100;i<120;i++)
            assertEquals(i==111 || i==114 || i==117,motion.fire(i,3));
        assertEquals(1.0,motion.amount(111));
        assertEquals(.5,motion.amount(127));
        assertEquals(0.0,motion.amount(134));
    }

    @Test void clicksDoNotRestartWindupOrSnapBackDuringReturn() {
        var motion = new NeoArmMotion();
        motion.trigger(100,3,8,14,9);
        assertFalse(motion.trigger(106,3,8,14,9));
        assertTrue(motion.fire(111,3));
        assertFalse(motion.trigger(118,3,8,14,9));
        assertTrue(motion.fire(126,3));
        assertEquals(.5,motion.amount(134));
        assertTrue(motion.trigger(134,3,8,14,9));
        assertEquals(.5,motion.amount(134));
        assertFalse(motion.fire(137,3));
        assertTrue(motion.fire(138,3));
    }
}
