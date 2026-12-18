package dev.emerald.funnel;
import java.util.List;
import org.joml.Matrix3f;
import org.joml.Quaternionf;
import org.joml.Vector3d;
import org.joml.Vector3f;

/** Player-relative vertices, animated emitters and entry tests for the fin barrier. */
public final class FinBarrierGeometry {
    private FinBarrierGeometry() {}

    public record Point(double right, double up, double forward) {
        Vector3d vector() { return new Vector3d(right, up, forward); }
    }

    public record Face(int first, int second, int third) {}
    public static final List<Point> VERTICES = List.of(
            new Point(0, 3.65, 0),
            new Point(0, -.10, 2.55),
            new Point(-2.20, -.10, -1.28),
            new Point(2.20, -.10, -1.28));
    public static final List<Face> FACES = List.of(
            new Face(1, 2, 3), new Face(0, 3, 2),
            new Face(0, 1, 3), new Face(0, 2, 1));

    public static Point pose(int index, double progress) {
        Point end = VERTICES.get(index);
        double p = ease(progress);
        if (p == 1) return end;
        double side = index % 2 == 0 ? -.55 : .55;
        return new Point(mix(side, end.right(), p), mix(1.62, end.up(), p),
                mix(-.72 - (index / 2) * .12, end.forward(), p));
    }

    public static Quaternionf emitterRotation(int vertex, float deploymentYaw) {
        Point point = VERTICES.get(vertex);
        double yaw = Math.toRadians(deploymentYaw);
        float cos = (float) Math.cos(yaw), sin = (float) Math.sin(yaw);
        // Local -X points from the emitter toward the barrier interior.
        var x = new Vector3f((float) (cos * point.right() - sin * point.forward()),
                (float) (point.up() - 1.15), (float) (sin * point.right() + cos * point.forward())).normalize();
        Vector3f z = vertex == 0
                ? new Vector3f(-sin, 0, cos)
                : x.cross(0, 1, 0, new Vector3f()).normalize();
        Vector3f y = z.cross(x, new Vector3f()).normalize();
        return new Matrix3f().setColumn(0, x).setColumn(1, y).setColumn(2, z)
                .getNormalizedRotation(new Quaternionf());
    }

    // Two rails per corner, covering every edge of the tetrahedron.
    private static final int[][] EDGES = {{2,3},{0,2},{1,3},{0,1}};
    public record EdgeFrame(Quaternionf rotation, double halfAngle) {}

    public static EdgeFrame edgeFrame(int vertex, float yaw) {
        var origin = VERTICES.get(vertex).vector();
        var a = VERTICES.get(EDGES[vertex][0]).vector().sub(origin).normalize();
        var b = VERTICES.get(EDGES[vertex][1]).vector().sub(origin).normalize();
        // -X bisects the edges; +Y points toward the upper rail.
        var x = new Vector3f(a).add(new Vector3f(b)).normalize().negate();
        var y = new Vector3f(a).sub(new Vector3f(b)).normalize();
        var z = x.cross(y, new Vector3f()).normalize();
        var rotation = new Matrix3f().setColumn(0,x).setColumn(1,y).setColumn(2,z)
                .getNormalizedRotation(new Quaternionf()).rotateLocalY((float)-Math.toRadians(yaw));
        return new EdgeFrame(rotation, a.angle(b) / 2);
    }

    public static ArmPose edgeArm(boolean upper, double progress, double trim, double scale, EdgeFrame frame) {
        // Solve perpendicular tip distance to the edge for the actual asymmetric hinges.
        double half = frame.halfAngle();
        double reach = upper ? 12.66 : 12.23;
        double lateral = upper ? .15 : .025;
        double gap = upper ? 1.71 : 1.54;
        double correction = Math.asin((gap*Math.cos(half) - .45*Math.sin(half)) / Math.hypot(reach,lateral));
        double spread = Math.toDegrees(half - correction - Math.atan2(lateral,reach));
        return pivot(upper, (upper ? -1 : 1) * (spread + trim - FinTipAngleSetting.DEFAULT)
                * ease(progress), scale);
    }

    // Center of a solid cuboid in the hinge model, in Blockbench coordinates.
    static final Point CONTACT_IN_MODEL = new Point(14.28, 7.94, 8.1);

    /** Put the solid hinge on the barrier vertex, then articulate each arm around it. */
    public static Vector3f emitterOffset(Quaternionf rotation, float scale, ArmPose arm) {
        return rotation.transform(new Vector3f(
                (float) ((8 - CONTACT_IN_MODEL.right()) * scale / 16 + arm.shiftX()),
                (float) ((8 - CONTACT_IN_MODEL.up()) * scale / 16 + arm.shiftY()),
                (float) ((8 - CONTACT_IN_MODEL.forward()) * scale / 16)));
    }

    /**
     * Open just the tips of the upper/lower fin about their rear hinge,
     * leaving the U-shaped base fixed. Local model units are 1/16 block;
     * the ItemDisplay pivot is at [8,8,8], so move the rotated model back
     * to its original hinge position after applying entity model scale.
     *
     * User-validated display direction: positive configuration angles use
     * positive local-Z for the upper arm and negative local-Z for the lower.
     * Negative configuration angles reverse both arms. The hinge stays fixed.
     */
    public record ArmPose(double angleDegrees, double shiftX, double shiftY) {}

    public static ArmPose armPose(boolean upper, double progress,
                                  double maxDegrees, double displayScale) {
        if (!Double.isFinite(progress) || !Double.isFinite(maxDegrees)
                || maxDegrees < -15 || maxDegrees > 15
                || !Double.isFinite(displayScale) || displayScale <= 0)
            throw new IllegalArgumentException("Invalid barrier arm pose");
        double degrees = (upper ? 1.0 : -1.0) * maxDegrees * ease(progress);
        return pivot(upper, degrees, displayScale);
    }

    private static ArmPose pivot(boolean upper, double degrees, double displayScale) {
        double radians = Math.toRadians(degrees);
        double pivotX = (13.83 - 8.0) / 16.0;
        double pivotY = ((upper ? 9.65 : 6.40) - 8.0) / 16.0;
        double c = Math.cos(radians), s = Math.sin(radians);
        return new ArmPose(degrees,
                displayScale * (pivotX - (c * pivotX - s * pivotY)),
                displayScale * (pivotY - (s * pivotX + c * pivotY)));
    }
    public static double approach(double progress,boolean opening,int ticks){
        if(!Double.isFinite(progress)||ticks<1)throw new IllegalArgumentException("Invalid barrier state");
        return Math.max(0,Math.min(1,progress+(opening?1:-1)/(double)ticks));
    }
    private static double ease(double x){
        x=Math.max(0,Math.min(1,x));return x*x*(3-2*x);
    }
    private static double mix(double a,double b,double t){return a+(b-a)*t;}
    private record Plane(Vector3d normal, double distance) {}

    private static final List<Plane> PLANES = FACES.stream().map(face -> {
        var a = VERTICES.get(face.first()).vector();
        var normal = VERTICES.get(face.second()).vector().sub(a)
                .cross(VERTICES.get(face.third()).vector().sub(a)).normalize();
        // Every face points away from the remaining vertex.
        var opposite = VERTICES.get(6 - face.first() - face.second() - face.third()).vector();
        if (normal.dot(opposite.sub(a)) > 0) normal.negate();
        return new Plane(normal, normal.dot(a));
    }).toList();

    public static double entryT(double fromR, double fromY, double fromF,
                                double toR, double toY, double toF) {
        var from = new Vector3d(fromR, fromY, fromF);
        var to = new Vector3d(toR, toY, toF);
        if (!from.isFinite() || !to.isFinite()) return Double.POSITIVE_INFINITY;
        double enter = 0, exit = 1;
        boolean outside = false;
        for (Plane plane : PLANES) {
            double start = plane.normal().dot(from) - plane.distance();
            double end = plane.normal().dot(to) - plane.distance();
            if (start > 0 && end > 0) return Double.POSITIVE_INFINITY;
            if (start > 0) {
                outside = true;
                enter = Math.max(enter, start / (start - end));
            } else if (end > 0) {
                exit = Math.min(exit, start / (start - end));
            }
            if (enter > exit) return Double.POSITIVE_INFINITY;
        }
        return outside ? enter : Double.POSITIVE_INFINITY;
    }
}
