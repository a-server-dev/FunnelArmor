package dev.emerald.funnel;

import org.bukkit.util.Vector;
import org.joml.Vector3f;
import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.assertEquals;

class RifleLightTest {
    @Test void beamStaysAnchoredDuringFlightAndDecay() {
        for (Vector axis : new Vector[]{new Vector(0,1,0), new Vector(0,-1,0),
                new Vector(0,0,-1), new Vector(-3,4,5).normalize()}) {
            for (float width : new float[]{.2f, .084f}) {
                for (float length : new float[]{.05f, 1.35f, 18f, 36f}) {
                var pose = RifleLight.segment(axis, length, width);
                var matrix = new org.joml.Matrix4f().translation(pose.getTranslation())
                        .rotate(pose.getLeftRotation()).scale(pose.getScale());
                var start = matrix.transformPosition(new Vector3f(0,0,-.5f));
                var end = matrix.transformPosition(new Vector3f(0,0,.5f));
                var expected = new Vector3f((float)axis.getX(), (float)axis.getY(),
                        (float)axis.getZ()).mul(length);
                assertEquals(0, end.distance(expected), .0001);
                assertEquals(0, start.length(), .0001);
                }
            }
        }
    }
}
