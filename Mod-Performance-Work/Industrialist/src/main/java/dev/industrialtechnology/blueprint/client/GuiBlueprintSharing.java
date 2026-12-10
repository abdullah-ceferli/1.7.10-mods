package dev.industrialtechnology.blueprint.client;

import dev.industrialtechnology.blueprint.BlueprintPackets;
import net.minecraft.client.gui.GuiButton;
import net.minecraft.client.gui.GuiScreen;
import net.minecraft.nbt.NBTTagCompound;
import net.minecraft.nbt.NBTTagList;
import org.lwjgl.input.Keyboard;
import org.lwjgl.input.Mouse;

public final class GuiBlueprintSharing extends GuiScreen {
    private static final int BACK = 0, PRIMARY = 1, DECLINE = 2;
    private static final int ROW_HEIGHT = 22;
    private final NBTTagCompound view;
    private final NBTTagList rows;
    private final boolean inbox;
    private int left, top, panelWidth, panelHeight, scroll, selected = -1;
    private GuiButton primary, decline;

    GuiBlueprintSharing(NBTTagCompound view) {
        this.view = view;
        rows = view.getTagList("Rows", 10);
        inbox = "Inbox".equals(view.getString("Kind"));
    }

    @Override public void initGui() {
        panelWidth = Math.min(width - 18, 340);
        panelHeight = Math.min(height - 18, 258);
        left = (width - panelWidth) / 2;
        top = (height - panelHeight) / 2;
        int bottom = top + panelHeight - 26, right = left + panelWidth;
        buttonList.add(new GuiButton(BACK, left + 12, bottom, 64, 20, "Back"));
        primary = new GuiButton(PRIMARY, right - 104, bottom, 92, 20, inbox ? "Accept" : "Send copy");
        buttonList.add(primary);
        decline = null;
        if (inbox) {
            decline = new GuiButton(DECLINE, right - 185, bottom, 75, 20, "Decline");
            buttonList.add(decline);
        }
        updateActions(selected >= 0);
    }

    @Override public boolean doesGuiPauseGame() { return false; }

    @Override public void drawScreen(int mouseX, int mouseY, float partialTick) {
        drawDefaultBackground();
        drawRect(left - 1, top - 1, left + panelWidth + 1, top + panelHeight + 1, 0xffaa78ec);
        drawRect(left, top, left + panelWidth, top + panelHeight, 0xff201a2b);
        drawString(fontRendererObj, inbox ? "Blueprint Inbox" : "Send blueprint copy", left + 12, top + 11, 0xfff8efff);
        String subtitle = inbox ? "Select a blueprint to accept or decline." : view.getString("Name");
        drawString(fontRendererObj, fit(subtitle, panelWidth - 24), left + 12, top + 26, 0xffc4b5d5);
        if (rows.tagCount() == 0) {
            String empty = inbox ? "Your inbox is empty." : "No other players are online.";
            drawString(fontRendererObj, empty, left + 12, top + 57, 0xffc4b5d5);
        }
        for (int i = 0; i < visibleRows() && scroll + i < rows.tagCount(); i++) {
            NBTTagCompound row = rows.getCompoundTagAt(scroll + i);
            int y = top + 44 + i * ROW_HEIGHT;
            drawRect(left + 12, y, left + panelWidth - 12, y + ROW_HEIGHT - 2,
                scroll + i == selected ? 0xff634784 : 0xff2b2339);
            String from = inbox ? "From " + row.getString("Sender") : "";
            int senderWidth = from.isEmpty() ? 0 : fontRendererObj.getStringWidth(from) + 8;
            drawString(fontRendererObj, fit(row.getString("Name"), panelWidth - 38 - senderWidth),
                left + 18, y + 6, 0xfff8efff);
            if (!from.isEmpty()) drawString(fontRendererObj, from, left + panelWidth - 18 - fontRendererObj.getStringWidth(from),
                y + 6, 0xffd4bae8);
        }
        String status = view.getString("Status");
        if (status.isEmpty() && rows.tagCount() > visibleRows()) {
            status = (scroll + 1) + "–" + Math.min(scroll + visibleRows(), rows.tagCount()) + " of " + rows.tagCount();
        }
        if (!status.isEmpty()) drawString(fontRendererObj, fit(status, panelWidth - 24), left + 12,
            top + panelHeight - 43, 0xffd4bae8);
        super.drawScreen(mouseX, mouseY, partialTick);
    }

    @Override protected void mouseClicked(int x, int y, int button) {
        if (button == 0 && x >= left + 12 && x < left + panelWidth - 12 && y >= top + 44) {
            int row = (y - top - 44) / ROW_HEIGHT;
            if (row < visibleRows() && scroll + row < rows.tagCount()) {
                selected = scroll + row;
                updateActions(true);
                return;
            }
        }
        super.mouseClicked(x, y, button);
    }

    @Override public void handleMouseInput() {
        super.handleMouseInput();
        int wheel = Mouse.getEventDWheel();
        if (wheel != 0) {
            scroll = Math.max(0, Math.min(Math.max(0, rows.tagCount() - visibleRows()), scroll + (wheel > 0 ? -1 : 1)));
        }
    }

    @Override protected void keyTyped(char key, int code) {
        if (code == Keyboard.KEY_ESCAPE) goBack();
        else super.keyTyped(key, code);
    }

    @Override protected void actionPerformed(GuiButton button) {
        if (button.id == BACK) {
            goBack();
        } else if (selected >= 0) {
            String id = rows.getCompoundTagAt(selected).getString("Id");
            if (inbox) {
                updateActions(false);
                BlueprintClient.send(button.id == PRIMARY ? BlueprintPackets.ACCEPT : BlueprintPackets.DECLINE, id);
            } else {
                BlueprintClient.send(BlueprintPackets.SEND_COPY, view.getString("Blueprint") + "/" + id);
            }
        }
    }

    private void goBack() {
        BlueprintClient.send(inbox ? BlueprintPackets.LIBRARY : BlueprintPackets.DETAIL, view.getString("Blueprint"));
    }

    private int visibleRows() { return Math.max(1, (panelHeight - 88) / ROW_HEIGHT); }
    private String fit(String s, int available) {
        return fontRendererObj.getStringWidth(s) <= available ? s
            : fontRendererObj.trimStringToWidth(s, Math.max(1, available - 11)) + "...";
    }

    private void updateActions(boolean enabled) {
        primary.enabled = enabled;
        if (decline != null) decline.enabled = enabled;
    }
}
