package dev.emerald.funnel;

import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static dev.emerald.funnel.AerialInputRouting.Intent.*;

class AerialInputRoutingTest {
    @Test void onlyTheMainHandControllerCanTriggerAerialRightClickActions() {
        for (boolean sneaking : new boolean[]{true, false}) {
            for (boolean rifle : new boolean[]{true, false}) {
                assertEquals(NONE, AerialInputRouting.route(false, sneaking, rifle));
            }
        }
    }

    @Test void rightClickKeepsFreeModeAutomaticAndControlsTheRifle() {
        assertEquals(NONE, AerialInputRouting.route(true, false, false));
        assertEquals(RIFLE_TOGGLE, AerialInputRouting.route(true, true, false));
        assertEquals(RIFLE_TOGGLE, AerialInputRouting.route(true, true, true));
        assertEquals(RIFLE_FIRE, AerialInputRouting.route(true, false, true));
    }
}
