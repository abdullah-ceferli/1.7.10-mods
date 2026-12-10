package dev.industrialtechnology.client;

import dev.industrialtechnology.railway.EntityRollingStock;
import dev.industrialtechnology.railway.StockType;
import dev.industrialtechnology.railway.TrackWorld;
import net.minecraft.client.renderer.entity.Render;
import net.minecraft.entity.Entity;
import net.minecraft.util.MathHelper;
import net.minecraft.util.ResourceLocation;
import org.lwjgl.opengl.GL11;
import org.lwjgl.opengl.GL12;

public final class RollingStockRenderer extends Render {
    public RollingStockRenderer() {
        shadowSize = 1.5f;
    }

    @Override
    protected ResourceLocation getEntityTexture(Entity entity) {
        return RailMesh.MATERIALS;
    }

    @Override
    public void doRender(Entity raw, double x, double y, double z, float yaw, float partial) {
        EntityRollingStock train = (EntityRollingStock) raw;
        double pitch = interpolate(train.prevRotationPitch, train.rotationPitch, partial);
        double travel = interpolate(train.previousTravel, train.travel, partial);
        RailPose pose = new RailPose(train, yaw, pitch, partial);

        GL11.glPushAttrib(GL11.GL_ENABLE_BIT | GL11.GL_CURRENT_BIT | GL11.GL_TEXTURE_BIT);
        GL11.glPushMatrix();
        try {
            GL11.glColor4f(1, 1, 1, 1);
            GL11.glEnable(GL12.GL_RESCALE_NORMAL);
            GL11.glDisable(GL11.GL_CULL_FACE);
            GL11.glTranslated(x, y, z);

            if (train.legacyLayout() && train.stock == StockType.STEAM) {
                drawUpstreamModel(train.model().id, train, pose, travel, 5.8, 1.2, partial);
                drawUpstreamModel("a5_tender", train, pose, travel, -6.5, 1.15, partial);
            } else {
                drawUpstreamModel(train.model().id, train, pose, travel, 0, train.length() / train.model().length, partial);
            }
        } finally {
            GL11.glPopMatrix();
            GL11.glPopAttrib();
        }
    }

    private static void drawUpstreamModel(String name, EntityRollingStock train, RailPose pose, double travel,
                                          double offset, double scale, float partial) {
        ImportedRailMesh model = ImportedRailMesh.get(name);
        drawUpstreamParts(model, train, pose, travel, offset, scale, partial, false);
        GL11.glPushAttrib(GL11.GL_COLOR_BUFFER_BIT | GL11.GL_DEPTH_BUFFER_BIT);
        GL11.glEnable(GL11.GL_BLEND);
        GL11.glBlendFunc(GL11.GL_SRC_ALPHA, GL11.GL_ONE_MINUS_SRC_ALPHA);
        GL11.glDepthMask(false);
        drawUpstreamParts(model, train, pose, travel, offset, scale, partial, true);
        GL11.glPopAttrib();
    }

    private static void drawUpstreamParts(ImportedRailMesh model, EntityRollingStock train, RailPose pose,
                                          double travel, double offset, double scale, float partial, boolean glass) {
        double angle = model.driverRadius == 0 ? 0 : Math.toRadians(wheelAngle(travel, model.driverRadius));
        double throttle = interpolate(train.previousThrottle, train.throttle, partial);
        double brake = interpolate(train.previousBrake, train.brake, partial);
        double door = interpolate(train.previousDoor, train.door, partial);
        String livery = train.livery();
        for (ImportedRailMesh.Part part : model.parts) {
            if (glass && !part.hasGlass) continue;
            GL11.glPushMatrix();
            if (part.bogie != 0) pose.applyPoint(offset + part.bogie * scale, false);
            else pose.applyBody(offset, train.bogieSpacing(), false);
            GL11.glScaled(1, 1, scale);
            switch (part.kind) {
                case ImportedRailMesh.Part.WHEEL:
                    GL11.glTranslated(0, part.y, part.z);
                    GL11.glRotated(wheelAngle(travel, part.radius), 1, 0, 0);
                    break;
                case ImportedRailMesh.Part.ROD:
                    // Follow the model's crank offset, using the measured driver circumference.
                    GL11.glTranslated(0, -Math.sin(angle) * part.radius, (Math.cos(angle) - 1) * part.radius);
                    break;
                case ImportedRailMesh.Part.PISTON:
                    GL11.glTranslated(0, 0, (Math.cos(angle) - 1) * part.radius);
                    break;
                case ImportedRailMesh.Part.THROTTLE:
                    rotateControl(part, throttle, false);
                    break;
                case ImportedRailMesh.Part.BRAKE:
                    rotateControl(part, brake, false);
                    break;
                case ImportedRailMesh.Part.PUMP:
                    rotateControl(part, Math.sin(angle * 1.3) * throttle, false);
                    break;
                case ImportedRailMesh.Part.DOOR:
                    rotateControl(part, door, true);
                    break;
                case ImportedRailMesh.Part.SLIDE_DOOR:
                    GL11.glTranslated(part.x, part.y, part.z + part.radius * door);
                    break;
                case ImportedRailMesh.Part.REVERSER:
                    rotateControl(part, Math.min(1, train.speed * 4 + throttle), false);
                    break;
                case ImportedRailMesh.Part.LIGHT:
                    GL11.glPushAttrib(GL11.GL_ENABLE_BIT);
                    if (train.lights) GL11.glDisable(GL11.GL_LIGHTING);
                    part.draw(glass, livery);
                    GL11.glPopAttrib();
                    GL11.glPopMatrix();
                    continue;
                default:
                    break;
            }
            part.draw(glass, livery);
            GL11.glPopMatrix();
        }
    }

    private static void rotateControl(ImportedRailMesh.Part part, double fraction, boolean vertical) {
        GL11.glTranslated(part.x, part.y, part.z);
        GL11.glRotated(part.radius * fraction, vertical ? 0 : 1, vertical ? 1 : 0, 0);
    }

    private static double wheelAngle(double travel, double radius) {
        if (radius <= 0) return 0;
        double circumference = 2 * Math.PI * radius;
        return (travel % circumference) * 360 / circumference;
    }

    private static double interpolate(double previous, double current, float partial) {
        return previous + (current - previous) * partial;
    }

    private static final class RailPose {
        private final EntityRollingStock train;
        private final TrackWorld.Cursor cursor;
        private final double x, y, z, yaw, pitch;

        RailPose(EntityRollingStock train, double yaw, double pitch, float partial) {
            this.train = train;
            this.yaw = yaw;
            this.pitch = pitch;
            x = interpolate(train.lastTickPosX, train.posX, partial);
            y = interpolate(train.lastTickPosY, train.posY, partial);
            z = interpolate(train.lastTickPosZ, train.posZ, partial);
            cursor = TrackWorld.nearest(train.worldObj, x, y, z, 2);
            if (cursor != null && Math.abs(MathHelper.wrapAngleTo180_double(cursor.yaw(train.worldObj) - yaw)) > 90) {
                cursor.direction = -cursor.direction;
            }
        }

        void applyBody(double offset, double half, boolean reverse) {
            if (cursor != null) {
                TrackWorld.Cursor a = cursor.copy(), b = cursor.copy();
                if (a.move(train.worldObj, offset - half) && b.move(train.worldObj, offset + half)) {
                    double[] p = a.point(train.worldObj), q = b.point(train.worldObj);
                    GL11.glTranslated((p[0] + q[0]) / 2 - x, (p[1] + q[1]) / 2 - y, (p[2] + q[2]) / 2 - z);
                    double dx = q[0] - p[0], dy = q[1] - p[1], dz = q[2] - p[2];
                    rotate(Math.toDegrees(Math.atan2(-dx, dz)), -Math.toDegrees(Math.atan2(dy, Math.hypot(dx, dz))), reverse);
                    return;
                }
            }
            applyPoint(offset, reverse);
        }

        void applyPoint(double offset, boolean reverse) {
            if (cursor != null) {
                TrackWorld.Cursor point = cursor.copy();
                if (point.move(train.worldObj, offset)) {
                    double[] p = point.point(train.worldObj);
                    GL11.glTranslated(p[0] - x, p[1] - y, p[2] - z);
                    rotate(point.yaw(train.worldObj), -Math.toDegrees(Math.atan(point.path(train.worldObj).grade(point.s) * point.direction)), reverse);
                    return;
                }
            }
            double angle = Math.toRadians(yaw);
            GL11.glTranslated(-Math.sin(angle) * offset, -Math.sin(Math.toRadians(pitch)) * offset, Math.cos(angle) * offset);
            rotate(yaw, pitch, reverse);
        }

        private static void rotate(double yaw, double pitch, boolean reverse) {
            GL11.glRotated(-yaw + (reverse ? 180 : 0), 0, 1, 0);
            GL11.glRotated(reverse ? -pitch : pitch, 1, 0, 0);
        }
    }
}
