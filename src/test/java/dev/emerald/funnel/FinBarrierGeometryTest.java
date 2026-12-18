package dev.emerald.funnel;
import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;
class FinBarrierGeometryTest {
  @Test void eachDeployedFunnelCoincidesWithOneTetrahedronVertex() {
    assertEquals(4, FinBarrierGeometry.VERTICES.size());
    assertEquals(4, FinBarrierGeometry.FACES.size());
    for (int i = 0; i < 4; i++) {
      assertEquals(FinBarrierGeometry.VERTICES.get(i), FinBarrierGeometry.pose(i, 1));
      assertNotEquals(FinBarrierGeometry.VERTICES.get(i), FinBarrierGeometry.pose(i, 0));
      int vertex = i;
      assertEquals(3, FinBarrierGeometry.FACES.stream()
          .filter(face -> face.first() == vertex || face.second() == vertex || face.third() == vertex)
          .count());
    }
  }
  @Test void beamEntriesCrossEachOfTheFourVisibleFaces() {
    var center = new org.joml.Vector3d(0, .85, 0);
    for (var face : FinBarrierGeometry.FACES) {
      var target = FinBarrierGeometry.VERTICES.get(face.first()).vector()
          .add(FinBarrierGeometry.VERTICES.get(face.second()).vector())
          .add(FinBarrierGeometry.VERTICES.get(face.third()).vector()).div(3);
      var from = new org.joml.Vector3d(target).mul(2).sub(center);
      assertEquals(.5, FinBarrierGeometry.entryT(from.x, from.y, from.z,
          center.x, center.y, center.z), 1e-8);
    }
    assertEquals(Double.POSITIVE_INFINITY, FinBarrierGeometry.entryT(-3, 3, 2, 3, 3, 2));
    assertEquals(Double.POSITIVE_INFINITY, FinBarrierGeometry.entryT(Double.NaN, 1, 0, 0, 1, 0));
  }
  @Test void openingMovesOnlyIndependentArmTipsNotWholeFunnelYaw(){
    double scale=1.45;
    for(double progress : new double[]{0.0,0.25,0.5,0.75,1.0}) {
      var u=FinBarrierGeometry.armPose(true,progress,6.0,scale);
      var l=FinBarrierGeometry.armPose(false,progress,6.0,scale);
      assertEquals(-u.angleDegrees(),l.angleDegrees(),1e-9);
      if(progress==0) {
        assertEquals(0,u.angleDegrees(),1e-9);
        assertEquals(0,u.shiftX(),1e-9);
        assertEquals(0,u.shiftY(),1e-9);
      }
      for(boolean upper : new boolean[]{true,false}){
        var pose=FinBarrierGeometry.armPose(upper,progress,6.0,scale);
        double a=Math.toRadians(pose.angleDegrees());
        double px=(13.83-8.0)/16.0;
        double py=((upper?9.65:6.40)-8.0)/16.0;
        // Articulation must keep the rear hinge at the original position.
        double hingeX=pose.shiftX()+scale*(Math.cos(a)*px-Math.sin(a)*py);
        double hingeY=pose.shiftY()+scale*(Math.sin(a)*px+Math.cos(a)*py);
        assertEquals(scale*px,hingeX,1e-9);
        assertEquals(scale*py,hingeY,1e-9);
      }
    }
    var upper=FinBarrierGeometry.armPose(true,1.0,6.0,scale);
    var lower=FinBarrierGeometry.armPose(false,1.0,6.0,scale);
    // Regression for the corrected sign after the in-game screenshot:
    // positive setting rotates upper +Z and lower -Z (opposite v0.7.18).
    double noseX=(1.4-8)/16.0;
    double uc= Math.cos(Math.toRadians(upper.angleDegrees()));
    double us= Math.sin(Math.toRadians(upper.angleDegrees()));
    double lc= Math.cos(Math.toRadians(lower.angleDegrees()));
    double ls= Math.sin(Math.toRadians(lower.angleDegrees()));
    double upperNoseY=upper.shiftY()+scale*(us*noseX+uc*((9.8-8)/16.0));
    double lowerNoseY=lower.shiftY()+scale*(ls*noseX+lc*((6.35-8)/16.0));
    assertEquals(6.0, upper.angleDegrees(), 1e-9);
    assertEquals(-6.0, lower.angleDegrees(), 1e-9);
    assertTrue(upperNoseY<scale*((9.8-8)/16.0)-0.10);
    assertTrue(lowerNoseY>scale*((6.35-8)/16.0)+0.10);
    var reversedUpper=FinBarrierGeometry.armPose(true,1.0,-6.0,scale);
    var reversedLower=FinBarrierGeometry.armPose(false,1.0,-6.0,scale);
    assertEquals(-6.0, reversedUpper.angleDegrees(), 1e-9);
    assertEquals(6.0, reversedLower.angleDegrees(), 1e-9);
    assertEquals(0.0, FinBarrierGeometry.armPose(true,1.0,0.0,scale).angleDegrees(), 1e-9);
    assertEquals(15.0, FinBarrierGeometry.armPose(true,1.0,15.0,scale).angleDegrees(), 1e-9);
    assertEquals(-15.0, FinBarrierGeometry.armPose(true,1.0,-15.0,scale).angleDegrees(), 1e-9);
    assertThrows(IllegalArgumentException.class,
        () -> FinBarrierGeometry.armPose(true,1.0,15.01,scale));
    assertThrows(IllegalArgumentException.class,
        () -> FinBarrierGeometry.armPose(true,1.0,-15.01,scale));
    assertThrows(IllegalArgumentException.class,
        () -> FinBarrierGeometry.armPose(true,1.0,Double.NaN,scale));
  }
  @Test void intercepts(){assertTrue(Double.isFinite(FinBarrierGeometry.entryT(0,5,0,0,1.5,0)));
     assertTrue(Double.isFinite(FinBarrierGeometry.entryT(-5,1.5,0,0,1.5,0)));
     assertTrue(Double.isFinite(FinBarrierGeometry.entryT(0,1.5,4,0,1.5,0)));
     assertEquals(Double.POSITIVE_INFINITY,FinBarrierGeometry.entryT(0,1.5,0,0,1.5,4));}

  @Test void deployedTipsLandOnBarrierEdges() {
    int[][] targets={{2,3},{0,2},{1,3},{0,1}};
    for(float yaw:new float[]{0,90,232}) for(int v=0;v<4;v++){
      var frame=FinBarrierGeometry.edgeFrame(v,yaw);
      for(int i=0;i<2;i++){
        var arm=FinBarrierGeometry.edgeArm(i==0,1,6,1.45,frame);
        var tip=new org.joml.Vector3f(i==0?1.17f:1.6f,i==0?9.8f:6.375f,8.1f)
            .sub(8,8,8).mul(1.45f/16).rotateZ((float)Math.toRadians(arm.angleDegrees()));
        frame.rotation().transform(tip).add(FinBarrierGeometry.emitterOffset(frame.rotation(),1.45f,arm));
        var edge=FinBarrierGeometry.VERTICES.get(targets[v][i]).vector()
            .sub(FinBarrierGeometry.VERTICES.get(v).vector()).rotateY(-Math.toRadians(yaw)).normalize();
        assertEquals(1,tip.normalize().dot(new org.joml.Vector3f(edge)),1e-6);
      }
    }
  }
}
