package dev.emerald.funnel;

import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;

class FinFunnelOrientationV2Test {
    private static void assertFaces(float yaw, double playerYaw, double expectedRight, double expectedForward) {
        double relative = Math.toRadians(yaw - playerYaw);
        // Local -X -> (-cos(yaw), -sin(yaw)) in player-relative horizontal plane.
        double len = Math.hypot(expectedRight,expectedForward);
        assertEquals(expectedRight/len,-Math.cos(relative),1.e-6);
        assertEquals(expectedForward/len,-Math.sin(relative),1.e-6);
    }
    @Test void storedAndStationaryFormationsPointAhead() {
        for (FinFormationMode m : FinFormationMode.values()) {
            if (m == FinFormationMode.ORBIT || m == FinFormationMode.SPIRAL) continue;
            float yaw = FinFunnelOrientation.finFormationYaw(30, m,0.5,0.9,0);
            assertFaces(yaw,30,0,1);
        }
    }
    @Test void orbitAndSpiralPointOutward() {
        for (FinFormationMode m : new FinFormationMode[] {FinFormationMode.ORBIT,FinFormationMode.SPIRAL})
            assertFaces(FinFunnelOrientation.finFormationYaw(45,m,1,1,0),45,1,1);
    }
    @Test void allFourBarrierEmittersAimInwardIncludingTheVerticalApex() {
        for (float yaw : new float[]{0, 90, 232}) {
            double angle = Math.toRadians(yaw);
            for (int i = 0; i < FinBarrierGeometry.VERTICES.size(); i++) {
                var vertex = FinBarrierGeometry.VERTICES.get(i);
                var outward = new org.joml.Vector3f(
                        (float) (Math.cos(angle) * vertex.right() - Math.sin(angle) * vertex.forward()),
                        (float) (vertex.up() - 1.15),
                        (float) (Math.sin(angle) * vertex.right() + Math.cos(angle) * vertex.forward()));
                var rotation = FinBarrierGeometry.emitterRotation(i, yaw);
                var muzzle = new org.joml.Vector3f(-1, 0, 0);
                rotation.transform(muzzle);
                assertEquals(-1, muzzle.dot(outward.normalize()), 1e-6);
                for (float scale : new float[]{.8f, 1.45f, 3f}) {
                    var contact = FinBarrierGeometry.CONTACT_IN_MODEL.vector()
                            .sub(8, 8, 8).mul(scale / 16);
                    var center = rotation.transform(new org.joml.Vector3f(contact));
                    var offset = FinBarrierGeometry.emitterOffset(rotation, scale,
                            new FinBarrierGeometry.ArmPose(0, 0, 0));
                    assertEquals(0, offset.add(center).length(), 1e-6);
                }
            }
        }
    }
    @Test void adjustmentAndLegacyMathAreFinite() {
        assertEquals(-90,FinFunnelOrientation.towardRelative(0,0,1,0),1.e-7);
        assertEquals(-75,FinFunnelOrientation.towardRelative(0,0,1,15),1.e-7);
        assertEquals(90,FinFunnelOrientation.formationYaw(0,0,1,90),1.e-7);
        assertThrows(IllegalArgumentException.class,
                () -> FinFunnelOrientation.towardRelative(0,0,0,0));
    }
}
