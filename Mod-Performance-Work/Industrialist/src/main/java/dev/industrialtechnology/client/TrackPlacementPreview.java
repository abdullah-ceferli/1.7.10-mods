package dev.industrialtechnology.client;

import cpw.mods.fml.common.eventhandler.SubscribeEvent;
import dev.industrialtechnology.railway.ItemTrack;
import dev.industrialtechnology.railway.RailPath;
import dev.industrialtechnology.railway.TrackPlacement;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.Tessellator;
import net.minecraft.entity.Entity;
import net.minecraft.item.ItemStack;
import net.minecraft.util.MovingObjectPosition;
import net.minecraft.world.World;
import net.minecraftforge.client.event.RenderWorldLastEvent;
import org.lwjgl.opengl.GL11;

public final class TrackPlacementPreview {
    private World world;
    private TrackPlacement placement;
    private int kind, side;
    private long checkedAt;
    private double[][][] outline;
    private boolean ready;

    @SubscribeEvent
    public void render(RenderWorldLastEvent event) {
        Minecraft mc = Minecraft.getMinecraft();
        Entity camera = mc.renderViewEntity;
        ItemStack stack = mc.thePlayer == null ? null : mc.thePlayer.getHeldItem();
        MovingObjectPosition hit = mc.objectMouseOver;
        if (mc.theWorld == null || camera == null || mc.currentScreen != null || stack == null
                || !(stack.getItem() instanceof ItemTrack) || hit == null
                || hit.typeOfHit != MovingObjectPosition.MovingObjectType.BLOCK) {
            world = null;
            placement = null;
            outline = null;
            return;
        }
        int trackKind = ((ItemTrack) stack.getItem()).kind;
        int facing = TrackPlacement.facing(mc.thePlayer);
        long tick = mc.theWorld.getTotalWorldTime();
        boolean moved = world != mc.theWorld || placement == null || kind != trackKind || placement.facing != facing
            || placement.x != hit.blockX || placement.y != hit.blockY + 1 || placement.z != hit.blockZ;
        if (moved) {
            world = mc.theWorld;
            kind = trackKind;
            placement = new TrackPlacement(hit.blockX, hit.blockY, hit.blockZ, facing, kind);
            outline = new double[placement.branches()][][];
            for (int i = 0; i < outline.length; i++) outline[i] = outline(placement.path(i));
        }
        if (moved || side != hit.sideHit || checkedAt != tick) {
            side = hit.sideHit;
            checkedAt = tick;
            ready = placement.check(mc.thePlayer, world, stack, side) == TrackPlacement.Result.READY;
        }

        float partial = event.partialTicks;
        double x = camera.lastTickPosX + (camera.posX - camera.lastTickPosX) * partial;
        double y = camera.lastTickPosY + (camera.posY - camera.lastTickPosY) * partial;
        double z = camera.lastTickPosZ + (camera.posZ - camera.lastTickPosZ) * partial;
        GL11.glPushAttrib(GL11.GL_ENABLE_BIT | GL11.GL_COLOR_BUFFER_BIT | GL11.GL_DEPTH_BUFFER_BIT
            | GL11.GL_CURRENT_BIT | GL11.GL_LINE_BIT);
        GL11.glPushMatrix();
        try {
            GL11.glTranslated(-x, -y, -z);
            GL11.glDisable(GL11.GL_TEXTURE_2D);
            GL11.glDisable(GL11.GL_LIGHTING);
            GL11.glEnable(GL11.GL_BLEND);
            GL11.glBlendFunc(GL11.GL_SRC_ALPHA, GL11.GL_ONE_MINUS_SRC_ALPHA);
            if (!ready) GL11.glDisable(GL11.GL_DEPTH_TEST);
            GL11.glDepthMask(false);
            GL11.glLineWidth(3);

            Tessellator draw = Tessellator.instance;
            draw.startDrawing(GL11.GL_LINES);
            draw.setColorRGBA(ready ? 58 : 255, ready ? 255 : 79, ready ? 105 : 72, 235);
            for (double[][] route : outline) {
                for (int i = 1; i < route.length; i++) {
                    line(draw, route[i - 1], -1.24, route[i], -1.24);
                    line(draw, route[i - 1], 1.24, route[i], 1.24);
                }
                for (int i = 0; i < route.length; i += 2) line(draw, route[i], -1.24, route[i], 1.24);
                double[] end = route[route.length - 1];
                line(draw, end, -1.24, end, 1.24);
            }
            draw.draw();
        } finally {
            GL11.glPopMatrix();
            GL11.glPopAttrib();
        }
    }

    private static double[][] outline(RailPath path) {
        int steps = (int) Math.ceil(path.length * 2);
        double[][] points = new double[steps + 1][];
        for (int i = 0; i <= steps; i++) {
            double distance = path.length * i / steps;
            double[] point = path.point(distance);
            double yaw = Math.toRadians(path.yaw(distance));
            points[i] = new double[] { point[0], point[1] + .18, point[2], Math.cos(yaw), Math.sin(yaw) };
        }
        return points;
    }

    private static void line(Tessellator draw, double[] from, double fromSide, double[] to, double toSide) {
        draw.addVertex(from[0] + from[3] * fromSide, from[1], from[2] + from[4] * fromSide);
        draw.addVertex(to[0] + to[3] * toSide, to[1], to[2] + to[4] * toSide);
    }
}
