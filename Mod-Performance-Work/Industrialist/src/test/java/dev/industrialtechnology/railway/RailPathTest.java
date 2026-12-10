package dev.industrialtechnology.railway;
import org.junit.Test;import static org.junit.Assert.*;
public class RailPathTest {
 @Test public void straightExactlySixteenMetres(){RailPath p=new RailPath(0,0,0,0,0,0);assertArrayEquals(new double[]{16,0,0},p.point(16),1e-8);}
 @Test public void quarterCurveIsArcLengthParameterized(){RailPath p=new RailPath(0,0,0,0,2,0);assertEquals(8*Math.PI,p.length,1e-8);assertArrayEquals(new double[]{16,0,16},p.point(p.length),1e-8);double sum=0;double[] prev=p.point(0);for(double s=.01;s<p.length;s+=.01){double[] a=p.point(s);sum+=Math.sqrt(RailPath.distance(a,prev[0],prev[1],prev[2]));prev=a;}assertEquals(p.length,sum,.02);}
 @Test public void leftRightMirror(){RailPath a=new RailPath(0,0,0,0,1,0),b=new RailPath(0,0,0,0,2,0);assertEquals(-a.point(a.length)[2],b.point(b.length)[2],0);}
 @Test public void slopeRisesOneMetreOverSixteen(){RailPath p=new RailPath(0,0,0,1,3,0);assertArrayEquals(new double[]{0,1,16},p.point(p.length),1e-8);assertEquals(.0625,p.grade(),0);}
 @Test public void descendingTrackLowersOneMetreInEveryOrientation() {
  int[][] horizontal = {{16,0},{0,16},{-16,0},{0,-16}};
  for (int facing = 0; facing < horizontal.length; facing++) {
   RailPath path = new RailPath(8.5, 72.125, 10.5, facing, RailPath.DESCENDING, 0);
   assertEquals(Math.sqrt(257), path.length, 1e-8);
   assertArrayEquals(new double[] {8.5 + horizontal[facing][0], 71.125, 10.5 + horizontal[facing][1]},
    path.point(path.length), 1e-8);
   assertEquals(-.0625, path.grade(), 0);
   assertEquals(.55, path.speedLimit(), 0);
  }
 }
 @Test public void steepTracksKeepTheirPlacementLandingsAndMeetTheLowerLevel() {
  int[] drops = {2, 3, 4, 6, 8};
  for (int index=0; index<drops.length; index++) {
   int drop = drops[index];
   for (int facing=0; facing<4; facing++) {
    RailPath path = new RailPath(0, 80.125, 0, facing, RailPath.DESCENDING+1+index, 0);
    assertEquals(80.125, path.point(.5)[1], 1e-8);
    assertEquals(80.125-drop, path.point(path.length-.5)[1], 1e-8);
    assertEquals(80.125-drop, path.point(path.length)[1], 1e-8);
    assertEquals(16, Math.hypot(path.point(path.length)[0],path.point(path.length)[2]),1e-8);
    assertEquals(0, path.grade(.25), 0);
    assertEquals(-drop/15.0, path.grade(path.length/2), 0);
    assertEquals(0, path.grade(path.length-.25), 0);
   }
  }
 }
 @Test public void fullBrakesStopAndHoldATrainOnTheEightMetreDescent() {
  RailPath path = new RailPath(0, 80.125, 0, 0, RailPath.trackKinds()-1, 0);
  double grade = path.grade(path.length/2);
  double speed = .2;
  for (int i=0; i<120; i++) {
   TrainPhysics.Step step = TrainPhysics.tick(speed, 165000, 400000, 1, 1, grade, path.speedLimit(), true);
   assertTrue(step.speed <= speed);
   assertEquals(0, step.force, 0);
   speed = step.speed;
  }
  assertEquals(0, speed, 0);
 }
 @Test public void tangentTurnsNinetyDegreesContinuously(){RailPath p=new RailPath(0,0,0,0,2,0);assertEquals(90,p.yaw(p.length)-p.yaw(0),.1);}
 @Test public void nearestPointMatchesCurve(){RailPath p=new RailPath(20,10,-5,3,2,0);double[] a=p.point(12.345);assertEquals(12.345,p.nearest(a[0],a[1],a[2]),.001);}
 @Test public void switchBranchesShareStartAndSeparateEnds(){RailPath a=new RailPath(0,0,0,2,4,0),b=new RailPath(0,0,0,2,4,1);assertArrayEquals(a.point(0),b.point(0),0);assertTrue(RailPath.distance(a.point(a.length),b.point(b.length)[0],0,b.point(b.length)[2])>200);}
 @Test public void trackCacheRefreshesWhenGeometryChanges() {
  TileTrack tile = new TileTrack();
  tile.shape = 4;
  RailPath through = tile.path(0);
  RailPath diverging = tile.path(1);
  assertSame(through, tile.path(0));
  assertSame(diverging, tile.path(1));
  assertNotSame(through, diverging);
  tile.xCoord = 12;
  tile.facing = 2;
  RailPath moved = tile.path(0);
  assertNotSame(through, moved);
  assertEquals(12.5, moved.x, 0);
  assertEquals(2, moved.facing);
  tile.shape = 3;
  assertEquals(.0625, tile.path(0).grade(), 0);
 }
}
