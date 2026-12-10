package dev.industrialtechnology.blueprint.client;

import dev.industrialtechnology.blueprint.Blueprint;
import dev.industrialtechnology.blueprint.BlueprintPackets;
import java.util.*;
import net.minecraft.client.gui.*;
import net.minecraft.client.renderer.RenderHelper;
import net.minecraft.client.renderer.entity.RenderItem;
import net.minecraft.item.Item;
import net.minecraft.item.ItemStack;
import net.minecraft.nbt.*;
import org.lwjgl.input.Keyboard;
import org.lwjgl.input.Mouse;

public final class GuiBlueprint extends GuiScreen implements GuiYesNoCallback {
    private static final int ADD = 1, CAPTURE = 4, BACK = 5, BUILD = 6, REFRESH = 7, BAG = 8, ME = 9;
    private static final int DELETE = 10, CAPTURE_BASE_TOP = 11, SEND_COPY = 12, INBOX = 13;
    private static final int BUILD_FREE = 14;
    private static final int COLUMNS = 2, VISIBLE_ROWS = 2;
    private static final int PANEL = 0xff201a2b, SURFACE = 0xff2b2339, ACCENT = 0xffaa78ec, MUTED = 0xffc4b5d5;
    private static final RenderItem ICONS = new RenderItem();

    private final boolean detail;
    private final NBTTagCompound view;
    private final List<Card> buildings = new ArrayList<>();
    private final List<Card> matches = new ArrayList<>();
    private final NBTTagList materials, problems;
    private final Card selected;
    private int left, top, panelWidth, panelHeight, firstRow, scroll;
    private boolean add, showME;
    private GuiTextField field;

    private static final class Card {
        final String id, name;
        final int count;
        final boolean unavailable;
        private final NBTTagCompound data;
        private BlueprintPreview preview;
        Card(NBTTagCompound data) {
            id = data.getString("Id");
            name = data.getString("Name");
            count = data.getInteger("Count");
            unavailable = data.getBoolean("Unavailable");
            this.data = data;
        }

        BlueprintPreview preview() {
            if (preview == null) preview = new BlueprintPreview(data);
            return preview;
        }
    }

    GuiBlueprint(NBTTagCompound view) {
        this.view = view;
        detail = "Detail".equals(view.getString("Kind"));
        materials = view.getTagList("Materials", 10);
        problems = view.getTagList("Problems", 8);
        selected = detail ? new Card(view.getCompoundTag("Building")) : null;
        NBTTagList stored = view.getTagList("Buildings", 10);
        for (int i = 0; i < stored.tagCount(); i++) buildings.add(new Card(stored.getCompoundTagAt(i)));
        matches.addAll(buildings);
    }

    @Override public void initGui() {
        panelWidth = Math.min(width - 18, 360);
        panelHeight = Math.min(height - 18, detail ? 252 : 300);
        left = (width - panelWidth) / 2;
        top = (height - panelHeight) / 2;
        loadControls();
        Keyboard.enableRepeatEvents(true);
    }

    private void loadControls() {
        buttonList.clear();
        String old = field == null ? "" : field.getText();
        field = null;
        int bottom = top + panelHeight - 26;
        if (detail) {
            int x = left + panelWidth / 2;
            buttonList.add(new GuiButton(BAG, x, top + 31, 67, 20, "Inventory"));
            buttonList.add(new GuiButton(ME, x + 70, top + 31, 48, 20, "ME"));
            buttonList.add(new GuiButton(BACK, left + 10, bottom, 54, 20, "Back"));
            buttonList.add(new GuiButton(REFRESH, left + 69, bottom, 65, 20, "Refresh"));
            buttonList.add(new GuiButton(DELETE, left + 139, bottom, 55, 20, "Delete"));
            buttonList.add(new GuiButton(SEND_COPY, left + panelWidth - 96, top + 6, 84, 20, "Send copy"));
            GuiButton build = new GuiButton(BUILD, left + panelWidth - 100, bottom, 90, 20, "Build");
            build.enabled = !selected.unavailable && view.getBoolean("Ready");
            buttonList.add(build);
            GuiButton free = new GuiButton(BUILD_FREE, left + panelWidth - 144, bottom - 23, 134, 20, "Build with free camera");
            free.enabled = build.enabled;
            buttonList.add(free);
        } else if (add) {
            field = new GuiTextField(fontRendererObj, left + 16, top + 57, panelWidth - 32, 20);
            field.setMaxStringLength(Blueprint.MAX_NAME);
            field.setFocused(true);
            buttonList.add(new GuiButton(BACK, left + 16, bottom, 64, 20, "Back"));
            buttonList.add(new GuiButton(CAPTURE, left + panelWidth - 221, bottom, 101, 20, "Two corners"));
            buttonList.add(new GuiButton(CAPTURE_BASE_TOP, left + panelWidth - 115, bottom, 99, 20, "Base + top"));
        } else {
            field = new GuiTextField(fontRendererObj, left + 12, top + 30, panelWidth - 82, 20);
            field.setMaxStringLength(Blueprint.MAX_NAME);
            field.setText(old);
            buttonList.add(new GuiButton(ADD, left + panelWidth - 62, top + 30, 50, 20, "Add"));
            int pending = view.getInteger("Inbox");
            buttonList.add(new GuiButton(INBOX, left + 12, top + panelHeight - 23, 80, 20,
                pending == 0 ? "Inbox" : "Inbox (" + pending + ")"));
        }
        refreshControls();
    }

    private void refreshControls() {
        if (detail || add) return;
        matches.clear();
        String query = field.getText().toLowerCase(Locale.ROOT);
        for (Card card : buildings) if (card.name.toLowerCase(Locale.ROOT).contains(query)) matches.add(card);
        firstRow = Math.min(firstRow, lastRow());
    }

    private int lastRow() { return Math.max(0, (matches.size() + COLUMNS - 1) / COLUMNS - VISIBLE_ROWS); }
    private int galleryTop() { return top + 61; }
    private int galleryHeight() { return panelHeight - 84; }
    private int cardWidth() { return (panelWidth - 44) / COLUMNS; }
    private int rowHeight() { return galleryHeight() / VISIBLE_ROWS; }
    private int scrollbarX() { return left + panelWidth - 14; }

    @Override public boolean doesGuiPauseGame() { return false; }

    @Override public void onGuiClosed() { Keyboard.enableRepeatEvents(false); }

    @Override public void updateScreen() {
        if (field != null) field.updateCursorCounter();
    }

    @Override public void drawScreen(int mouseX, int mouseY, float partialTick) {
        drawDefaultBackground();
        drawRect(left - 1, top - 1, left + panelWidth + 1, top + panelHeight + 1, ACCENT);
        drawRect(left, top, left + panelWidth, top + panelHeight, PANEL);
        String heading = detail ? selected.name : add ? "New blueprint" : "Blueprint Library";
        drawString(fontRendererObj, fit(heading, panelWidth - (detail ? 114 : 24)), left + 12, top + 11, 0xfff8efff);
        if (detail) drawDetails(mouseX, mouseY);
        else if (add) {
            drawString(fontRendererObj, "Building name", left + 16, top + 41, MUTED);
            drawString(fontRendererObj, "Two corners selects opposite corners of the whole build.", left + 16, top + 88, MUTED);
            drawString(fontRendererObj, "Base + top selects two base corners, then the height.", left + 16, top + 102, MUTED);
        } else drawLibrary(mouseX, mouseY);
        if (field != null) {
            field.drawTextBox();
            if (!add && field.getText().isEmpty() && !field.isFocused()) {
                drawString(fontRendererObj, "Search buildings", left + 16, top + 36, MUTED);
            }
        }
        super.drawScreen(mouseX, mouseY, partialTick);
    }

    private void drawLibrary(int mouseX, int mouseY) {
        int cardW = cardWidth();
        int cardH = rowHeight() - 28;
        if (matches.isEmpty()) {
            drawCenteredString(fontRendererObj, buildings.isEmpty() ? "Add a building to start your library." : "No matching buildings.",
                left + panelWidth / 2, top + 87, MUTED);
        }
        int first = firstRow * COLUMNS;
        for (int slot = 0; slot < COLUMNS * VISIBLE_ROWS && first + slot < matches.size(); slot++) {
            Card card = matches.get(first + slot);
            int x = left + 12 + slot % COLUMNS * (cardW + 10), y = galleryTop() + slot / COLUMNS * rowHeight();
            boolean hover = hit(mouseX, mouseY, x, y, cardW, cardH + 27);
            drawRect(x, y, x + cardW, y + cardH, hover ? ACCENT : SURFACE);
            drawRect(x + 1, y + 1, x + cardW - 1, y + cardH - 1, SURFACE);
            card.preview().card(x + 1, y + 1, cardW - 2, cardH - 2, width, height, angle(slot * 55));
            drawCenteredString(fontRendererObj, fit(card.name, cardW - 10), x + cardW / 2, y + cardH + 7, 0xfff8efff);
            String size = card.unavailable ? "Unavailable blocks" : card.count + " blocks";
            drawCenteredString(fontRendererObj, size, x + cardW / 2, y + cardH + 18, MUTED);
        }
        if (lastRow() > 0) {
            int track = galleryHeight() - 4;
            int thumb = Math.max(13, track * VISIBLE_ROWS / (lastRow() + VISIBLE_ROWS));
            int y = galleryTop() + firstRow * (track - thumb) / lastRow();
            drawRect(scrollbarX(), galleryTop(), scrollbarX() + 4, galleryTop() + track, SURFACE);
            drawRect(scrollbarX(), y, scrollbarX() + 4, y + thumb, ACCENT);
        }
        if (!matches.isEmpty()) {
            int count = Math.min(first + COLUMNS * VISIBLE_ROWS, matches.size());
            drawCenteredString(fontRendererObj, (first + 1) + "–" + count + " of " + matches.size(),
                left + panelWidth / 2, top + panelHeight - 14, MUTED);
        }
    }

    private void drawDetails(int mouseX, int mouseY) {
        int previewW = panelWidth / 2 - 18;
        drawRect(left + 12, top + 31, left + 12 + previewW, top + 31 + 85, SURFACE);
        BlueprintPreview preview = selected.preview();
        preview.card(left + 12, top + 31, previewW, 85, width, height, angle(0));
        drawString(fontRendererObj, preview.width + " × " + preview.height + " × " + preview.depth,
            left + 12, top + 122, MUTED);
        int room = panelHeight - 166;
        if (problems.tagCount() > 0) {
            for (int i = 0; i < Math.min(problems.tagCount(), Math.max(1, room / 10)); i++) {
                drawString(fontRendererObj, fit(problems.getStringTagAt(i), previewW), left + 12, top + 136 + i * 10, 0xffffaaab);
            }
        } else {
            String text = view.getBoolean("Creative") ? "Creative build" : view.getBoolean("Ready") ? "All materials ready" : "Materials missing";
            drawString(fontRendererObj, text, left + 12, top + 136, view.getBoolean("Ready") ? 0xffb9ebbc : 0xffffc98c);
            if (!view.getBoolean("Creative")) drawString(fontRendererObj, view.getBoolean("Linked") ? "ME linked" : "ME unavailable",
                left + 12, top + 147, MUTED);
        }
        int x = left + panelWidth / 2;
        drawString(fontRendererObj, showME ? "Item                     ME / Need" : "Item                 Carried / Need",
            x, top + 57, MUTED);
        int rows = visibleRows();
        for (int i = 0; i < rows && scroll + i < materials.tagCount(); i++) {
            NBTTagCompound row = materials.getCompoundTagAt(scroll + i);
            int y = top + 69 + i * 18;
            int available = row.getInteger(showME ? "ME" : "Have");
            int need = row.getInteger("Need");
            drawRect(x - 1, y, left + panelWidth - 10, y + 17, SURFACE);
            Item item = (Item) Item.itemRegistry.getObject(row.getString("Item"));
            String name = row.getString("Item");
            if (item != null) {
                ItemStack stack = new ItemStack(item, 1, row.getInteger("Damage"));
                RenderHelper.enableGUIStandardItemLighting();
                ICONS.renderItemAndEffectIntoGUI(fontRendererObj, mc.getTextureManager(), stack, x, y);
                RenderHelper.disableStandardItemLighting();
                name = stack.getDisplayName();
            }
            String counts = available + " / " + need;
            int right = left + panelWidth - 13;
            drawString(fontRendererObj, fit(name, right - x - 64), x + 19, y + 5, 0xfff8efff);
            drawString(fontRendererObj, counts, right - fontRendererObj.getStringWidth(counts), y + 5,
                available >= need ? 0xffb9ebbc : MUTED);
        }
        if (materials.tagCount() > rows) {
            drawString(fontRendererObj, (scroll + 1) + "–" + Math.min(scroll + rows, materials.tagCount()) + " / " + materials.tagCount(),
                x, top + panelHeight - 59, MUTED);
        }
    }

    private int visibleRows() { return Math.max(1, (panelHeight - 130) / 18); }

    private String fit(String text, int length) {
        return fontRendererObj.getStringWidth(text) <= length ? text : fontRendererObj.trimStringToWidth(text, Math.max(1, length - 8)) + "...";
    }

    private static float angle(int offset) { return (System.currentTimeMillis() % 16000L) * (360F / 16000) + offset; }
    private static boolean hit(int mx, int my, int x, int y, int w, int h) {
        return mx >= x && my >= y && mx < x + w && my < y + h;
    }

    @Override protected void mouseClicked(int x, int y, int button) {
        if (field != null) field.mouseClicked(x, y, button);
        if (!detail && !add && button == 0) {
            if (lastRow() > 0 && hit(x, y, scrollbarX() - 3, galleryTop(), 10, galleryHeight())) {
                firstRow = Math.min(lastRow(), Math.round(lastRow() * (y - galleryTop()) / (float) (galleryHeight() - 1)));
                return;
            }
            int cardW = cardWidth(), first = firstRow * COLUMNS;
            for (int slot = 0; slot < COLUMNS * VISIBLE_ROWS && first + slot < matches.size(); slot++) {
                if (hit(x, y, left + 12 + slot % COLUMNS * (cardW + 10), galleryTop() + slot / COLUMNS * rowHeight(),
                        cardW, rowHeight() - 1)) {
                    BlueprintClient.send(BlueprintPackets.DETAIL, matches.get(first + slot).id);
                    return;
                }
            }
        }
        super.mouseClicked(x, y, button);
    }

    @Override public void handleMouseInput() {
        super.handleMouseInput();
        int wheel = Mouse.getEventDWheel();
        if (detail && wheel != 0) {
            scroll = Math.max(0, Math.min(Math.max(0, materials.tagCount() - visibleRows()), scroll + (wheel > 0 ? -1 : 1)));
        } else if (!add && wheel != 0) {
            firstRow = Math.max(0, Math.min(lastRow(), firstRow + (wheel > 0 ? -1 : 1)));
        }
    }

    @Override protected void keyTyped(char key, int code) {
        if (add && code == Keyboard.KEY_RETURN) {
            beginCapture(false);
        } else if (field != null && field.textboxKeyTyped(key, code)) {
            if (!add) { firstRow = 0; refreshControls(); }
        } else if (code == Keyboard.KEY_ESCAPE && detail) {
            BlueprintClient.send(BlueprintPackets.LIBRARY, "");
        } else super.keyTyped(key, code);
    }

    @Override protected void actionPerformed(GuiButton button) {
        switch (button.id) {
            case ADD: add = true; loadControls(); break;
            case CAPTURE: beginCapture(false); break;
            case CAPTURE_BASE_TOP: beginCapture(true); break;
            case BACK:
                if (detail) BlueprintClient.send(BlueprintPackets.LIBRARY, "");
                else { add = false; field = null; loadControls(); }
                break;
            case BUILD: BlueprintClient.send(BlueprintPackets.PREVIEW, selected.id); break;
            case BUILD_FREE: BlueprintClient.send(BlueprintPackets.FREE_PREVIEW, selected.id); break;
            case REFRESH: BlueprintClient.send(BlueprintPackets.DETAIL, selected.id); break;
            case SEND_COPY: BlueprintClient.send(BlueprintPackets.RECIPIENTS, selected.id); break;
            case INBOX: BlueprintClient.send(BlueprintPackets.INBOX, ""); break;
            case DELETE:
                mc.displayGuiScreen(new GuiYesNo(this, "Delete this blueprint?", fit(selected.name, width - 20), DELETE));
                break;
            case BAG: showME = false; scroll = 0; break;
            case ME: showME = true; scroll = 0; break;
            default: break;
        }
    }

    @Override public void confirmClicked(boolean confirmed, int id) {
        if (id != DELETE) return;
        mc.displayGuiScreen(this);
        if (confirmed) BlueprintClient.send(BlueprintPackets.DELETE, selected.id);
    }

    private void beginCapture(boolean baseAndTop) {
        String name = field.getText().trim();
        if (!name.isEmpty()) BlueprintClient.send(baseAndTop ? BlueprintPackets.ADD_BASE_TOP : BlueprintPackets.ADD, name);
    }
}
