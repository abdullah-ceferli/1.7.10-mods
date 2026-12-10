package dev.industrialtechnology.client;

import dev.industrialtechnology.core.IndustrialTechnology;
import java.io.File;
import java.io.FileInputStream;
import java.io.FileOutputStream;
import java.io.IOException;
import java.util.Properties;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Gui;
import net.minecraft.util.MathHelper;
import net.minecraft.util.ResourceLocation;
import org.lwjgl.opengl.GL11;

/** Local dashboard preferences with the original Immersive Railroading controls. */
final class RailHudSettings {
    private static final String DIRECTORY = "gui/railroading/default/common/";
    private static final ResourceLocation PANEL = image("settings_panel");
    private static final ResourceLocation LINE = image("settings_slider");
    private static final ResourceLocation HANDLE = image("settings_bar");
    private static final ResourceLocation DIAL = image("dial_control_1");
    private static final String FILE = "config/industrial-rail-hud.properties";
    private static float scale = 1;
    private static float opacity = 1;
    private static boolean loaded;
    private int dragging = -1;

    static float scale() {
        load();
        return scale;
    }

    static float opacity() {
        load();
        return opacity;
    }

    private static void load() {
        if (loaded) return;
        loaded = true;
        Properties data = new Properties();
        File file = new File(Minecraft.getMinecraft().mcDataDir, FILE);
        if (!file.isFile()) return;
        try (FileInputStream input = new FileInputStream(file)) {
            data.load(input);
            float storedScale = Float.parseFloat(data.getProperty("scale", "1"));
            float storedOpacity = Float.parseFloat(data.getProperty("opacity", "1"));
            if (Float.isFinite(storedScale)) scale = MathHelper.clamp_float(storedScale, .5f, 4);
            if (Float.isFinite(storedOpacity)) opacity = MathHelper.clamp_float(storedOpacity, .1f, 1);
        } catch (IOException | IllegalArgumentException problem) {
            IndustrialTechnology.log.warn("Cannot read railway HUD preferences", problem);
        }
    }

    void draw(int width, int height) {
        int left = width / 2 - 125;
        int top = height / 2 - 50;
        Minecraft mc = Minecraft.getMinecraft();
        GL11.glPushAttrib(GL11.GL_ENABLE_BIT | GL11.GL_COLOR_BUFFER_BIT | GL11.GL_CURRENT_BIT);
        GL11.glEnable(GL11.GL_BLEND);
        GL11.glDisable(GL11.GL_LIGHTING);
        GL11.glColor4f(1, 1, 1, 1);
        blit(PANEL, left, top, 250, 100);
        String title = "Immersive Railroading Interface Settings";
        mc.fontRenderer.drawString(title, width / 2 - mc.fontRenderer.getStringWidth(title) / 2, top + 10, 0xEEEEEE);
        label(mc, "Scale:", left + 17, top + 40);
        label(mc, "Opacity:", left + 17, top + 70);
        slider(left + 35, top + 40, scale() / 4);
        slider(left + 35, top + 70, opacity());
        GL11.glPopAttrib();
    }

    void drawDial() {
        GL11.glColor4f(1, 1, 1, 1);
        blit(DIAL, 4, 4, 16, 15);
    }

    void click(int x, int y, int width, int height) {
        int left = width / 2 - 125;
        int top = height / 2 - 50;
        if (x >= left + 35 && x <= left + 235) {
            if (y >= top + 31 && y < top + 52) dragging = 0;
            else if (y >= top + 61 && y < top + 82) dragging = 1;
            drag(x, width);
        }
    }

    void drag(int x, int width) {
        if (dragging < 0) return;
        float value = MathHelper.clamp_float((x - (width / 2 - 125 + 35)) / 200F, 0, 1);
        if (dragging == 0) scale = MathHelper.clamp_float(value * 4, .5f, 4);
        else opacity = Math.max(.1f, value);
    }

    void release() {
        if (dragging < 0) return;
        dragging = -1;
        Properties data = new Properties();
        data.setProperty("scale", Float.toString(scale));
        data.setProperty("opacity", Float.toString(opacity));
        File file = new File(Minecraft.getMinecraft().mcDataDir, FILE);
        try (FileOutputStream output = new FileOutputStream(file)) {
            data.store(output, "Industrial Technology railroad dashboard settings");
        } catch (IOException problem) {
            IndustrialTechnology.log.warn("Cannot save railway HUD preferences", problem);
        }
    }

    private static void slider(int x, int y, float value) {
        blit(LINE, x, y, 200, 4);
        blit(HANDLE, x + Math.round(value * 200), y - 8, 4, 20);
    }

    private static void label(Minecraft mc, String text, int x, int y) {
        GL11.glPushMatrix();
        GL11.glTranslatef(x, y, 0);
        GL11.glScalef(.75f, .75f, 1);
        mc.fontRenderer.drawString(text, -mc.fontRenderer.getStringWidth(text) / 2, -4, 0xFFFFFF);
        GL11.glPopMatrix();
    }

    private static ResourceLocation image(String name) {
        return new ResourceLocation("industrialtech", DIRECTORY + name + ".png");
    }

    private static void blit(ResourceLocation sprite, int x, int y, int width, int height) {
        Minecraft.getMinecraft().getTextureManager().bindTexture(sprite);
        Gui.func_146110_a(x, y, 0, 0, width, height, width, height);
    }
}
