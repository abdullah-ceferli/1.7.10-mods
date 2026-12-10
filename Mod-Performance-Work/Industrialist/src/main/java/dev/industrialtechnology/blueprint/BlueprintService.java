package dev.industrialtechnology.blueprint;

import cpw.mods.fml.common.Loader;
import cpw.mods.fml.common.eventhandler.Event;
import cpw.mods.fml.common.eventhandler.EventPriority;
import cpw.mods.fml.common.eventhandler.SubscribeEvent;
import cpw.mods.fml.common.gameevent.PlayerEvent;
import cpw.mods.fml.common.gameevent.TickEvent;
import dev.industrialtechnology.builder.BuildPos;
import dev.industrialtechnology.core.IndustrialTechnology;
import java.io.File;
import java.io.IOException;
import java.util.*;
import net.minecraft.entity.player.EntityPlayerMP;
import net.minecraft.item.ItemStack;
import net.minecraft.nbt.*;
import net.minecraft.server.MinecraftServer;
import net.minecraft.tileentity.TileEntity;
import net.minecraft.util.ChatComponentText;
import net.minecraft.util.MathHelper;
import net.minecraft.world.World;
import net.minecraftforge.common.util.ForgeDirection;
import net.minecraftforge.event.world.BlockEvent;
import net.minecraftforge.event.world.ExplosionEvent;
import net.minecraftforge.event.entity.player.PlayerInteractEvent;
import net.minecraftforge.event.entity.living.LivingDeathEvent;
import net.minecraftforge.event.world.WorldEvent;

public final class BlueprintService {
    private static final Map<UUID, Selection> selections = new HashMap<>();
    private static final Map<UUID, Long> lastShare = new HashMap<>();
    private static BlueprintPlacement build;

    private static final class Selection {
        final World world;
        final String name;
        final Blueprint blueprint;
        final Blueprint[] rotations;
        final EntityPlayerMP player;
        final BlueprintSelection area;
        int quarterTurns;
        boolean freeCamera;
        Selection(EntityPlayerMP player, String name, Blueprint blueprint, BlueprintSelection area) {
            this.player = player; this.world = player.worldObj; this.name = name; this.blueprint = blueprint;
            this.area = area;
            rotations = blueprint == null ? null : new Blueprint[] { blueprint, null, null, null };
        }
        Blueprint placedBlueprint() {
            Blueprint result = rotations[quarterTurns];
            if (result == null) rotations[quarterTurns] = result = BlueprintRotation.turn(blueprint, quarterTurns);
            return result;
        }
    }

    public static void configure(File config) { BlueprintLibrary.configure(config); }
    public static void clear() { selections.clear(); lastShare.clear(); build = null; }

    public static void stop() {
        if (build != null) {
            build.stop();
            build = null;
        }
    }

    private static boolean held(EntityPlayerMP player) {
        ItemStack stack = player.getHeldItem();
        return !player.isDead && stack != null && stack.getItem() == ItemBlueprintStick.item;
    }

    static void air(EntityPlayerMP player) {
        if (!held(player)) return;
        if (building(player)) return;
        run(player, () -> {
            Selection current = selections.get(player.getUniqueID());
            if (current != null && current.world == player.worldObj && current.area != null) {
                boolean ready = current.area.stage() == BlueprintSelection.READY;
                if (ready && !player.isSneaking()) {
                    save(player, current);
                    return;
                }
                if (!ready && player.isSneaking()) {
                    pick(player, current, new BuildPos(MathHelper.floor_double(player.posX),
                        MathHelper.floor_double(player.boundingBox.minY), MathHelper.floor_double(player.posZ)), false);
                    return;
                }
            }
            openLibrary(player);
        });
    }

    static void command(EntityPlayerMP player, int action, String text) {
        if (!held(player) || player.playerNetServerHandler == null) return;
        if (building(player)) return;
        run(player, () -> {
            if (action == BlueprintPackets.LIBRARY) {
                openLibrary(player);
            } else if (action == BlueprintPackets.ADD || action == BlueprintPackets.ADD_BASE_TOP) {
                String name = Blueprint.validName(text);
                BlueprintSelection area = new BlueprintSelection(action == BlueprintPackets.ADD_BASE_TOP);
                selections.put(player.getUniqueID(), new Selection(player, name, null, area));
                sendArea(player, area);
                message(player, "Sneak-click a block face to select the adjacent space, or sneak-click air to mark your feet.");
            } else if (action == BlueprintPackets.DELETE) {
                if (BlueprintLibrary.delete(player.getUniqueID(), UUID.fromString(text))) message(player, "Blueprint deleted.");
                openLibrary(player);
            } else if (action == BlueprintPackets.RECIPIENTS) {
                recipients(player, BlueprintLibrary.read(player.getUniqueID(), UUID.fromString(text)), "");
            } else if (action == BlueprintPackets.SEND_COPY) {
                sendCopy(player, text);
            } else if (action == BlueprintPackets.INBOX) {
                inbox(player, "");
            } else if (action == BlueprintPackets.ACCEPT) {
                try {
                    Blueprint accepted = BlueprintSharing.accept(player.getUniqueID(), UUID.fromString(text));
                    message(player, "Added " + accepted.name + " to your blueprint library.");
                    openLibrary(player);
                } catch (IllegalArgumentException e) {
                    inbox(player, e.getMessage());
                }
            } else if (action == BlueprintPackets.DECLINE) {
                BlueprintSharing.decline(player.getUniqueID(), UUID.fromString(text));
                inbox(player, "Offer declined.");
            } else if (action == BlueprintPackets.CANCEL_PREVIEW) {
                Selection current = selections.get(player.getUniqueID());
                if (current != null && current.freeCamera) selections.remove(player.getUniqueID());
            } else if (action == BlueprintPackets.FREE_BUILD) {
                placeFromCamera(player, text);
            } else if (action == BlueprintPackets.ROTATE) {
                Selection current = selections.get(player.getUniqueID());
                if (current == null || current.world != player.worldObj || current.blueprint == null) {
                    BlueprintPackets.send(player, view("Idle"));
                    return;
                }
                int step = "1".equals(text) ? 1 : "2".equals(text) ? 2 : "3".equals(text) ? 3 : 0;
                current.quarterTurns = (current.quarterTurns + step + 4) & 3;
                sendPlacementPreview(player, current);
            } else {
                Blueprint blueprint = BlueprintLibrary.read(player.getUniqueID(), UUID.fromString(text));
                if (action == BlueprintPackets.DETAIL) detail(player, blueprint);
                else if (action == BlueprintPackets.PREVIEW || action == BlueprintPackets.FREE_PREVIEW) {
                    if (!blueprint.problems().isEmpty()) throw new IllegalArgumentException(blueprint.problems().iterator().next());
                    Selection next = new Selection(player, null, blueprint, null);
                    next.freeCamera = action == BlueprintPackets.FREE_PREVIEW;
                    selections.put(player.getUniqueID(), next);
                    sendPlacementPreview(player, next);
                    if (!next.freeCamera) {
                        message(player, "Aim at a block face to position the preview. Right-click to build, or right-click air to cancel.");
                    }
                }
            }
        });
    }

    @SubscribeEvent(priority = EventPriority.HIGHEST)
    public void guardInteraction(PlayerInteractEvent event) {
        if (build != null && !event.world.isRemote && build.contains(event.world, event.x, event.y, event.z)) {
            event.setCanceled(true);
        }
    }

    @SubscribeEvent(priority = EventPriority.HIGHEST)
    public void guardBreaking(BlockEvent.BreakEvent event) {
        if (build != null && build.contains(event.world, event.x, event.y, event.z)) event.setCanceled(true);
    }

    @SubscribeEvent
    public void guardExplosion(ExplosionEvent.Detonate event) {
        if (build != null && event.world == build.world) {
            event.getAffectedBlocks().removeIf(pos -> build.contains(event.world, pos.chunkPosX, pos.chunkPosY, pos.chunkPosZ));
        }
    }

    @SubscribeEvent(priority = EventPriority.LOWEST)
    public void click(PlayerInteractEvent event) {
        if (event.world.isRemote || event.action != PlayerInteractEvent.Action.RIGHT_CLICK_BLOCK
                || !(event.entityPlayer instanceof EntityPlayerMP) || event.useItem == Event.Result.DENY
                || event.useBlock == Event.Result.DENY) return;
        EntityPlayerMP player = (EntityPlayerMP) event.entityPlayer;
        if (!held(player)) return;
        event.setCanceled(true);
        int x = event.x, y = event.y, z = event.z;
        if (event.face < 0 || event.face > 5 || y < 0 || y >= event.world.getHeight()
                || player.getDistanceSq(x + .5, y + .5, z + .5) > 64
                || !event.world.getChunkProvider().chunkExists(x >> 4, z >> 4)) return;
        run(player, () -> {
            Selection selection = selections.get(player.getUniqueID());
            if (selection == null || selection.world != event.world) {
                if (player.isSneaking() && Loader.isModLoaded("appliedenergistics2")) {
                    TileEntity tile = event.world.getTileEntity(x, y, z);
                    if (BlueprintME.interfaceBlock(tile)) {
                        BlueprintME.bind(player, player.getHeldItem(), x, y, z);
                        message(player, "Linked to the ME Interface.");
                        return;
                    }
                }
                air(player);
            } else if (selection.blueprint != null) {
                if (selection.freeCamera) return;
                ForgeDirection side = ForgeDirection.getOrientation(event.face);
                BuildPos origin = new BuildPos(x + side.offsetX, y + side.offsetY, z + side.offsetZ);
                startPlacement(player, selection, origin, event.face);
            } else {
                boolean adjacent = player.isSneaking();
                pick(player, selection, BlueprintSelection.point(x, y, z, event.face, adjacent), adjacent);
            }
        });
    }

    private static void placeFromCamera(EntityPlayerMP player, String text) throws IOException, ReflectiveOperationException {
        Selection selection = selections.get(player.getUniqueID());
        if (selection == null || !selection.freeCamera || selection.world != player.worldObj || selection.blueprint == null) {
            BlueprintPackets.send(player, view("Idle"));
            return;
        }
        String[] fields = text.split(",", -1);
        if (fields.length != 4) throw new IllegalArgumentException("Invalid free-camera position.");
        BuildPos origin = new BuildPos(Integer.parseInt(fields[0]), Integer.parseInt(fields[1]), Integer.parseInt(fields[2]));
        if (Integer.parseInt(fields[3]) != selection.quarterTurns * 90) {
            sendPlacementPreview(player, selection);
            throw new IllegalArgumentException("The blueprint is still rotating. Try building again.");
        }
        if (player.getDistanceSq(origin.x + .5, origin.y + .5, origin.z + .5)
                    > BlueprintPackets.FREE_RANGE * BlueprintPackets.FREE_RANGE
                || origin.y < 0 || origin.y >= selection.world.getHeight()
                || !selection.world.getChunkProvider().chunkExists(origin.x >> 4, origin.z >> 4)) {
            throw new IllegalArgumentException("Put the build origin within " + BlueprintPackets.FREE_RANGE
                + " blocks of your player and inside loaded terrain.");
        }
        startPlacement(player, selection, origin, ForgeDirection.UP.ordinal());
    }

    private static void startPlacement(EntityPlayerMP player, Selection selection, BuildPos origin, int side)
            throws IOException, ReflectiveOperationException {
        if (build != null) {
            message(player, "A blueprint is already building. Try again when it finishes.");
            return;
        }
        Blueprint blueprint = selection.placedBlueprint();
        if (blueprint.cells() <= 32) {
            BlueprintPlacement.place(player, player.getHeldItem(), blueprint, origin, side);
            completed(player, blueprint);
        } else {
            build = new BlueprintPlacement(player, player.getHeldItem(), blueprint, origin, side);
            selections.remove(player.getUniqueID());
            BlueprintPackets.send(player, view("Idle"));
            message(player, "Checking " + blueprint.cells() + " blocks and materials.");
        }
    }

    private static void pick(EntityPlayerMP player, Selection selection, BuildPos point, boolean adjust) throws IOException {
        if (point.y < 0 || point.y >= selection.world.getHeight()
                || !selection.world.getChunkProvider().chunkExists(point.x >> 4, point.z >> 4)) {
            throw new IllegalArgumentException("Pick a point in the loaded world.");
        }
        if (selection.area.choose(point, adjust)) save(player, selection);
        else sendArea(player, selection.area);
    }

    private static void save(EntityPlayerMP player, Selection selection) throws IOException {
        Blueprint blueprint = BlueprintGeometry.capture(selection.world, selection.area.first(),
            selection.area.opposite(null), selection.name);
        BlueprintLibrary.add(player.getUniqueID(), blueprint);
        openLibrary(player);
    }

    private static void sendArea(EntityPlayerMP player, BlueprintSelection area) throws IOException {
        NBTTagCompound view = view("Capture");
        view.setTag("Area", area.write());
        BlueprintPackets.send(player, view);
    }

    private static void sendPlacementPreview(EntityPlayerMP player, Selection selection) throws IOException {
        NBTTagCompound view = view("Preview");
        view.setInteger("Dimension", selection.world.provider.dimensionId);
        view.setInteger("Rotation", selection.quarterTurns * 90);
        view.setBoolean("FreeCamera", selection.freeCamera);
        view.setTag("Building", rendering(selection.placedBlueprint(), 4096));
        BlueprintPackets.send(player, view);
    }

    private static void openLibrary(EntityPlayerMP player) throws IOException {
        selections.remove(player.getUniqueID());
        library(player);
    }

    private static void library(EntityPlayerMP player) throws IOException {
        NBTTagCompound view = view("Library");
        view.setInteger("Inbox", BlueprintSharing.count(player.getUniqueID()));
        NBTTagList entries = new NBTTagList();
        List<Blueprint> saved = BlueprintLibrary.list(player.getUniqueID());
        int previewLimit = Math.min(640, 7680 / Math.max(1, saved.size()));
        for (Blueprint blueprint : saved) entries.appendTag(rendering(blueprint, previewLimit));
        view.setTag("Buildings", entries);
        BlueprintPackets.send(player, view);
    }

    private static void sendCopy(EntityPlayerMP player, String text) throws IOException {
        if (text.length() != 73 || text.charAt(36) != '/') throw new IllegalArgumentException("Invalid blueprint share.");
        UUID owner = player.getUniqueID();
        long now = System.nanoTime();
        Long last = lastShare.get(owner);
        if (last != null && now - last < 1_000_000_000L) return;
        lastShare.put(owner, now);
        Blueprint blueprint = BlueprintLibrary.read(owner, UUID.fromString(text.substring(0, 36)));
        UUID target = UUID.fromString(text.substring(37));
        for (EntityPlayerMP recipient : onlineRecipients(player)) {
            if (!recipient.getUniqueID().equals(target)) continue;
            try {
                BlueprintSharing.send(owner, player.getCommandSenderName(), target, blueprint);
                message(recipient, player.getCommandSenderName() + " sent you a blueprint. Open the Purple Stick inbox to review.");
                recipients(player, blueprint, "Copy sent to " + recipient.getCommandSenderName() + ".");
            } catch (IllegalArgumentException e) {
                recipients(player, blueprint, e.getMessage());
            }
            return;
        }
        recipients(player, blueprint, "That player is no longer online.");
    }

    private static void recipients(EntityPlayerMP player, Blueprint blueprint, String status) throws IOException {
        NBTTagCompound view = view("Recipients");
        view.setString("Blueprint", blueprint.id.toString());
        view.setString("Name", blueprint.name);
        view.setString("Status", status);
        NBTTagList rows = new NBTTagList();
        for (EntityPlayerMP recipient : onlineRecipients(player)) {
            NBTTagCompound row = new NBTTagCompound();
            row.setString("Id", recipient.getUniqueID().toString());
            row.setString("Name", recipient.getCommandSenderName());
            rows.appendTag(row);
        }
        view.setTag("Rows", rows);
        BlueprintPackets.send(player, view);
    }

    private static List<EntityPlayerMP> onlineRecipients(EntityPlayerMP player) {
        List<EntityPlayerMP> recipients = new ArrayList<>();
        for (Object online : MinecraftServer.getServer().getConfigurationManager().playerEntityList) {
            EntityPlayerMP candidate = (EntityPlayerMP) online;
            if (candidate.playerNetServerHandler != null && !player.getUniqueID().equals(candidate.getUniqueID())) {
                recipients.add(candidate);
            }
        }
        recipients.sort(Comparator.comparing(EntityPlayerMP::getCommandSenderName, String.CASE_INSENSITIVE_ORDER));
        return recipients;
    }

    private static void inbox(EntityPlayerMP player, String status) throws IOException {
        NBTTagCompound view = view("Inbox");
        view.setString("Status", status);
        NBTTagList rows = new NBTTagList();
        for (BlueprintSharing.Offer offer : BlueprintSharing.list(player.getUniqueID())) {
            NBTTagCompound row = new NBTTagCompound();
            row.setString("Id", offer.id.toString());
            row.setString("Name", offer.name);
            row.setString("Sender", offer.sender);
            rows.appendTag(row);
        }
        view.setTag("Rows", rows);
        BlueprintPackets.send(player, view);
    }

    private static void detail(EntityPlayerMP player, Blueprint blueprint) throws IOException {
        NBTTagCompound view = view("Detail");
        view.setTag("Building", rendering(blueprint, 1024));
        BlueprintMaterials sources = new BlueprintMaterials(player, player.getHeldItem());
        NBTTagList materials = new NBTTagList();
        boolean ready = blueprint.problems().isEmpty();
        for (Map.Entry<Blueprint.Material, Integer> entry : blueprint.materials().entrySet()) {
            Blueprint.Material material = entry.getKey();
            int need = entry.getValue(), have = sources.carried(material), me = sources.inME(material, Integer.MAX_VALUE);
            NBTTagCompound row = new NBTTagCompound();
            row.setString("Item", material.item);
            row.setInteger("Damage", material.damage);
            row.setInteger("Need", need);
            row.setInteger("Have", have);
            row.setInteger("ME", me);
            materials.appendTag(row);
            if (!player.capabilities.isCreativeMode && (long) have + me < need) ready = false;
        }
        view.setTag("Materials", materials);
        view.setBoolean("Ready", ready);
        view.setBoolean("Creative", player.capabilities.isCreativeMode);
        view.setBoolean("Linked", sources.linked());
        NBTTagList problems = new NBTTagList();
        for (String problem : blueprint.problems()) problems.appendTag(new NBTTagString(problem));
        view.setTag("Problems", problems);
        BlueprintPackets.send(player, view);
    }

    static NBTTagCompound rendering(Blueprint blueprint, int limit) {
        NBTTagCompound tag = blueprint.header();
        tag.setInteger("Count", blueprint.cells());
        tag.setBoolean("Unavailable", !blueprint.problems().isEmpty());
        int[] positions = blueprint.layout.clone();
        int step = 1;
        while (positions.length > limit * 2) positions = groupPreviewCells(blueprint, ++step);
        tag.setInteger("Step", step);
        NBTTagList palette = new NBTTagList();
        int[] known = new int[blueprint.palette.size()];
        Arrays.fill(known, -1);
        for (int i = 1; i < positions.length; i += 2) {
            int state = positions[i];
            int renderId = known[state];
            if (renderId < 0) {
                renderId = palette.tagCount();
                known[state] = renderId;
                Blueprint.State entry = blueprint.palette.get(state);
                NBTTagCompound appearance = new NBTTagCompound();
                appearance.setString("Block", entry.block);
                appearance.setInteger("Meta", entry.meta);
                appearance.setBoolean("Dummy", entry.role == Blueprint.State.HBM_DUMMY);
                palette.appendTag(appearance);
            }
            positions[i] = renderId;
        }
        tag.setTag("Palette", palette);
        tag.setIntArray("Points", positions);
        return tag;
    }

    private static int[] groupPreviewCells(Blueprint blueprint, int step) {
        int width = (blueprint.width + step - 1) / step, height = (blueprint.height + step - 1) / step;
        int depth = (blueprint.depth + step - 1) / step;
        int[] occupied = new int[width * height * depth];
        int count = 0;
        for (int i = 0; i < blueprint.layout.length; i += 2) {
            int cell = blueprint.layout[i], state = blueprint.layout[i + 1];
            int x = cell % blueprint.width, y = cell / (blueprint.width * blueprint.depth);
            int z = cell / blueprint.width % blueprint.depth;
            int position = ((y / step) * depth + z / step) * width + x / step;
            int previous = occupied[position];
            if (previous == 0) count++;
            // Prefer a visible machine core to an invisible HBM placeholder in the same preview cell.
            if (previous == 0 || blueprint.palette.get(state).role != Blueprint.State.HBM_DUMMY) {
                occupied[position] = state + 1;
            }
        }
        int[] result = new int[count * 2];
        int out = 0;
        for (int cell = 0; cell < occupied.length; cell++) {
            if (occupied[cell] == 0) continue;
            result[out++] = cell;
            result[out++] = occupied[cell] - 1;
        }
        return result;
    }
    private static NBTTagCompound view(String kind) {
        NBTTagCompound data = new NBTTagCompound();
        data.setString("Kind", kind);
        return data;
    }

    @SubscribeEvent public void logout(PlayerEvent.PlayerLoggedOutEvent event) {
        if (build != null && build.player == event.player) stop();
        if (!event.player.worldObj.isRemote) {
            selections.remove(event.player.getUniqueID());
            lastShare.remove(event.player.getUniqueID());
        }
    }

    @SubscribeEvent(priority = EventPriority.LOWEST)
    public void death(LivingDeathEvent event) {
        if (build != null && build.player == event.entityLiving) stop();
    }

    @SubscribeEvent public void unload(WorldEvent.Unload event) {
        if (build != null && build.world == event.world) stop();
        if (!event.world.isRemote) selections.values().removeIf(selection -> selection.world == event.world);
    }

    @SubscribeEvent public void tick(TickEvent.ServerTickEvent event) {
        if (event.phase == TickEvent.Phase.END) {
            selections.values().removeIf(selection -> selection.world != selection.player.worldObj || !held(selection.player));
            if (build == null) return;
            if (build.player.worldObj != build.world || build.player.isDead) build.stop();
            else build.tick();
            if (build.done()) {
                BlueprintPlacement finished = build;
                build = null;
                finish(finished);
            }
        }
    }

    private static boolean building(EntityPlayerMP player) {
        if (build == null || build.player != player) return false;
        message(player, "Your blueprint is still building.");
        return true;
    }

    private static void finish(BlueprintPlacement finished) {
        run(finished.player, () -> {
            Exception failure = finished.failure();
            if (failure == null) {
                completed(finished.player, finished.blueprint);
            } else {
                selections.remove(finished.player.getUniqueID());
                if (failure instanceof ReflectiveOperationException) throw (ReflectiveOperationException) failure;
                throw (RuntimeException) failure;
            }
        });
    }

    private static void completed(EntityPlayerMP player, Blueprint blueprint) throws IOException {
        selections.remove(player.getUniqueID());
        message(player, "Built " + blueprint.name + " (" + blueprint.cells() + " blocks).");
        BlueprintPackets.send(player, view("Idle"));
    }

    private static void message(EntityPlayerMP player, String text) {
        player.addChatMessage(new ChatComponentText("Blueprint Stick: " + text));
    }

    private interface Operation { void run() throws IOException, ReflectiveOperationException; }
    private static void run(EntityPlayerMP player, Operation operation) {
        try {
            operation.run();
        } catch (IllegalArgumentException e) {
            message(player, e.getMessage());
        } catch (IOException | ReflectiveOperationException | RuntimeException e) {
            IndustrialTechnology.log.error("Blueprint operation failed", e);
            message(player, "Blueprint operation failed. Check the server log.");
        }
    }
}
