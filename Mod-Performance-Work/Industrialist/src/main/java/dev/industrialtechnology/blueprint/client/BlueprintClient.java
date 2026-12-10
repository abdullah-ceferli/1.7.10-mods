package dev.industrialtechnology.blueprint.client;

import cpw.mods.fml.common.FMLCommonHandler;
import cpw.mods.fml.client.registry.ClientRegistry;
import cpw.mods.fml.common.eventhandler.EventPriority;
import cpw.mods.fml.common.eventhandler.SubscribeEvent;
import cpw.mods.fml.common.gameevent.TickEvent;
import dev.industrialtechnology.blueprint.Blueprint;
import dev.industrialtechnology.blueprint.BlueprintPackets;
import dev.industrialtechnology.blueprint.BlueprintSelection;
import dev.industrialtechnology.blueprint.ItemBlueprintStick;
import dev.industrialtechnology.builder.BuildPos;
import dev.industrialtechnology.core.IndustrialTechnology;
import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.util.concurrent.ConcurrentLinkedQueue;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.RenderGlobal;
import net.minecraft.client.settings.GameSettings;
import net.minecraft.client.settings.KeyBinding;
import net.minecraft.entity.Entity;
import net.minecraft.item.ItemStack;
import net.minecraft.nbt.NBTTagCompound;
import net.minecraft.util.AxisAlignedBB;
import net.minecraft.util.MathHelper;
import net.minecraft.util.MovingObjectPosition;
import net.minecraft.world.World;
import net.minecraftforge.client.event.RenderWorldLastEvent;
import net.minecraftforge.client.event.RenderGameOverlayEvent;
import net.minecraftforge.client.event.RenderHandEvent;
import net.minecraftforge.client.event.RenderPlayerEvent;
import net.minecraftforge.common.MinecraftForge;
import net.minecraftforge.common.util.ForgeDirection;
import net.minecraftforge.event.entity.player.PlayerInteractEvent;
import org.lwjgl.input.Keyboard;
import org.lwjgl.opengl.GL11;

public final class BlueprintClient {
    private static final BlueprintClient instance = new BlueprintClient();
    static final KeyBinding rotateLeft = new KeyBinding("key.industrialtech.blueprint_rotate_left", Keyboard.KEY_LBRACKET,
        "key.categories.industrialtech");
    static final KeyBinding rotateRight = new KeyBinding("key.industrialtech.blueprint_rotate_right", Keyboard.KEY_RBRACKET,
        "key.categories.industrialtech");
    private final ConcurrentLinkedQueue<BlueprintPackets.View> incoming = new ConcurrentLinkedQueue<>();
    private ByteArrayOutputStream assembly;
    private int revision, next;
    private BlueprintPreview preview;
    private BlueprintSelection area;
    private BlueprintCamera cameraScreen;
    private World viewWorld;
    private int angle, queuedTurns;
    private boolean rotationPending;

    public static void install() {
        ClientRegistry.registerKeyBinding(rotateLeft);
        ClientRegistry.registerKeyBinding(rotateRight);
        FMLCommonHandler.instance().bus().register(instance);
        MinecraftForge.EVENT_BUS.register(instance);
    }

    public static void receive(BlueprintPackets.View view) { instance.incoming.offer(view); }

    public static void send(int action, String text) {
        IndustrialTechnology.network.sendToServer(new BlueprintPackets.Command(action, text));
    }

    private static boolean held(Minecraft mc) {
        ItemStack stack = mc.thePlayer == null ? null : mc.thePlayer.getHeldItem();
        return stack != null && stack.getItem() == ItemBlueprintStick.item;
    }

    @SubscribeEvent public void tick(TickEvent.ClientTickEvent event) {
        if (event.phase != TickEvent.Phase.END) return;
        Minecraft minecraft = Minecraft.getMinecraft();
        if (!held(minecraft) || viewWorld != minecraft.theWorld) {
            closeCamera(minecraft);
            preview = null;
            area = null;
            rotationPending = false;
            queuedTurns = 0;
            viewWorld = minecraft.theWorld;
        }
        BlueprintPackets.View part;
        while ((part = incoming.poll()) != null) {
            if (part.part == 0) {
                assembly = new ByteArrayOutputStream();
                revision = part.revision;
                next = 0;
            }
            if (assembly == null || part.revision != revision || part.part != next) continue;
            next++;
            assembly.write(part.data, 0, part.data.length);
            if (next == part.parts) {
                try {
                    if (held(minecraft)) display(minecraft, BlueprintPackets.decode(assembly.toByteArray()));
                } catch (IOException | RuntimeException e) {
                    IndustrialTechnology.log.error("Could not read blueprint screen", e);
                } finally {
                    assembly = null;
                }
            }
        }
        boolean left = rotateLeft.isPressed(), right = rotateRight.isPressed();
        if (preview == null || (minecraft.currentScreen != null && minecraft.currentScreen != cameraScreen)) return;
        if (cameraScreen == null) queuedTurns = (queuedTurns + (left ? 3 : 0) + (right ? 1 : 0)) & 3;
        if (queuedTurns != 0 && !rotationPending) {
            send(BlueprintPackets.ROTATE, Integer.toString(queuedTurns));
            queuedTurns = 0;
            rotationPending = true;
        }
    }

    private void display(Minecraft minecraft, NBTTagCompound tag) {
        String kind = tag.getString("Kind");
        rotationPending = false;
        area = "Capture".equals(kind) ? BlueprintSelection.read(tag.getCompoundTag("Area")) : null;
        if ("Preview".equals(kind)) {
            if (minecraft.theWorld == null || minecraft.theWorld.provider.dimensionId != tag.getInteger("Dimension")) return;
            angle = tag.getInteger("Rotation");
            preview = new BlueprintPreview(tag.getCompoundTag("Building"));
            if (tag.getBoolean("FreeCamera")) {
                if (cameraScreen == null) {
                    cameraScreen = new BlueprintCamera(this);
                    minecraft.displayGuiScreen(cameraScreen);
                }
            } else {
                closeCamera(minecraft);
                if (minecraft.currentScreen instanceof GuiBlueprint) minecraft.displayGuiScreen(null);
            }
        } else {
            closeCamera(minecraft);
            preview = null;
            queuedTurns = 0;
            if ("Library".equals(kind) || "Detail".equals(kind)) minecraft.displayGuiScreen(new GuiBlueprint(tag));
            else if ("Inbox".equals(kind) || "Recipients".equals(kind)) minecraft.displayGuiScreen(new GuiBlueprintSharing(tag));
            else if (minecraft.currentScreen instanceof GuiBlueprint || minecraft.currentScreen instanceof GuiBlueprintSharing) {
                minecraft.displayGuiScreen(null);
            }
        }
    }

    private void closeCamera(Minecraft mc) {
        if (cameraScreen != null && mc.currentScreen == cameraScreen) {
            cameraScreen.serverClosed();
            mc.displayGuiScreen(null);
        }
    }

    void cameraClosed(BlueprintCamera closed, boolean cancel) {
        if (closed != cameraScreen) return;
        cameraScreen = null;
        if (cancel) {
            preview = null;
            queuedTurns = 0;
            rotationPending = false;
            if (held(Minecraft.getMinecraft())) send(BlueprintPackets.CANCEL_PREVIEW, "");
        }
    }

    void turnCameraBlueprint(int quarterTurns) {
        queuedTurns = (queuedTurns + quarterTurns) & 3;
    }

    boolean rotating() { return rotationPending || queuedTurns != 0; }

    int angle() { return angle; }

    void buildFromCamera(BuildPos origin) {
        if (!rotating()) send(BlueprintPackets.FREE_BUILD, origin.x + "," + origin.y + "," + origin.z + "," + angle);
    }

    @SubscribeEvent public void hideFreeCameraPlayer(RenderPlayerEvent.Pre event) {
        Minecraft minecraft = Minecraft.getMinecraft();
        if (cameraScreen != null && minecraft.currentScreen == cameraScreen && event.entityPlayer == minecraft.thePlayer) {
            event.setCanceled(true);
        }
    }

    @SubscribeEvent public void hideFreeCameraHand(RenderHandEvent event) {
        if (cameraScreen != null && Minecraft.getMinecraft().currentScreen == cameraScreen) event.setCanceled(true);
    }

    @SubscribeEvent(priority = EventPriority.HIGHEST)
    public void waitForRotation(PlayerInteractEvent event) {
        if (event.world.isRemote && (rotationPending || queuedTurns != 0)
                && event.entityPlayer == Minecraft.getMinecraft().thePlayer
                && event.action != PlayerInteractEvent.Action.LEFT_CLICK_BLOCK) {
            event.setCanceled(true);
        }
    }

    @SubscribeEvent public void render(RenderWorldLastEvent event) {
        Minecraft minecraft = Minecraft.getMinecraft();
        if ((preview == null && area == null) || !held(minecraft)
                || (minecraft.currentScreen != null && minecraft.currentScreen != cameraScreen)) return;
        Entity camera = minecraft.renderViewEntity;
        if (camera == null) return;
        float tick = event.partialTicks;
        double cx = camera.lastTickPosX + (camera.posX - camera.lastTickPosX) * tick;
        double cy = camera.lastTickPosY + (camera.posY - camera.lastTickPosY) * tick;
        double cz = camera.lastTickPosZ + (camera.posZ - camera.lastTickPosZ) * tick;
        if (area != null) {
            BuildPos cursor = aimed(minecraft);
            BuildPos first = area.first() == null ? cursor : area.first();
            BuildPos end = area.opposite(cursor);
            if (first != null && end != null) drawSelection(first, end, cx, cy, cz);
            return;
        }
        BuildPos origin = cameraScreen == null ? adjacent(minecraft.objectMouseOver) : cameraScreen.anchor();
        if (origin == null) return;
        GL11.glPushAttrib(GL11.GL_ALL_ATTRIB_BITS);
        GL11.glPushMatrix();
        try {
            GL11.glTranslated(origin.x - cx, origin.y - cy, origin.z - cz);
            preview.mesh(.39f);
            GL11.glDisable(GL11.GL_TEXTURE_2D);
            GL11.glLineWidth(2);
            GL11.glColor4f(.72f, .46f, 1, .9f);
            RenderGlobal.drawOutlinedBoundingBox(AxisAlignedBB.getBoundingBox(0, 0, 0,
                preview.width, preview.height, preview.depth), -1);
        } finally {
            GL11.glPopMatrix();
            GL11.glPopAttrib();
        }
    }

    static BuildPos adjacent(MovingObjectPosition hit) {
        if (hit == null || hit.typeOfHit != MovingObjectPosition.MovingObjectType.BLOCK) return null;
        ForgeDirection face = ForgeDirection.getOrientation(hit.sideHit);
        return new BuildPos(hit.blockX + face.offsetX, hit.blockY + face.offsetY, hit.blockZ + face.offsetZ);
    }

    @SubscribeEvent public void hud(RenderGameOverlayEvent.Post event) {
        Minecraft mc = Minecraft.getMinecraft();
        if (event.type != RenderGameOverlayEvent.ElementType.ALL || (area == null && preview == null)
                || !held(mc) || mc.currentScreen != null) return;
        int center = event.resolution.getScaledWidth() / 2;
        int top = 26;
        if (preview != null) {
            String instruction = rotationPending ? "Rotating blueprint…" :
                GameSettings.getKeyDisplayString(rotateLeft.getKeyCode()) + " Rotate left   "
                    + GameSettings.getKeyDisplayString(rotateRight.getKeyCode()) + " Rotate right   |   " + angle + "°";
            mc.fontRenderer.drawStringWithShadow(instruction, center - mc.fontRenderer.getStringWidth(instruction) / 2, top, 0xf5d3ff);
            return;
        }
        String instruction = area.instruction();
        BuildPos first = area.first(), end = area.opposite(aimed(mc));
        mc.fontRenderer.drawStringWithShadow(instruction, center - mc.fontRenderer.getStringWidth(instruction) / 2, top, 0xf5d3ff);
        if (first != null && end != null) {
            int w = Math.abs(first.x - end.x) + 1, h = Math.abs(first.y - end.y) + 1, d = Math.abs(first.z - end.z) + 1;
            String size = w + " × " + h + " × " + d;
            mc.fontRenderer.drawStringWithShadow(size, center - mc.fontRenderer.getStringWidth(size) / 2, top + 11,
                Blueprint.fits(w, h, d) ? 0xffffff : 0xffaaa0);
        }
    }

    private static BuildPos aimed(Minecraft mc) {
        boolean adjacent = mc.thePlayer.isSneaking();
        MovingObjectPosition hit = mc.objectMouseOver;
        if (hit != null && hit.typeOfHit == MovingObjectPosition.MovingObjectType.BLOCK) {
            return BlueprintSelection.point(hit.blockX, hit.blockY, hit.blockZ, hit.sideHit, adjacent);
        }
        return adjacent ? new BuildPos(MathHelper.floor_double(mc.thePlayer.posX),
            MathHelper.floor_double(mc.thePlayer.boundingBox.minY), MathHelper.floor_double(mc.thePlayer.posZ)) : null;
    }

    private static void drawSelection(BuildPos a, BuildPos b, double cx, double cy, double cz) {
        GL11.glPushAttrib(GL11.GL_ALL_ATTRIB_BITS);
        try {
            GL11.glDisable(GL11.GL_TEXTURE_2D);
            GL11.glDisable(GL11.GL_DEPTH_TEST);
            GL11.glDepthMask(false);
            GL11.glEnable(GL11.GL_BLEND);
            GL11.glBlendFunc(GL11.GL_SRC_ALPHA, GL11.GL_ONE_MINUS_SRC_ALPHA);
            GL11.glColor4f(.76f, .5f, 1f, .8f);
            GL11.glLineWidth(2f);
            RenderGlobal.drawOutlinedBoundingBox(AxisAlignedBB.getBoundingBox(
                Math.min(a.x, b.x) - cx, Math.min(a.y, b.y) - cy, Math.min(a.z, b.z) - cz,
                Math.max(a.x, b.x) + 1 - cx, Math.max(a.y, b.y) + 1 - cy, Math.max(a.z, b.z) + 1 - cz), -1);
        } finally {
            GL11.glPopAttrib();
        }
    }

    private BlueprintClient() {}
}
