package dev.emerald.funnel;

import java.util.List;
import org.bukkit.util.BoundingBox;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;

class GroundHoverMountsTest {
    @Test
    void collisionTopUsesTheCarpetSurfaceAboveTheFullBlock() {
        var surface = List.of(new BoundingBox(0, 0, 0, 1, 1, 1),
                new BoundingBox(0, 1, 0, 1, 1.0625, 1));
        assertEquals(1.0625, GroundHoverMounts.supportTop(surface, .5, .5, 0, 2, 0));
    }

    @Test
    void detectsFenceHeightOnlyWhereTheFenceCollides() {
        var post = List.of(new BoundingBox(.375, 0, .375, .625, 1.5, .625));
        assertEquals(1.5, GroundHoverMounts.supportTop(post, .5, .5, 0, 2, 0));
        assertEquals(Double.NEGATIVE_INFINITY, GroundHoverMounts.supportTop(post, .25, .5, 0, 2, 0));
        assertEquals(1.5, GroundHoverMounts.supportTop(post, .25, .5, 0, 2, .20));
        assertEquals(Double.NEGATIVE_INFINITY, GroundHoverMounts.supportTop(post, .5, .5, 0, 1, 0));
    }

    @Test
    void detectsAFullTwoBlockStepButExcludesHigherSurfaces() {
        var risers = List.of(new BoundingBox(0, 0, 0, 1, 2, 1),
                new BoundingBox(0, 2, 0, 1, 2.0625, 1));
        assertEquals(2, GroundHoverMounts.supportTop(risers, .5, .5, 0, 2, 0));
    }
}
