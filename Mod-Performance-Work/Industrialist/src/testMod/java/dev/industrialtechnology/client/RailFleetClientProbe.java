package dev.industrialtechnology.client;

import dev.industrialtechnology.railway.RailVehicleCatalog;
import dev.industrialtechnology.railway.EntityRollingStock;
import net.minecraft.client.Minecraft;
import org.lwjgl.opengl.GL11;

/** Load each imported asset using the real production display-list reader. */
public final class RailFleetClientProbe {
    public static void openDashboard(Minecraft mc, EntityRollingStock train) {
        mc.displayGuiScreen(new RailDashboardScreen(train));
    }

    public static void clickDashboard(Minecraft mc, boolean gear) {
        RailDashboardScreen screen = (RailDashboardScreen) mc.currentScreen;
        float scale = RailHudSettings.scale();
        int x = 10 + Math.round(63 * scale);
        int y = screen.height - 10 - Math.round(34 * scale);
        screen.mouseClicked(gear ? 8 : x, gear ? 8 : y, 0);
        screen.mouseMovedOrUp(gear ? 8 : x, gear ? 8 : y, 0);
    }

    public static void fillFirebox(GuiExpansion gui) {
        int left = (gui.width - 176) / 2;
        int top = (gui.height - (gui.expansion.playerTop() + 96)) / 2;
        gui.mouseClicked(left + 12, top + 22, 0);
    }

    public static int verify() {
        int count = 0;
        for (RailVehicleCatalog.Spec model : RailVehicleCatalog.all()) {
            ImportedRailMesh mesh = ImportedRailMesh.get(model.id);
            if (mesh.parts.length < 1 || GL11.glGetError() != GL11.GL_NO_ERROR) {
                throw new AssertionError("Cannot display railway model " + model.id);
            }
            ImportedRailMesh.clear();
            count++;
        }
        return count;
    }
}
