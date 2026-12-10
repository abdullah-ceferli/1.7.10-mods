package dev.industrialtechnology.railway;

import dev.industrialtechnology.expansion.ExpansionConfig;
import net.minecraft.util.AxisAlignedBB;

/** Analytic metre-gauge-independent centerlines, sampled by distance rather than entity teleports. */
public final class RailPath {
    public static final int RISING = 3, DESCENDING = 6;
    private static final int[] HEIGHT_CHANGE = {0, 0, 0, 1, 0, 0, -1, -2, -3, -4, -6, -8};
    private static final double RUN = 16;
    private static final double STEEP_LANDING = .5;
    public final double x, y, z;
    public final int facing, shape, branch;
    public final double length;
    public final AxisAlignedBB visualBounds;
    private final double sinFacing, cosFacing;
    private final int rise;
    private final double landing, slopeRun, slopeLength;

    public RailPath(double x, double y, double z, int facing, int shape, int branch) {
        this.x = x;
        this.y = y;
        this.z = z;
        this.facing = Math.floorMod(facing, 4);
        this.shape = shape;
        this.branch = branch;
        rise = elevationChange(shape);
        // Keep the rail above the placement block until it clears that block's outer edge.
        landing = rise < -1 ? STEEP_LANDING : 0;
        slopeRun = RUN - landing * 2;
        slopeLength = Math.hypot(slopeRun, rise);
        length = curve() ? Math.PI * 8 : slopeLength + landing * 2;
        double rotation = this.facing * Math.PI / 2;
        sinFacing = Math.sin(rotation);
        cosFacing = Math.cos(rotation);
        double[] end = point(length);
        // Cardinal quarter curves and straight grades stay within the bounds of their endpoints.
        visualBounds = AxisAlignedBB.getBoundingBox(Math.min(x, end[0]) - 1.6, Math.min(y, end[1]) - .5,
            Math.min(z, end[2]) - 1.6, Math.max(x, end[0]) + 1.6, Math.max(y, end[1]) + .5, Math.max(z, end[2]) + 1.6);
    }

    public boolean curve() {
        return shape == 1 || shape == 2 || shape == 4 && branch == 1;
    }

    public double[] point(double s) {
        double[] point = new double[3];
        sample(s, point);
        return point;
    }

    private void sample(double s, double[] point) {
        double distance = Math.max(0, Math.min(length, s));
        double u, v, height = y;
        if (curve()) {
            double angle = distance / length * Math.PI / 2;
            u = 16 * Math.sin(angle);
            v = (shape == 1 ? -1 : 1) * 16 * (1 - Math.cos(angle));
        } else {
            double onSlope = Math.max(0, Math.min(slopeLength, distance - landing));
            double offSlope = distance - onSlope;
            u = Math.min(RUN, offSlope + slopeRun * (onSlope / slopeLength));
            v = 0;
            height += rise * (onSlope / slopeLength);
        }
        point[0] = x + u * cosFacing - v * sinFacing;
        point[1] = height;
        point[2] = z + u * sinFacing + v * cosFacing;
    }

    public double yaw(double s) {
        double[] point = new double[3];
        sample(Math.max(0, s - .02), point);
        double fromX = point[0];
        double fromZ = point[2];
        sample(Math.min(length, s + .02), point);
        return Math.toDegrees(Math.atan2(-(point[0] - fromX), point[2] - fromZ));
    }

    public static int trackKinds() {
        return HEIGHT_CHANGE.length;
    }

    public static int elevationChange(int shape) {
        return shape >= 0 && shape < HEIGHT_CHANGE.length ? HEIGHT_CHANGE[shape] : 0;
    }

    public double grade(double distance) {
        return landing == 0 || distance >= landing && distance < length - landing ? rise / slopeRun : 0;
    }

    public double grade() { return rise / RUN; }

    public double speedLimit() {
        if (curve()) return .45;
        return rise == 0 ? ExpansionConfig.speed : Math.max(.30, .55 - .04 * (Math.abs(rise) - 1));
    }

    public double nearest(double px, double py, double pz) {
        double low = 0, high = length;
        double[] point = new double[3];
        for (int i = 0; i < 28; i++) {
            double a = low + (high - low) / 3;
            double b = high - (high - low) / 3;
            sample(a, point);
            double distanceToA = distance(point, px, py, pz);
            sample(b, point);
            if (distanceToA < distance(point, px, py, pz)) high = b;
            else low = a;
        }
        return (low + high) / 2;
    }

    public static double distance(double[] p, double x, double y, double z) {
        double dx = p[0] - x, dy = p[1] - y, dz = p[2] - z;
        return dx * dx + dy * dy + dz * dz;
    }
}
