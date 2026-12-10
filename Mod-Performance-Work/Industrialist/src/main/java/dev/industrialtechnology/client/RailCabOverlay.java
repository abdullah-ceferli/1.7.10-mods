package dev.industrialtechnology.client;

import cpw.mods.fml.common.eventhandler.SubscribeEvent;
import dev.industrialtechnology.railway.EntityRollingStock;
import dev.industrialtechnology.railway.StockType;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.FontRenderer;
import net.minecraft.client.gui.Gui;
import net.minecraft.util.MathHelper;
import net.minecraft.util.ResourceLocation;
import net.minecraftforge.client.event.RenderGameOverlayEvent;
import org.lwjgl.opengl.GL11;

/** The pinned Immersive Railroading dashboard artwork and its 1.7.10 readouts. */
public final class RailCabOverlay {
    private static final ResourceLocation STEAM = image("overlay_steam");
    private static final ResourceLocation DIESEL = image("overlay_diesel");
    private static final ResourceLocation HAND = image("overlay_handcar");
    private static final ResourceLocation BRAKE = image("overlay_independent");
    private static final ResourceLocation FREIGHT = image("overlay_freightcar");
    private static final ResourceLocation FLUID = image("fluid");
    private static final ResourceLocation MARKER = image("indicator");

    @SubscribeEvent
    public void render(RenderGameOverlayEvent.Post event) {
        Minecraft client = Minecraft.getMinecraft();
        if (event.type != RenderGameOverlayEvent.ElementType.ALL || client.currentScreen != null
                || client.gameSettings.hideGUI || client.thePlayer == null
                || !(client.thePlayer.ridingEntity instanceof EntityRollingStock)) return;
        EntityRollingStock train = (EntityRollingStock) client.thePlayer.ridingEntity;
        drawMounted(train, event.resolution.getScaledHeight(), event.partialTicks);
    }

    static void drawMounted(EntityRollingStock train, int height, float partial) {
        float scale = RailHudSettings.scale();
        GL11.glPushMatrix();
        GL11.glTranslatef(10, height - 10 - 85 * scale, 0);
        GL11.glScalef(scale, scale, 1);
        draw(train, 0, 0, partial, RailHudSettings.opacity());
        GL11.glPopMatrix();
    }

    private static void draw(EntityRollingStock train, int x, int y, float partial, float opacity) {
        GL11.glPushAttrib(GL11.GL_CURRENT_BIT | GL11.GL_ENABLE_BIT | GL11.GL_COLOR_BUFFER_BIT | GL11.GL_TEXTURE_BIT);
        try {
            GL11.glEnable(GL11.GL_BLEND);
            GL11.glDisable(GL11.GL_LIGHTING);
            GL11.glBlendFunc(GL11.GL_SRC_ALPHA, GL11.GL_ONE_MINUS_SRC_ALPHA);
            GL11.glColor4f(1, 1, 1, opacity);
            float brake = interpolated(train.previousBrake, train.brake, partial);
            float throttle = interpolated(train.previousThrottle, train.throttle, partial);
            if (train.handCar()) {
                drawTexture(HAND, x, y, 60, 85, 60, 85);
                centered(speedText(train), x + 30, y + 7, 0xFAF2DE, opacity);
                marker(x + 14, y + 74, brake);
                marker(x + 35, y + 74, throttle);
                centered("Brake", x + 18, y + 18, 0xF8F8F8, opacity);
                centered("Pump", x + 42, y + 18, 0xF8F8F8, opacity);
            } else if (train.stock == StockType.STEAM) {
                drawTexture(STEAM, x, y, 105, 85, 105, 85);
                centered(speedText(train), x + 51, y + 7, 0xFAF2DE, opacity);
                fluid(x + 5, y + 75, train.water / 30000F, 0xAA0F0FFF, opacity);
                fluid(x + 25, y + 75, (float) train.pressure(), 0x99DDDDDD, opacity);
                fluid(x + 45, y + 75, (float) ((train.temperature - 20) / 280), 0x99D16C15, opacity);
                marker(x + 61, y + 74, brake);
                marker(x + 81, y + 74, throttle);
                if (train.rail != null) marker(x + 87, y + 74, train.rail.direction > 0 ? 1 : 0);
                readout(train.water / 1000 + " B", "30 B", x + 10, y, opacity);
                readout(Math.round(train.pressure() * 100) + "%", "100%", x + 30, y, opacity);
                readout(Math.round(train.temperature) + " C", "300 C", x + 50, y, opacity);
                readout("Brake", "", x + 68, y, opacity);
                readout("Throttle", "Reverser", x + 89, y, opacity);
            } else if (train.stock.electric()) {
                drawTexture(DIESEL, x, y, 85, 85, 85, 85);
                centered(speedText(train), x + 38, y + 8, 0xFAF2DE, opacity);
                fluid(x + 5, y + 75, train.energy / (float) Math.max(1, train.capacity()), 0xAA79650C, opacity);
                float speedFraction = Math.abs((float) train.speed / (float) train.ratedSpeed());
                fluid(x + 25, y + 75, speedFraction, 0x992A81AF, opacity);
                marker(x + 41, y + 74, brake);
                marker(x + 61, y + 74, throttle);
                if (train.rail != null) marker(x + 67, y + 74, train.rail.direction > 0 ? 1 : 0);
                readout(train.energy / 1000 + "k", train.capacity() / 1000 + "k RF", x + 10, y, opacity);
                readout(Math.round(speedFraction * 100) + "%", "Speed", x + 30, y, opacity);
                readout("Brake", "", x + 48, y, opacity);
                readout("Throttle", "Reverser", x + 69, y, opacity);
            } else if (train.stock == StockType.PASSENGER) {
                drawTexture(BRAKE, x, y, 17, 70, 17, 70);
                marker(x + 4, y + 59, brake);
            } else {
                drawTexture(FREIGHT, x, y, 180, 85, 256, 256);
                centered(train.model().title, x + 90, y + 36, 0xF8F8F8, opacity);
            }
        } finally {
            GL11.glPopAttrib();
        }
    }

    private static String speedText(EntityRollingStock train) {
        return String.format(java.util.Locale.ROOT, "%.1f km/h", train.speed * 72);
    }

    private static float interpolated(double previous, double now, float fraction) {
        return MathHelper.clamp_float((float) (previous + (now - previous) * fraction), 0, 1);
    }

    private static void centered(String text, int x, int y, int color, float opacity) {
        centered(text, x, y, color, opacity, .68f);
    }

    private static void readout(String current, String limit, int x, int y, float opacity) {
        centered(current, x, y + 18, 0xE6E6E6, opacity, .5f);
        if (!limit.isEmpty()) centered(limit, x, y + 78, 0xE6E6E6, opacity, .5f);
    }

    private static void centered(String text, int x, int y, int color, float opacity, float scale) {
        FontRenderer font = Minecraft.getMinecraft().fontRenderer;
        GL11.glPushMatrix();
        GL11.glTranslatef(x, y, 0);
        GL11.glScalef(scale, scale, 1);
        font.drawString(text, -font.getStringWidth(text) / 2, 0, (Math.round(opacity * 255) << 24) | color);
        GL11.glPopMatrix();
        GL11.glColor4f(1, 1, 1, opacity);
    }

    private static void marker(int x, int y, float value) {
        drawTexture(MARKER, x, y - Math.round(value * 50), 9, 3, 9, 3);
    }

    private static void fluid(int x, int bottom, float value, int color, float opacity) {
        int h = Math.round(MathHelper.clamp_float(value, 0, 1) * 50);
        if (h == 0) return;
        GL11.glColor4f((color >> 16 & 255) / 255F, (color >> 8 & 255) / 255F, (color & 255) / 255F, (color >>> 24) / 255F * opacity);
        Minecraft.getMinecraft().getTextureManager().bindTexture(FLUID);
        Gui.func_146110_a(x, bottom - h, 0, 50 - h, 10, h, 10, 50);
        GL11.glColor4f(1, 1, 1, opacity);
    }

    private static ResourceLocation image(String name) {
        return new ResourceLocation("industrialtech", "gui/railroading/" + name + ".png");
    }

    private static void drawTexture(ResourceLocation image, int x, int y, int w, int h, int texW, int texH) {
        Minecraft.getMinecraft().getTextureManager().bindTexture(image);
        Gui.func_146110_a(x, y, 0, 0, w, h, texW, texH);
    }
}
