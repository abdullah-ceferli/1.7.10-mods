package dev.industrialtechnology.blueprint;

import com.hbm.blocks.ModBlocks;
import cpw.mods.fml.common.eventhandler.SubscribeEvent;
import dev.industrialtechnology.builder.BuildPos;
import java.util.Arrays;
import java.util.List;
import java.util.Map;
import java.util.TreeMap;
import java.util.UUID;
import net.minecraft.block.Block;
import net.minecraft.init.Blocks;
import net.minecraft.item.Item;
import net.minecraft.item.ItemStack;
import net.minecraft.world.WorldServer;
import net.minecraftforge.common.MinecraftForge;
import net.minecraftforge.common.util.ForgeDirection;
import net.minecraftforge.event.world.BlockEvent;

public final class BlueprintSpotlightChecks {
    private static final int EAST = ForgeDirection.EAST.ordinal() << 1;
    private static final int WEST = ForgeDirection.WEST.ordinal() << 1;
    private static final int SOUTH = ForgeDirection.SOUTH.ordinal() << 1;
    private static final BuildPos METRO = new BuildPos(416, 90, 384);

    private BlueprintSpotlightChecks() {}

    public static void captureAndRotate(WorldServer world, BlueprintNativeChecks checks) {
        int x = 337, y = 90, z = 365;
        world.getChunkFromChunkCoords(x >> 4, z >> 4);
        world.setBlock(x, y, z, Blocks.stone);
        world.setBlock(x + 1, y, z, ModBlocks.spotlight_incandescent, EAST, 3);
        check(world.getBlock(x + 2, y, z) == ModBlocks.spotlight_beam, "real source lamp did not emit a beam");
        Blueprint lamp = BlueprintGeometry.capture(world, new BuildPos(x, y, z), new BuildPos(x + 2, y, z), "Cage lamp");
        check(lamp.cells() == 2 && lamp.materials().size() == 2, "the generated beam entered the blueprint or material list");

        BuildPos rotated = new BuildPos(x, y, z + 16);
        world.getChunkFromChunkCoords(rotated.x >> 4, rotated.z >> 4);
        checks.player.inventory.mainInventory[1] = new ItemStack(Blocks.stone, 2);
        checks.player.inventory.mainInventory[2] = new ItemStack(ModBlocks.spotlight_incandescent, 2);
        try {
            paste(checks, BlueprintRotation.turn(lamp, 1), rotated);
            check(world.getBlock(x, y, rotated.z + 1) == ModBlocks.spotlight_incandescent
                    && world.getBlockMetadata(x, y, rotated.z + 1) == SOUTH
                    && world.getBlock(x, y, rotated.z + 2) == ModBlocks.spotlight_beam,
                    "the rotated spotlight did not mount and emit in its new direction");
            check(checks.player.inventory.mainInventory[1].stackSize == 1
                    && checks.player.inventory.mainInventory[2].stackSize == 1, "Survival spent the wrong materials");

            BuildPos blocked = new BuildPos(x, y + 5, z + 16);
            CancelLamp cancel = new CancelLamp(new BuildPos(blocked.x + 1, blocked.y, blocked.z));
            MinecraftForge.EVENT_BUS.register(cancel);
            try {
                paste(checks, lamp, blocked);
                throw new AssertionError("protected lamp placement went through");
            } catch (IllegalArgumentException expected) {
                check(cancel.called && expected.getMessage().contains("protection rule"), "lamp failed before the protection check");
                check(world.isAirBlock(blocked.x, blocked.y, blocked.z)
                        && world.isAirBlock(blocked.x + 1, blocked.y, blocked.z)
                        && world.isAirBlock(blocked.x + 2, blocked.y, blocked.z)
                        && !BlueprintLighting.isStaged(world, blocked.x + 1, blocked.y, blocked.z),
                        "rollback leaked a block, beam, or staging marker");
                check(checks.player.inventory.mainInventory[1].stackSize == 1
                        && checks.player.inventory.mainInventory[2].stackSize == 1, "rollback did not refund the lamp and support");
            } finally {
                MinecraftForge.EVENT_BUS.unregister(cancel);
            }
        } finally {
            checks.player.inventory.mainInventory[1] = null;
            checks.player.inventory.mainInventory[2] = null;
        }
    }

    public static void powered(WorldServer world, BlueprintNativeChecks checks) {
        BuildPos start = new BuildPos(337, 100, 365);
        world.getChunkFromChunkCoords(start.x >> 4, start.z >> 4);
        world.setBlock(start.x, start.y, start.z, Blocks.redstone_block);
        world.setBlock(start.x + 1, start.y, start.z, ModBlocks.spotlight_fluoro_off, EAST, 3);
        check(world.getBlock(start.x + 1, start.y, start.z) == ModBlocks.spotlight_fluoro_off
                && world.isAirBlock(start.x + 2, start.y, start.z), "fixture did not create a redstone-disabled lamp");
        Blueprint off = BlueprintGeometry.capture(world, start, new BuildPos(start.x + 2, start.y, start.z), "Powered switch");
        check(off.state(1).material.stack().getItem() == Item.getItemFromBlock(ModBlocks.spotlight_fluoro),
                "off lamp did not use its obtainable item");
        checks.player.capabilities.isCreativeMode = true;
        try {
            BuildPos target = new BuildPos(start.x, start.y + 4, start.z);
            paste(checks, off, target);
            check(world.getBlock(target.x + 1, target.y, target.z) == ModBlocks.spotlight_fluoro_off
                    && world.isAirBlock(target.x + 2, target.y, target.z), "the copied redstone did not keep its lamp off");
            world.setBlock(target.x, target.y, target.z, Blocks.stone, 0, 3);
            check(world.getBlock(target.x + 1, target.y, target.z) == ModBlocks.spotlight_fluoro
                    && world.getBlock(target.x + 2, target.y, target.z) == ModBlocks.spotlight_beam,
                    "native redstone behavior did not resume after paste");
            world.setBlockToAir(target.x + 1, target.y, target.z);
            check(world.isAirBlock(target.x + 2, target.y, target.z), "native lamp removal left an orphaned beam");
        } finally {
            checks.player.capabilities.isCreativeMode = false;
        }
    }

    public static void legacyMetro(WorldServer world, BlueprintNativeChecks checks) {
        int width = 15, height = 8, depth = 39;
        List<Blueprint.State> palette = Arrays.asList(
                state(ModBlocks.concrete_colored, 15), state(ModBlocks.spotlight_incandescent, EAST),
                state(ModBlocks.spotlight_incandescent, WEST), state(ModBlocks.spotlight_beam, 0));
        Map<Integer, Integer> cells = new TreeMap<>();
        for (int i = 0; i < 1119; i++) cells.put(i, 0);
        for (int y : new int[]{4, 6}) for (int z : new int[]{5, 17, 29}) {
            int row = (y * depth + z) * width;
            cells.put(row, 0);
            cells.put(row + 1, 1);
            cells.put(row + 2, 3);
            cells.put(row + 12, 3);
            cells.put(row + 13, 2);
            cells.put(row + 14, 0);
        }
        int[] layout = new int[cells.size() * 2];
        int index = 0;
        for (Map.Entry<Integer, Integer> cell : cells.entrySet()) {
            layout[index++] = cell.getKey();
            layout[index++] = cell.getValue();
        }
        Blueprint old = new Blueprint(UUID.randomUUID(), "Metro lighting regression", width, height, depth, palette, layout);
        check(old.cells() == 1155, "legacy fixture no longer matches the failed 1,155-block blueprint");
        Blueprint saved = Blueprint.load(old.save());
        check(saved.cells() == 1143 && saved.width == width && saved.height == height && saved.depth == depth
                && saved.problems().isEmpty() && saved.materials().size() == 2,
                "legacy import changed the saved limits or still needs phantom materials");
        for (int x = (METRO.x - 1) >> 4; x <= (METRO.x + width) >> 4; x++) {
            for (int z = (METRO.z - 1) >> 4; z <= (METRO.z + depth) >> 4; z++) world.getChunkFromChunkCoords(x, z);
        }
        checks.player.capabilities.isCreativeMode = true;
        try {
            BlueprintPlacement build = new BlueprintPlacement(checks.player, checks.stick, saved, METRO, 1);
            int ticks = 0;
            while (!build.done() && ticks++ < 1200) build.tick();
            check(build.done() && build.failure() == null && ticks > 1, "scheduled metro build failed: " + build.failure());
            checkMetroLights(world);
        } finally {
            checks.player.capabilities.isCreativeMode = false;
        }
    }

    public static void checkMetroLights(WorldServer world) {
        for (int y : new int[]{4, 6}) for (int z : new int[]{5, 17, 29}) {
            check(world.getBlock(METRO.x + 1, METRO.y + y, METRO.z + z) == ModBlocks.spotlight_incandescent
                    && world.getBlockMetadata(METRO.x + 1, METRO.y + y, METRO.z + z) == EAST
                    && world.getBlock(METRO.x + 13, METRO.y + y, METRO.z + z) == ModBlocks.spotlight_incandescent
                    && world.getBlockMetadata(METRO.x + 13, METRO.y + y, METRO.z + z) == WEST
                    && world.getBlock(METRO.x + 2, METRO.y + y, METRO.z + z) == ModBlocks.spotlight_beam
                    && world.getBlock(METRO.x + 12, METRO.y + y, METRO.z + z) == ModBlocks.spotlight_beam,
                    "the saved metro lighting did not survive");
        }
    }

    private static Blueprint.State state(Block block, int meta) {
        String name = Block.blockRegistry.getNameForObject(block);
        return new Blueprint.State(name, meta, Blueprint.State.PLAIN, -1,
                new Blueprint.Material(name, block == ModBlocks.concrete_colored ? meta : 0));
    }

    private static void paste(BlueprintNativeChecks checks, Blueprint blueprint, BuildPos origin) {
        try {
            BlueprintPlacement.place(checks.player, checks.stick, blueprint, origin, 1);
        } catch (ReflectiveOperationException failure) {
            throw new AssertionError("Could not paste spotlight fixture", failure);
        }
    }

    private static void check(boolean condition, String message) {
        BlueprintNativeChecks.check(condition, message);
    }

    public static final class CancelLamp {
        private final BuildPos pos;
        boolean called;
        CancelLamp(BuildPos pos) { this.pos = pos; }
        @SubscribeEvent public void place(BlockEvent.PlaceEvent event) {
            if (pos.x != event.x || pos.y != event.y || pos.z != event.z) return;
            check(BlueprintLighting.isStaged(event.world, pos.x, pos.y, pos.z)
                    && event.world.isAirBlock(pos.x + 1, pos.y, pos.z), "beam activated before protection approval");
            called = true;
            event.setCanceled(true);
        }
    }
}
