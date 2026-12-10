package dev.industrialtechnology.blueprint;

import cpw.mods.fml.common.Loader;
import dev.industrialtechnology.builder.BuildPos;
import dev.industrialtechnology.core.IndustrialTechnology;
import java.util.ArrayList;
import java.util.BitSet;
import java.util.List;
import java.util.Set;
import net.minecraft.block.Block;
import net.minecraft.entity.Entity;
import net.minecraft.entity.player.EntityPlayerMP;
import net.minecraft.init.Blocks;
import net.minecraft.item.ItemStack;
import net.minecraft.server.MinecraftServer;
import net.minecraft.util.AxisAlignedBB;
import net.minecraft.world.World;
import net.minecraftforge.common.util.BlockSnapshot;
import net.minecraftforge.common.util.ForgeDirection;
import net.minecraftforge.event.ForgeEventFactory;

final class BlueprintPlacement {
    static final int MAX_WORK_PER_TICK = 128;
    private static final long TICK_BUDGET_NS = 3_000_000L;

    private enum Phase { CHECK, PLACE, VERIFY, PUBLISH, ROLLBACK, DONE }

    final EntityPlayerMP player;
    final World world;
    final Blueprint blueprint;
    private final ItemStack stick;
    private final BuildPos origin;
    private final ForgeDirection side;
    private final BlueprintMaterials materials;
    private final BlueprintGeometry.Region region;
    private final AxisAlignedBB footprint;
    private final BitSet occupied = new BitSet();
    private final Block[] blocks;
    private final boolean[] spotlights;
    private final BlueprintLighting lighting;
    private final List<BlockSnapshot> snapshots;
    private final boolean hbm;
    private Phase phase = Phase.CHECK;
    private int index;
    private Exception failure;

    BlueprintPlacement(EntityPlayerMP player, ItemStack stick, Blueprint blueprint, BuildPos origin, int side) {
        Set<String> problems = blueprint.problems();
        if (!problems.isEmpty()) throw new IllegalArgumentException(problems.iterator().next());
        this.player = player;
        this.world = player.worldObj;
        this.stick = stick;
        this.blueprint = blueprint;
        this.origin = origin;
        this.side = ForgeDirection.getOrientation(side);
        this.materials = new BlueprintMaterials(player, stick);
        this.region = new BlueprintGeometry.Region(world, origin,
            new BuildPos(origin.x + blueprint.width - 1, origin.y + blueprint.height - 1, origin.z + blueprint.depth - 1));
        this.footprint = AxisAlignedBB.getBoundingBox(origin.x, origin.y, origin.z,
            region.max.x + 1, region.max.y + 1, region.max.z + 1);
        this.snapshots = new ArrayList<>(blueprint.cells());
        this.lighting = new BlueprintLighting(world);
        this.blocks = new Block[blueprint.palette.size()];
        this.spotlights = new boolean[blocks.length];
        boolean machine = false;
        boolean hbmLoaded = Loader.isModLoaded("hbm");
        for (int i = 0; i < blocks.length; i++) {
            Blueprint.State state = blueprint.palette.get(i);
            blocks[i] = state.block();
            spotlights[i] = hbmLoaded && BlueprintHbm.isSpotlight(blocks[i]);
            machine |= hbmPart(state);
        }
        hbm = machine;
        if (hbm && !hbmLoaded) throw new IllegalArgumentException("HBM is needed for this blueprint.");
        for (int i = 0; i < blueprint.layout.length; i += 2) occupied.set(blueprint.layout[i]);
    }

    static void place(EntityPlayerMP player, ItemStack stick, Blueprint blueprint, BuildPos origin, int side)
            throws ReflectiveOperationException {
        BlueprintPlacement build = new BlueprintPlacement(player, stick, blueprint, origin, side);
        if (build.world.captureBlockSnapshots || build.world.restoringBlockSnapshots) {
            throw new IllegalArgumentException("Try again after the current block edit.");
        }
        build.advance(Integer.MAX_VALUE, Long.MAX_VALUE);
        if (build.failure instanceof ReflectiveOperationException) throw (ReflectiveOperationException) build.failure;
        if (build.failure != null) throw (RuntimeException) build.failure;
    }

    void tick() { advance(MAX_WORK_PER_TICK, System.nanoTime() + TICK_BUDGET_NS); }

    void stop() {
        if (phase != Phase.DONE && phase != Phase.PUBLISH && phase != Phase.ROLLBACK) {
            fail(new IllegalArgumentException("Build interrupted. Unfinished blocks were cleared and materials returned."));
        }
        advance(Integer.MAX_VALUE, Long.MAX_VALUE);
    }

    boolean done() { return phase == Phase.DONE; }
    Exception failure() { return failure; }

    boolean contains(World editedWorld, int x, int y, int z) {
        return editedWorld == world && region.contains(x, y, z)
            && occupied.get(((y - origin.y) * blueprint.depth + z - origin.z) * blueprint.width + x - origin.x);
    }

    private void advance(int limit, long deadline) {
        if (done() || world.captureBlockSnapshots || world.restoringBlockSnapshots) return;
        List<Entity> blockers = null;
        for (int work = 0; !done() && work < limit && (work == 0 || System.nanoTime() < deadline); work++) {
            Phase working = phase;
            try {
                if ((phase == Phase.CHECK || phase == Phase.PLACE) && blockers == null) blockers = collisionCandidates();
                switch (phase) {
                    case CHECK: checkNext(blockers); break;
                    case PLACE: placeNext(blockers); break;
                    case VERIFY: verifyNext(); break;
                    case PUBLISH: publishNext(); break;
                    case ROLLBACK: restoreNext(); break;
                    default: break;
                }
            } catch (ReflectiveOperationException | RuntimeException e) {
                if (working == Phase.ROLLBACK || working == Phase.PUBLISH) {
                    IndustrialTechnology.log.error("Could not finish a blueprint block update", e);
                } else {
                    fail(e);
                }
            }
        }
    }

    @SuppressWarnings("unchecked")
    private List<Entity> collisionCandidates() {
        return world.getEntitiesWithinAABBExcludingEntity(null, footprint);
    }

    private void checkNext(List<Entity> blockers) {
        BuildPos pos = blueprint.position(index, origin);
        requireClear(pos, block(index), blockers);
        if (++index == blueprint.cells()) {
            materials.reserve(blueprint.materials());
            synchronizeInventory();
            phase = Phase.PLACE;
            index = 0;
        }
    }

    private void placeNext(List<Entity> blockers) {
        BuildPos pos = blueprint.position(index, origin);
        Block block = block(index);
        requireClear(pos, block, blockers);
        if (spotlights[blueprint.layout[index * 2 + 1]]) lighting.stage(pos);
        int start = world.capturedBlockSnapshots.size();
        boolean oldQuiet = hbm && BlueprintHbm.setQuiet(true);
        world.captureBlockSnapshots = true;
        boolean placed;
        try {
            placed = world.setBlock(pos.x, pos.y, pos.z, block, blueprint.state(index).meta, 3);
        } finally {
            world.captureBlockSnapshots = false;
            if (hbm) BlueprintHbm.setQuiet(oldQuiet);
            int captured = world.capturedBlockSnapshots.size() - start;
            if (captured == 1) {
                snapshots.add(world.capturedBlockSnapshots.remove(start));
            } else if (captured > 1) {
                List<BlockSnapshot> extra = world.capturedBlockSnapshots.subList(start, start + captured);
                snapshots.addAll(extra);
                extra.clear();
            }
        }
        if (!placed || snapshots.size() != index + 1) {
            throw new IllegalArgumentException("A block changed its footprint during placement. Build rolled back.");
        }
        if (++index == blueprint.cells()) {
            phase = Phase.VERIFY;
            index = 0;
        }
    }

    private void verifyNext() throws ReflectiveOperationException {
        BuildPos pos = blueprint.position(index, origin);
        BlockSnapshot snapshot = snapshots.get(index);
        if (snapshot.x != pos.x || snapshot.y != pos.y || snapshot.z != pos.z
                || ForgeEventFactory.onPlayerBlockPlace(player, snapshot, side).isCanceled()) {
            throw new IllegalArgumentException("A protection rule blocked the blueprint. Build rolled back.");
        }
        requireLoaded(pos);
        Blueprint.State state = blueprint.state(index);
        Block block = block(index);
        if (world.getBlock(pos.x, pos.y, pos.z) != block || world.getBlockMetadata(pos.x, pos.y, pos.z) != state.meta) {
            throw new IllegalArgumentException("A block changed during placement. Build rolled back.");
        }
        if (spotlights[blueprint.layout[index * 2 + 1]] && !BlueprintHbm.hasSpotlightSupport(world, block, pos, state.meta)) {
            throw new IllegalArgumentException("The HBM spotlight needs a mounting block at " + pos.x + ", " + pos.y + ", " + pos.z + ".");
        }
        if (hbmPart(state) && !BlueprintHbm.check(region, block, pos.x, pos.y, pos.z, state.role)) {
            throw new IllegalArgumentException("An HBM machine could not reconnect to its copied footprint.");
        }
        if (state.facing >= 0) BlueprintGeometry.applyFacing(world.getTileEntity(pos.x, pos.y, pos.z), state.facing);
        if (++index == blueprint.cells()) {
            phase = Phase.PUBLISH;
            index = 0;
        }
    }

    private void publishNext() {
        BlockSnapshot snapshot = snapshots.get(index++);
        boolean last = index == snapshots.size();
        if (last) phase = Phase.DONE;
        try {
            lighting.publish(snapshot);
            Block placed = world.getBlock(snapshot.x, snapshot.y, snapshot.z);
            world.markAndNotifyBlock(snapshot.x, snapshot.y, snapshot.z, null, snapshot.getReplacedBlock(), placed, 3);
        } finally {
            if (last) lighting.clear();
        }
    }

    private void fail(Exception reason) {
        failure = reason;
        phase = Phase.ROLLBACK;
        index = snapshots.size();
    }

    private void restoreNext() {
        if (index == 0) {
            lighting.clear();
            phase = Phase.DONE;
            materials.refund();
            synchronizeInventory();
            return;
        }
        boolean oldQuiet = hbm && BlueprintHbm.setQuiet(true);
        world.restoringBlockSnapshots = true;
        BlockSnapshot snapshot = snapshots.get(--index);
        try {
            snapshot.restore(true, false);
        } finally {
            lighting.release(snapshot);
            world.restoringBlockSnapshots = false;
            if (hbm) BlueprintHbm.setQuiet(oldQuiet);
        }
    }

    private void synchronizeInventory() {
        player.inventory.markDirty();
        player.inventoryContainer.detectAndSendChanges();
    }

    private Block block(int cell) { return blocks[blueprint.layout[cell * 2 + 1]]; }

    private static boolean hbmPart(Blueprint.State state) {
        return state.role == Blueprint.State.HBM_CORE || state.role == Blueprint.State.HBM_DUMMY;
    }

    private void requireLoaded(BuildPos pos) {
        if (pos.y < 0 || pos.y >= world.getHeight() || Math.abs((long) pos.x) > 29999980 || Math.abs((long) pos.z) > 29999980
                || !world.getChunkProvider().chunkExists(pos.x >> 4, pos.z >> 4)) {
            throw new IllegalArgumentException("Load the entire destination and keep it inside world limits.");
        }
    }

    private void requireClear(BuildPos pos, Block block, List<Entity> blockers) {
        requireLoaded(pos);
        if (world.getBlock(pos.x, pos.y, pos.z) != Blocks.air
                || !world.canMineBlock(player, pos.x, pos.y, pos.z)
                || MinecraftServer.getServer().isBlockProtected(world, pos.x, pos.y, pos.z, player)
                || !player.canPlayerEdit(pos.x, pos.y, pos.z, side.ordinal(), stick)) {
            throw new IllegalArgumentException("Clear or unlock the destination at " + pos.x + ", " + pos.y + ", " + pos.z + ".");
        }
        if (!block.getMaterial().blocksMovement()) return;
        for (Entity entity : blockers) {
            AxisAlignedBB box = entity.boundingBox;
            if (!entity.isDead && entity.preventEntitySpawning
                    && box.maxX > pos.x && box.minX < pos.x + 1
                    && box.maxY > pos.y && box.minY < pos.y + 1
                    && box.maxZ > pos.z && box.minZ < pos.z + 1) {
                throw new IllegalArgumentException("Move out of the blueprint footprint before building.");
            }
        }
    }
}

