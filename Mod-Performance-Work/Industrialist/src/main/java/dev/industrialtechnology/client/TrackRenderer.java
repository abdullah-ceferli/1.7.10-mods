package dev.industrialtechnology.client;

import cpw.mods.fml.common.eventhandler.EventPriority;
import cpw.mods.fml.common.eventhandler.SubscribeEvent;
import dev.industrialtechnology.railway.RailPath;
import dev.industrialtechnology.railway.TileTrack;
import dev.industrialtechnology.railway.TrackWorld;
import java.util.ArrayList;
import java.util.Collection;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.OpenGlHelper;
import net.minecraft.client.renderer.RenderHelper;
import net.minecraft.client.renderer.culling.Frustrum;
import net.minecraft.entity.Entity;
import net.minecraft.util.AxisAlignedBB;
import net.minecraftforge.client.event.RenderWorldLastEvent;
import org.lwjgl.opengl.GL11;

/** Renders the visible route independently of the chunk section containing its anchor. */
public final class TrackRenderer {
    private static final Map<Integer, Integer> cache = new HashMap<>();
    private static final double[] RAIL_OFFSETS = {-.7175, .7175};
    private final List<TileTrack> visible = new ArrayList<>();

    public static void clear() {
        for (int list : cache.values()) GL11.glDeleteLists(list, 1);
        cache.clear();
    }

    @SubscribeEvent(priority = EventPriority.HIGH)
    public void render(RenderWorldLastEvent event) {
        Minecraft mc = Minecraft.getMinecraft();
        Entity camera = mc.renderViewEntity;
        if (mc.theWorld == null || camera == null) return;
        Collection<TileTrack> tracks = TrackWorld.loadedTracks(mc.theWorld);
        if (tracks.isEmpty()) return;
        float tick = event.partialTicks;
        double x = camera.lastTickPosX + (camera.posX - camera.lastTickPosX) * tick;
        double y = camera.lastTickPosY + (camera.posY - camera.lastTickPosY) * tick;
        double z = camera.lastTickPosZ + (camera.posZ - camera.lastTickPosZ) * tick;
        Frustrum view = new Frustrum();
        view.setPosition(x, y, z);
        visible.clear();
        for (TileTrack track : tracks) {
            if (track.isInvalid() || !mc.theWorld.getChunkProvider().chunkExists(track.xCoord >> 4, track.zCoord >> 4)) continue;
            if (visible(track.path(0), view, x, y, z, track.getMaxRenderDistanceSquared())
                    || track.shape == 4 && visible(track.path(1), view, x, y, z, track.getMaxRenderDistanceSquared())) {
                visible.add(track);
            }
        }
        if (visible.isEmpty()) return;

        float oldLightX = OpenGlHelper.lastBrightnessX, oldLightY = OpenGlHelper.lastBrightnessY;
        GL11.glPushAttrib(GL11.GL_ALL_ATTRIB_BITS);
        GL11.glPushMatrix();
        try {
            mc.entityRenderer.enableLightmap(tick);
            mc.getTextureManager().bindTexture(RailMesh.MATERIALS);
            RenderHelper.enableStandardItemLighting();
            GL11.glEnable(GL11.GL_TEXTURE_2D);
            GL11.glEnable(GL11.GL_DEPTH_TEST);
            GL11.glDisable(GL11.GL_BLEND);
            GL11.glDisable(GL11.GL_CULL_FACE);
            GL11.glDepthMask(true);
            GL11.glColor4f(1, 1, 1, 1);
            for (TileTrack track : visible) {
                int light = mc.theWorld.getLightBrightnessForSkyBlocks(track.xCoord, track.yCoord, track.zCoord, 0);
                OpenGlHelper.setLightmapTextureCoords(OpenGlHelper.lightmapTexUnit, light & 65535, light >>> 16);
                GL11.glPushMatrix();
                try {
                    GL11.glTranslated(track.xCoord - x, track.yCoord - y, track.zCoord - z);
                    GL11.glCallList(mesh(track));
                    if (track.shape == 4) RailMesh.box(.5, .2, .5, .25, .2, .25, track.switched ? 4 : 9);
                    if (track.station) RailMesh.box(.5, .2, .5, .3, .15, .3, 7);
                } finally {
                    GL11.glPopMatrix();
                }
            }
        } finally {
            OpenGlHelper.setLightmapTextureCoords(OpenGlHelper.lightmapTexUnit, oldLightX, oldLightY);
            mc.entityRenderer.disableLightmap(tick);
            GL11.glPopMatrix();
            GL11.glPopAttrib();
            visible.clear();
        }
    }

    private static boolean visible(RailPath path, Frustrum view, double x, double y, double z, double limit) {
        AxisAlignedBB bounds = path.visualBounds;
        double dx = Math.max(0, Math.max(bounds.minX - x, x - bounds.maxX));
        double dy = Math.max(0, Math.max(bounds.minY - y, y - bounds.maxY));
        double dz = Math.max(0, Math.max(bounds.minZ - z, z - bounds.maxZ));
        return dx * dx + dy * dy + dz * dz <= limit && view.isBoundingBoxInFrustum(bounds);
    }

    private static int mesh(TileTrack track) {
        int key = track.shape + track.facing * RailPath.trackKinds();
        Integer existing = cache.get(key);
        if (existing != null) return existing;
        int displayList = GL11.glGenLists(1);
        GL11.glNewList(displayList, GL11.GL_COMPILE);
        for (int branch = 0; branch < (track.shape == 4 ? 2 : 1); branch++) {
            RailPath path = new RailPath(.5, .125, .5, track.facing, track.shape, branch);
            for (double distance = 0; distance < path.length; distance += .5) {
                double[] point = path.point(distance);
                float pitch = (float) Math.toDegrees(Math.atan(-path.grade(distance)));
                GL11.glPushMatrix();
                GL11.glTranslated(point[0], point[1] - .125, point[2]);
                GL11.glRotated(-path.yaw(distance), 0, 1, 0);
                if (pitch != 0) GL11.glRotatef(pitch, 1, 0, 0);
                RailMesh.box(0, 0, 0, 2.5, .12, .21, 8);
                for (double railX : RAIL_OFFSETS) {
                    RailMesh.box(railX, .12, .25, .065, .12, .55, 2);
                    RailMesh.box(railX, .11, .25, .14, .025, .55, 0);
                }
                GL11.glPopMatrix();
            }
        }
        GL11.glEndList();
        cache.put(key, displayList);
        return displayList;
    }
}

