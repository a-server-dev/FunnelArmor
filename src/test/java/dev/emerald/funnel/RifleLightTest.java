package dev.emerald.funnel;

import org.bukkit.util.Vector;
import org.joml.Vector3f;
import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.assertEquals;

class RifleLightTest {
    @Test void bothLayersEndAtTheClippedHitEvenForVerticalShots() {
        for (Vector axis : new Vector[]{new Vector(0,1,0), new Vector(0,-1,0),
                new Vector(0,0,-1), new Vector(-3,4,5).normalize()}) {
            for (float width : new float[]{.2f, .084f}) {
                var matrix = RifleLight.transform(axis, 36, width);
                var start = matrix.transformPosition(new Vector3f(.5f,.5f,0));
                var end = matrix.transformPosition(new Vector3f(.5f,.5f,1));
                var expected = new Vector3f((float)axis.getX(), (float)axis.getY(),
                        (float)axis.getZ()).mul(18);
                assertEquals(0, end.distance(expected), .0001);
                assertEquals(0, start.distance(expected.negate()), .0001);
            }
        }
    }
}
