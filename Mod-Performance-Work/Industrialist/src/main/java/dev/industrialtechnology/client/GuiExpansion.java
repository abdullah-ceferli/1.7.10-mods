package dev.industrialtechnology.client;

import dev.industrialtechnology.core.IndustrialTechnology;
import dev.industrialtechnology.expansion.ExpansionCommand;
import dev.industrialtechnology.expansion.ExpansionContainer;
import dev.industrialtechnology.railway.LogicalCargo;
import dev.industrialtechnology.railway.StockType;
import java.util.Arrays;
import net.minecraft.client.renderer.RenderHelper;
import net.minecraft.init.Items;
import net.minecraft.item.ItemStack;
import net.minecraft.nbt.NBTTagCompound;
import net.minecraft.util.MathHelper;
import net.minecraft.util.ResourceLocation;
import net.minecraft.util.StatCollector;
import org.lwjgl.opengl.GL11;

/** Immersive Railroading's chest-texture layout, adapted to the existing RF and cargo inventories. */
public final class GuiExpansion extends GuiTooltips {
    private static final ResourceLocation CHEST = new ResourceLocation("textures/gui/container/generic_54.png");
    private static final int LABEL = 0x404040;
    private static final int TANK_LABEL = 0xE0E0E0;
    private static final int TOP = ExpansionContainer.TOP;
    private static final int SLOT = ExpansionContainer.SLOT;
    private static final int MARGIN = 7;

    public final ExpansionContainer expansion;
    private final LogicalCargo cargo;
    private NBTTagCompound state = new NBTTagCompound();

    public GuiExpansion(ExpansionContainer container) {
        super(container);
        expansion = container;
        xSize = MARGIN * 2 + SLOT * container.columns();
        ySize = container.playerTop() + 96;
        cargo = container.firebox() ? new LogicalCargo(1, true) : null;
    }

    public void receive(NBTTagCompound snapshot) {
        state = snapshot;
        if (cargo != null) cargo.load(state.getTagList("Fuel", 10));
    }

    @Override
    protected void drawGuiContainerBackgroundLayer(float partial, int mouseX, int mouseY) {
        GL11.glColor4f(1, 1, 1, 1);
        mc.renderEngine.bindTexture(CHEST);
        drawRailChestFrame();
        if (expansion.tankScreen()) {
            drawTank(TOP, 4 * SLOT, state.getInteger("RF"), state.getInteger("Capacity"), 0xff79650c);
        } else if (expansion.firebox()) {
            drawTank(TOP, SLOT, state.getInteger("Water"), 30000, 0xff3566a2);
            drawSmallSlot(MARGIN + 1, TOP + 1);
            drawSmallSlot(xSize - MARGIN - SLOT + 1, TOP + 1);
            drawItem(new ItemStack(Items.water_bucket), guiLeft + MARGIN + 1, guiTop + TOP + 1, null);
            drawItem(new ItemStack(Items.bucket), guiLeft + xSize - MARGIN - SLOT + 1, guiTop + TOP + 1, null);
        } else if (expansion.station != null) {
            int detailsHeight = (expansion.station.kind() == 0 ? 2 : 3) * SLOT;
            drawRect(guiLeft + MARGIN, guiTop + TOP, guiLeft + xSize - MARGIN,
                    guiTop + TOP + detailsHeight, 0xffc6c6c6);
            if (expansion.station.kind() == 0) {
                drawTank(TOP + detailsHeight, 2 * SLOT, state.getInteger("TrainRF"),
                        state.getInteger("TrainCapacity"), 0xff79650c);
            }
        }
    }

    private void drawRailChestFrame() {
        int rows = expansion.topRows();
        drawTexturedModalRect(guiLeft, guiTop, 0, 0, 169, TOP + rows * SLOT);
        if (expansion.columns() > 9) {
            drawTexturedModalRect(guiLeft + 169, guiTop, 151, 0, SLOT, TOP + rows * SLOT);
        }
        drawTexturedModalRect(guiLeft + xSize - MARGIN, guiTop, 169, 0, MARGIN, TOP + rows * SLOT);
        int connectorY = guiTop + TOP + rows * SLOT;
        if (expansion.columns() > 9) {
            drawTexturedModalRect(guiLeft, connectorY, 0, 215, 169, 7);
            drawTexturedModalRect(guiLeft + 169, connectorY, 151, 215, SLOT, 7);
            drawTexturedModalRect(guiLeft + xSize - MARGIN, connectorY, 169, 215, MARGIN, 7);
        } else {
            drawTexturedModalRect(guiLeft, connectorY, 0, 4, 176, 4);
        }
        drawTexturedModalRect(guiLeft + expansion.playerLeft(), guiTop + expansion.playerTop(), 0, 130, 176, 96);
        if (cargo != null) {
            int firstUnused = guiLeft + MARGIN + cargo.slots() * SLOT;
            int row = guiTop + cargoY() - 1;
            drawRect(firstUnused, row, guiLeft + xSize - MARGIN, row + SLOT, 0xffc6c6c6);
        }
    }

    private void drawSmallSlot(int x, int y) {
        mc.renderEngine.bindTexture(CHEST);
        drawTexturedModalRect(guiLeft + x - 1, guiTop + y - 1, 7, 17, SLOT, SLOT);
    }

    private void drawTank(int y, int height, int stored, int capacity, int tint) {
        int x = guiLeft + MARGIN;
        int top = guiTop + y;
        int width = xSize - 2 * MARGIN;
        drawRect(x, top, x + width, top + height, 0xff000000);
        double level = capacity > 0 ? MathHelper.clamp_double(stored / (double) capacity, 0, 1) : 0;
        int rows = (int) (height * level);
        if (rows != 0) drawRect(x, top + height - rows, x + width, top + height, tint);
    }

    @Override
    protected void drawGuiContainerForegroundLayer(int mouseX, int mouseY) {
        String title = state.getString("Title");
        if (title.isEmpty() && expansion.train != null) title = expansion.train.model().title;
        center(title, 7, LABEL);
        fontRendererObj.drawString(StatCollector.translateToLocal("container.inventory"),
                expansion.playerLeft() + MARGIN, expansion.playerTop() - 1, LABEL);
        if (expansion.tankScreen()) {
            center(state.getInteger("RF") + "/" + state.getInteger("Capacity") + " RF", TOP + SLOT, TANK_LABEL);
        } else if (expansion.firebox()) {
            center(state.getInteger("Water") + "/30000 mB", TOP + 5, TANK_LABEL);
        } else if (expansion.station != null) {
            drawStationReadouts();
        }
        if (cargo != null) {
            for (int slot = 0; slot < cargo.slots(); slot++) {
                ItemStack stack = cargo.type(slot);
                if (stack != null) drawItem(stack, cargoX(slot), cargoY(), Integer.toString(cargo.count(slot)));
            }
        }
    }

    private void drawStationReadouts() {
        center(state.getString("Status"), TOP + 1, LABEL);
        center(state.getString("Vehicle"), TOP + 10, LABEL);
        center("Transferred: " + state.getLong("Transferred"), TOP + 19, LABEL);
        if (expansion.station.kind() == 0) {
            int stored = state.getInteger("TrainRF");
            int capacity = state.getInteger("TrainCapacity");
            center("Station: " + state.getInteger("RF") + " / 2000000 RF", TOP + 28, LABEL);
            center(stored + " / " + capacity + " RF", TOP + 2 * SLOT + 7, TANK_LABEL);
            center("Charge: " + (capacity > 0 ? 100L * stored / capacity : 0) + "%",
                    TOP + 2 * SLOT + 20, TANK_LABEL);
        } else {
            center("Free cargo capacity: " + state.getInteger("Free"), TOP + 28, LABEL);
        }
    }

    private void center(String value, int y, int color) {
        String fitted = fontRendererObj.trimStringToWidth(value, xSize - 14);
        fontRendererObj.drawString(fitted, (xSize - fontRendererObj.getStringWidth(fitted)) / 2, y, color);
    }

    private void drawItem(ItemStack stack, int x, int y, String count) {
        GL11.glPushAttrib(GL11.GL_ALL_ATTRIB_BITS);
        try {
            RenderHelper.enableGUIStandardItemLighting();
            itemRender.renderItemAndEffectIntoGUI(fontRendererObj, mc.renderEngine, stack, x, y);
            if (count != null && count.length() < 3) {
                itemRender.renderItemOverlayIntoGUI(fontRendererObj, mc.renderEngine, stack, x, y, count);
            } else if (count != null) {
                RenderHelper.disableStandardItemLighting();
                GL11.glPushMatrix();
                GL11.glTranslatef(x + 16, y + 9, 200);
                GL11.glScalef(.75f, .75f, 1);
                fontRendererObj.drawStringWithShadow(count, -fontRendererObj.getStringWidth(count), 0, 0xffffff);
                GL11.glPopMatrix();
            }
        } finally {
            GL11.glPopAttrib();
        }
    }

    private int cargoX(int slot) { return MARGIN + 1 + SLOT * slot; }
    private int cargoY() { return TOP + 1 + (expansion.firebox() ? SLOT : 0); }

    private int hoveredCargo(int x, int y) {
        if (cargo == null || y < guiTop + cargoY() - 1 || y >= guiTop + cargoY() + SLOT - 1) return -1;
        int offset = x - (guiLeft + MARGIN);
        return offset >= 0 && offset < cargo.slots() * SLOT ? offset / SLOT : -1;
    }

    @Override
    protected void mouseClicked(int x, int y, int button) {
        int slot = hoveredCargo(x, y);
        if (slot >= 0 && (button == 0 || button == 1)) {
            send(10 + slot, (button == 1 ? 1 : 0) | (isShiftKeyDown() ? 2 : 0));
            return;
        }
        if (button == 0 && overWaterFill(x, y)) {
            send(20, 0);
            return;
        }
        super.mouseClicked(x, y, button);
    }

    private boolean overWaterFill(int x, int y) {
        return expansion.firebox() && x >= guiLeft + MARGIN && x < guiLeft + MARGIN + SLOT
                && y >= guiTop + TOP && y < guiTop + TOP + SLOT;
    }

    private void send(int action, int value) {
        IndustrialTechnology.network.sendToServer(new ExpansionCommand(expansion.windowId,
                expansion.train.getEntityId(), action, value));
    }

    @Override
    public void drawScreen(int mouseX, int mouseY, float partial) {
        GL11.glPushAttrib(GL11.GL_ALL_ATTRIB_BITS);
        try {
            super.drawScreen(mouseX, mouseY, partial);
            int slot = hoveredCargo(mouseX, mouseY);
            if (slot >= 0) {
                ItemStack stack = cargo.type(slot);
                String name = stack == null ? expansion.firebox() ? "Empty fuel slot" : "Empty cargo slot" : stack.getDisplayName();
                drawHoveringText(Arrays.asList(name, cargo.count(slot) + " / " + cargo.capacity(slot)),
                        mouseX, mouseY, fontRendererObj);
            } else if (overWaterFill(mouseX, mouseY)) {
                drawHoveringText(Arrays.asList("Water Bucket"), mouseX, mouseY, fontRendererObj);
            }
        } finally {
            GL11.glPopAttrib();
        }
    }
}
