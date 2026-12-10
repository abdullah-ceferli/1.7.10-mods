package dev.industrialtechnology.client;

import dev.industrialtechnology.core.IndustrialTechnology;
import dev.industrialtechnology.expansion.ExpansionCommand;
import dev.industrialtechnology.railway.EntityRollingStock;
import dev.industrialtechnology.railway.StockType;
import net.minecraft.client.gui.GuiScreen;
import net.minecraft.util.MathHelper;
import org.lwjgl.opengl.GL11;

/** Cursor mode for the original lower-left cab instruments and upper-left settings dial. */
final class RailDashboardScreen extends GuiScreen {
    private final EntityRollingStock train;
    private final RailHudSettings settings = new RailHudSettings();
    private boolean editing;
    private int dragControl;

    RailDashboardScreen(EntityRollingStock train) {
        this.train = train;
    }

    @Override public boolean doesGuiPauseGame() { return false; }

    @Override public void updateScreen() {
        if (mc.thePlayer == null || mc.thePlayer.ridingEntity != train) mc.displayGuiScreen(null);
    }

    @Override public void drawScreen(int mouseX, int mouseY, float partial) {
        GL11.glPushAttrib(GL11.GL_ALL_ATTRIB_BITS);
        try {
            GL11.glDisable(GL11.GL_DEPTH_TEST);
            GL11.glEnable(GL11.GL_BLEND);
            RailCabOverlay.drawMounted(train, height, partial);
            settings.drawDial();
            if (editing) settings.draw(width, height);
        } finally {
            GL11.glPopAttrib();
        }
    }

    @Override protected void mouseClicked(int x, int y, int button) {
        if (button != 0) return;
        if (x >= 4 && x < 20 && y >= 4 && y < 19) {
            settings.release();
            editing = !editing;
        } else if (editing) {
            settings.click(x, y, width, height);
        } else {
            selectControl(x, y);
            applyControl(y);
        }
    }

    private void selectControl(int x, int y) {
        if (!train.stock.engine()) return;
        float scale = RailHudSettings.scale();
        float localX = (x - 10) / scale;
        float localY = (y - (height - 10 - 85 * scale)) / scale;
        if (localY < 23 || localY > 78) return;
        int brakeX = train.handCar() ? 14 : train.stock == StockType.STEAM ? 61 : 41;
        int throttleX = train.handCar() ? 35 : train.stock == StockType.STEAM ? 81 : 61;
        if (localX >= brakeX && localX < brakeX + 13) dragControl = 7;
        else if (localX >= throttleX && localX < throttleX + 13) dragControl = 6;
    }

    private void applyControl(int y) {
        if (dragControl == 0) return;
        float scale = RailHudSettings.scale();
        float relative = (y - (height - 10 - 85 * scale)) / scale;
        int value = Math.round(MathHelper.clamp_float((74 - relative) / 50, 0, 1) * 100);
        IndustrialTechnology.network.sendToServer(new ExpansionCommand(-1, train.getEntityId(), dragControl, value));
    }

    @Override protected void mouseClickMove(int x, int y, int button, long elapsed) {
        if (editing) settings.drag(x, width);
        else applyControl(y);
    }

    @Override protected void mouseMovedOrUp(int x, int y, int button) {
        if (button < 0) return;
        settings.release();
        dragControl = 0;
    }

    @Override public void onGuiClosed() { settings.release(); }
}
