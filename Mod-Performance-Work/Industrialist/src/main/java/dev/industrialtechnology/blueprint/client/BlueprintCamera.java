package dev.industrialtechnology.blueprint.client;

import dev.industrialtechnology.blueprint.BlueprintPackets;
import dev.industrialtechnology.builder.BuildPos;
import net.minecraft.client.entity.EntityOtherPlayerMP;
import net.minecraft.client.gui.GuiScreen;
import net.minecraft.client.settings.GameSettings;
import net.minecraft.client.settings.KeyBinding;
import net.minecraft.entity.EntityLivingBase;
import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.util.AxisAlignedBB;
import net.minecraft.util.MathHelper;
import net.minecraft.util.MovingObjectPosition;
import net.minecraft.util.Vec3;
import org.lwjgl.input.Keyboard;
import org.lwjgl.input.Mouse;

final class BlueprintCamera extends GuiScreen {
    private static final double SPEED = .35;
    private static final int RANGE = BlueprintPackets.FREE_RANGE;
    private final BlueprintClient blueprint;
    private EntityPlayer player;
    private EntityLivingBase previousView;
    private EntityOtherPlayerMP camera;
    private BuildPos anchor;
    private int previousPerspective;
    private boolean serverClosed;

    BlueprintCamera(BlueprintClient blueprint) { this.blueprint = blueprint; }

    @Override public void initGui() {
        if (camera != null) return;
        player = mc.thePlayer;
        previousView = mc.renderViewEntity;
        previousPerspective = mc.gameSettings.thirdPersonView;
        camera = new EntityOtherPlayerMP(mc.theWorld, player.getGameProfile());
        camera.yOffset = player.yOffset;
        camera.setLocationAndAngles(player.posX, player.posY, player.posZ, player.rotationYaw, player.rotationPitch);
        camera.rotationYawHead = camera.rotationYaw;
        camera.lastTickPosX = camera.prevPosX = camera.posX;
        camera.lastTickPosY = camera.prevPosY = camera.posY;
        camera.lastTickPosZ = camera.prevPosZ = camera.posZ;
        mc.renderViewEntity = camera;
        mc.gameSettings.thirdPersonView = 0;
        KeyBinding.unPressAllKeys();
        Mouse.setGrabbed(true);
        aim();
        move(0, 0, 1);
        move(0, 0, 1);
    }

    @Override public boolean doesGuiPauseGame() { return false; }

    @Override public void onGuiClosed() {
        if (camera != null && mc.renderViewEntity == camera) {
            mc.renderViewEntity = mc.thePlayer == player && mc.theWorld == camera.worldObj ? previousView : mc.thePlayer;
        }
        mc.gameSettings.thirdPersonView = previousPerspective;
        Mouse.setGrabbed(false);
        KeyBinding.unPressAllKeys();
        blueprint.cameraClosed(this, !serverClosed);
    }

    void serverClosed() { serverClosed = true; }

    BuildPos anchor() { return anchor; }

    @Override public void updateScreen() {
        // Keep the actual player's controls idle. This screen drives only the render camera.
        KeyBinding.unPressAllKeys();
        GameSettings keys = mc.gameSettings;
        int forward = down(keys.keyBindForward) - down(keys.keyBindBack);
        int across = down(keys.keyBindRight) - down(keys.keyBindLeft);
        int vertical = down(keys.keyBindJump) - down(keys.keyBindSneak);
        move(forward, across, vertical);
    }

    private static int down(KeyBinding key) {
        int code = key.getKeyCode();
        return code > 0 && code < Keyboard.KEYBOARD_SIZE && Keyboard.isKeyDown(code) ? 1 : 0;
    }

    void move(int forward, int across, int vertical) {
        camera.lastTickPosX = camera.prevPosX = camera.posX;
        camera.lastTickPosY = camera.prevPosY = camera.posY;
        camera.lastTickPosZ = camera.prevPosZ = camera.posZ;
        if (forward == 0 && across == 0 && vertical == 0) return;
        double yaw = Math.toRadians(camera.rotationYaw);
        double scale = SPEED / Math.sqrt(forward * forward + across * across + vertical * vertical);
        double x = camera.posX + (-Math.sin(yaw) * forward - Math.cos(yaw) * across) * scale;
        double y = camera.posY + vertical * scale;
        double z = camera.posZ + (Math.cos(yaw) * forward - Math.sin(yaw) * across) * scale;
        if (!inRange(x, y, z) || !loaded(position(x, y, z))) return;
        // Keep the eye in open space and use only chunks that the client already has.
        AxisAlignedBB eye = AxisAlignedBB.getBoundingBox(x - .15, y - .15, z - .15, x + .15, y + .15, z + .15);
        if (mc.theWorld.func_147461_a(eye).isEmpty()) camera.setPosition(x, y, z);
    }

    @Override public void handleMouseInput() {
        float sensitivity = mc.gameSettings.mouseSensitivity * .6F + .2F;
        float scale = sensitivity * sensitivity * sensitivity * 8F;
        camera.setAngles(Mouse.getEventDX() * scale, Mouse.getEventDY() * scale * (mc.gameSettings.invertMouse ? -1 : 1));
        camera.rotationYawHead = camera.rotationYaw;
        if (!Mouse.getEventButtonState()) return;
        if (Mouse.getEventButton() == 0) aim();
        else if (Mouse.getEventButton() == 1) confirmPlacement();
    }

    @Override protected void keyTyped(char character, int key) {
        if (key == Keyboard.KEY_ESCAPE) mc.displayGuiScreen(null);
        else if (key == Keyboard.KEY_RETURN || key == Keyboard.KEY_NUMPADENTER) confirmPlacement();
        else if (key == BlueprintClient.rotateLeft.getKeyCode()) blueprint.turnCameraBlueprint(3);
        else if (key == BlueprintClient.rotateRight.getKeyCode()) blueprint.turnCameraBlueprint(1);
        else if (key == Keyboard.KEY_UP) nudge(1, 0, 0);
        else if (key == Keyboard.KEY_DOWN) nudge(-1, 0, 0);
        else if (key == Keyboard.KEY_RIGHT) nudge(0, 1, 0);
        else if (key == Keyboard.KEY_LEFT) nudge(0, -1, 0);
        else if (key == Keyboard.KEY_PRIOR) nudge(0, 0, 1);
        else if (key == Keyboard.KEY_NEXT) nudge(0, 0, -1);
    }

    private void aim() {
        Vec3 eye = Vec3.createVectorHelper(camera.posX, camera.posY, camera.posZ);
        Vec3 look = camera.getLook(1);
        Vec3 end = eye.addVector(look.xCoord * RANGE, look.yCoord * RANGE, look.zCoord * RANGE);
        MovingObjectPosition hit = mc.theWorld.rayTraceBlocks(eye, end);
        BuildPos target = BlueprintClient.adjacent(hit);
        if (target == null) target = position(eye.xCoord + look.xCoord * 3, eye.yCoord + look.yCoord * 3, eye.zCoord + look.zCoord * 3);
        if (!select(target) && anchor == null) select(position(player.posX, player.posY, player.posZ));
    }

    void nudge(int forward, int across, int up) {
        if (anchor == null) return;
        int heading = MathHelper.floor_double(camera.rotationYaw / 90.0 + .5) & 3;
        int dx = heading == 1 ? -1 : heading == 3 ? 1 : 0;
        int dz = heading == 0 ? 1 : heading == 2 ? -1 : 0;
        select(new BuildPos(anchor.x + dx * forward - dz * across, anchor.y + up,
            anchor.z + dz * forward + dx * across));
    }

    boolean select(BuildPos target) {
        if (!valid(target)) return false;
        anchor = target;
        return true;
    }

    private boolean valid(BuildPos target) {
        return target != null && inRange(target.x + .5, target.y + .5, target.z + .5) && loaded(target);
    }

    private boolean inRange(double x, double y, double z) { return player.getDistanceSq(x, y, z) <= RANGE * RANGE; }

    private boolean loaded(BuildPos pos) {
        return pos.y >= 0 && pos.y < mc.theWorld.getHeight() && !mc.theWorld.getChunkFromBlockCoords(pos.x, pos.z).isEmpty();
    }

    private static BuildPos position(double x, double y, double z) {
        return new BuildPos(MathHelper.floor_double(x), MathHelper.floor_double(y), MathHelper.floor_double(z));
    }

    private void confirmPlacement() {
        if (valid(anchor)) blueprint.buildFromCamera(anchor);
    }

    @Override public void drawScreen(int mouseX, int mouseY, float partialTicks) {
        int center = width / 2;
        drawHorizontalLine(center - 4, center + 4, height / 2, 0xfff5d3ff);
        drawVerticalLine(center, height / 2 - 4, height / 2 + 4, 0xfff5d3ff);
        drawCenteredString(fontRendererObj, "Blueprint free camera · " + RANGE + " block range", center, 10, 0xf5d3ff);
        String position = valid(anchor) ? anchor.x + ", " + anchor.y + ", " + anchor.z + "   ·   " + blueprint.angle() + "°" : "Choose an origin in range";
        drawCenteredString(fontRendererObj, blueprint.rotating() ? "Rotating…" : position, center, 23, 0xffffff);
        drawCenteredString(fontRendererObj, "Left-click aim · Arrows move · PgUp/PgDn height", center, 38, 0xf5d3ff);
        String left = GameSettings.getKeyDisplayString(BlueprintClient.rotateLeft.getKeyCode());
        String right = GameSettings.getKeyDisplayString(BlueprintClient.rotateRight.getKeyCode());
        drawCenteredString(fontRendererObj, left + " / " + right + " rotate · Enter build · Esc exit", center, 50, 0xffffff);
    }
}
