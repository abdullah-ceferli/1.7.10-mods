package dev.industrialtechnology.blueprint.client;

import dev.industrialtechnology.builder.BuildPos;
import net.minecraft.client.Minecraft;
import net.minecraft.client.settings.KeyBinding;
import org.lwjgl.input.Keyboard;

public final class BlueprintGuiChecks {
    public static void add(Minecraft game, String name) {
        add(game, name, false);
    }

    public static void add(Minecraft game, String name, boolean baseAndTop) {
        GuiBlueprint gui = (GuiBlueprint) game.currentScreen;
        int width = Math.min(gui.width-18,360), height = Math.min(gui.height-18,300);
        gui.mouseClicked((gui.width+width)/2-37,(gui.height-height)/2+40,0);
        for (char letter : name.toCharArray()) gui.keyTyped(letter,0);
        if (baseAndTop) gui.mouseClicked((gui.width+width)/2-57,(gui.height+height)/2-17,0);
        else gui.keyTyped('\r',Keyboard.KEY_RETURN);
    }

    public static void select(Minecraft game, int card) {
        GuiBlueprint gui = (GuiBlueprint) game.currentScreen;
        int width = Math.min(gui.width-18,360), height = Math.min(gui.height-18,300);
        int cardWidth=(width-44)/2, row=(height-84)/2;
        gui.mouseClicked((gui.width-width)/2+12+(card%2)*(cardWidth+10)+cardWidth/2,
            (gui.height-height)/2+77+(card/2)*row,0);
    }

    public static void scrollToEnd(Minecraft game) {
        GuiBlueprint gui = (GuiBlueprint) game.currentScreen;
        int width = Math.min(gui.width-18,360), height = Math.min(gui.height-18,300);
        gui.mouseClicked((gui.width+width)/2-12,(gui.height+height)/2-25,0);
    }

    public static void build(Minecraft game) {
        GuiBlueprint gui = (GuiBlueprint) game.currentScreen;
        int width = Math.min(gui.width-18,360), height = Math.min(gui.height-18,252);
        gui.mouseClicked((gui.width+width)/2-55,(gui.height+height)/2-17,0);
    }

    public static void buildFree(Minecraft game) {
        GuiBlueprint gui = (GuiBlueprint) game.currentScreen;
        int width = Math.min(gui.width-18,360), height = Math.min(gui.height-18,252);
        gui.mouseClicked((gui.width+width)/2-72,(gui.height+height)/2-40,0);
    }

    public static void positionFree(Minecraft game) {
        BlueprintCamera free = (BlueprintCamera) game.currentScreen;
        net.minecraft.entity.EntityLivingBase camera = game.renderViewEntity;
        if (camera == game.thePlayer || free.doesGuiPauseGame()) throw new AssertionError("Camera did not detach");
        double playerY = game.thePlayer.posY;
        double before = camera.posY;
        free.move(0, 0, 1);
        if (camera.posY <= before || game.thePlayer.posY != playerY) throw new AssertionError("Free flight moved the player or failed");
        for (int i = 0; i < 60; i++) free.move(0, 0, 1);
        if (game.thePlayer.getDistanceSqToEntity(camera) > 256) throw new AssertionError("Camera escaped its 16-block range");
        for (int i = 0; i < 32; i++) free.move(0, 0, -1);
        if (free.select(new BuildPos(52, 114, 47))) throw new AssertionError("Out-of-range origin was previewed");
        if (!free.select(new BuildPos(42, 67, 47))) throw new AssertionError("In-range origin was rejected");
        free.keyTyped(' ', Keyboard.KEY_PRIOR);
        if (!new BuildPos(42, 68, 47).equals(free.anchor())) throw new AssertionError("Height nudge did not move the origin");
        double dx = 42.5 - camera.posX, dy = 68.5 - camera.posY, dz = 48 - camera.posZ;
        camera.prevRotationYaw = camera.rotationYaw = camera.rotationYawHead = (float) Math.toDegrees(Math.atan2(-dx, dz));
        camera.prevRotationPitch = camera.rotationPitch = (float) Math.toDegrees(Math.atan2(-dy, Math.sqrt(dx * dx + dz * dz)));
        free.keyTyped(' ', BlueprintClient.rotateRight.getKeyCode());
    }

    public static void confirmFree(Minecraft game) {
        ((BlueprintCamera) game.currentScreen).keyTyped('\r', Keyboard.KEY_RETURN);
    }

    public static GuiBlueprint openDelete(Minecraft game) {
        GuiBlueprint gui = (GuiBlueprint) game.currentScreen;
        int width = Math.min(gui.width-18,360), height = Math.min(gui.height-18,252);
        gui.mouseClicked((gui.width-width)/2+160,(gui.height+height)/2-17,0);
        if (!(game.currentScreen instanceof net.minecraft.client.gui.GuiYesNo)) throw new AssertionError("Delete lacked confirmation");
        return gui;
    }

    public static void confirmDelete(GuiBlueprint gui, boolean confirmed) {
        gui.confirmClicked(confirmed, 10);
    }

    public static void openInbox(Minecraft game) {
        GuiBlueprint gui = (GuiBlueprint) game.currentScreen;
        int width = Math.min(gui.width - 18, 360), height = Math.min(gui.height - 18, 300);
        gui.mouseClicked((gui.width - width) / 2 + 40, (gui.height + height) / 2 - 14, 0);
    }

    public static void acceptFirst(Minecraft game) {
        GuiBlueprintSharing gui = (GuiBlueprintSharing) game.currentScreen;
        int width = Math.min(gui.width - 18, 340), height = Math.min(gui.height - 18, 258);
        gui.mouseClicked((gui.width - width) / 2 + 34, (gui.height - height) / 2 + 54, 0);
        gui.mouseClicked((gui.width + width) / 2 - 54, (gui.height + height) / 2 - 17, 0);
    }

    public static void openSendCopy(Minecraft game) {
        GuiBlueprint gui = (GuiBlueprint) game.currentScreen;
        int width = Math.min(gui.width - 18, 360), height = Math.min(gui.height - 18, 252);
        gui.mouseClicked((gui.width + width) / 2 - 55, (gui.height - height) / 2 + 15, 0);
    }

    public static void rotate(boolean right) {
        KeyBinding key = right ? BlueprintClient.rotateRight : BlueprintClient.rotateLeft;
        KeyBinding.onTick(key.getKeyCode());
    }
}
