package dev.industrialtechnology.blueprint;

import com.hbm.blocks.BlockDummyable;
import com.hbm.blocks.ModBlocks;
import com.hbm.blocks.machine.Spotlight;
import dev.industrialtechnology.builder.BuildPos;
import java.lang.reflect.Method;
import net.minecraft.block.Block;
import net.minecraft.item.Item;
import net.minecraft.world.World;
import net.minecraftforge.common.util.ForgeDirection;

final class BlueprintHbm {
    static boolean isMachine(Block block) { return block instanceof BlockDummyable; }

    static boolean transientBlock(Block block) { return block == ModBlocks.gas_radon_tomb || block == ModBlocks.spotlight_beam; }

    static boolean isSpotlight(Block block) { return block instanceof Spotlight; }

    static Blueprint.State captureSpotlight(Block block, int meta) {
        // Both powered variants drop the same obtainable light item; the saved block keeps its metadata.
        Item item = block.getItemDropped(meta, null, 0);
        return new Blueprint.State(Block.blockRegistry.getNameForObject(block), meta,
                item == null ? Blueprint.State.UNSUPPORTED : Blueprint.State.PLAIN, -1,
                item == null ? null : new Blueprint.Material(Item.itemRegistry.getNameForObject(item), 0));
    }

    static boolean hasSpotlightSupport(World world, Block block, BuildPos pos, int meta) throws ReflectiveOperationException {
        Spotlight lamp = (Spotlight) block;
        ForgeDirection facing = lamp.getDirection(meta);
        int x = pos.x - facing.offsetX, y = pos.y - facing.offsetY, z = pos.z - facing.offsetZ;
        if (facing == ForgeDirection.UNKNOWN || y < 0 || y >= world.getHeight()
                || !world.getChunkProvider().chunkExists(x >> 4, z >> 4)) return false;
        Method check = SpotlightMount.CHECK;
        if (check == null) throw new IllegalArgumentException("This HBM version does not support spotlight blueprint placement.");
        return (Boolean) check.invoke(lamp, world, pos.x, pos.y, pos.z, facing);
    }

    private static final class SpotlightMount {
        static final Method CHECK = check();

        private static Method check() {
            try {
                Method method = Spotlight.class.getDeclaredMethod("canPlace", World.class,
                        int.class, int.class, int.class, ForgeDirection.class);
                method.setAccessible(true);
                return method;
            } catch (ReflectiveOperationException | SecurityException ignored) {
                return null;
            }
        }
    }

    static Blueprint.State capture(BlueprintGeometry.Region region, Block block, int x, int y, int z, int meta) {
        BlockDummyable machine = (BlockDummyable) block;
        int[] root = machine.findCore(region, x, y, z);
        if (root == null || !region.contains(root[0], root[1], root[2])) throw incomplete(x, y, z);
        for (ForgeDirection side : ForgeDirection.VALID_DIRECTIONS) {
            int ax = x + side.offsetX, ay = y + side.offsetY, az = z + side.offsetZ;
            if (!region.contains(ax, ay, az) && region.getBlock(ax, ay, az) == block) {
                int[] neighbor = machine.findCore(region, ax, ay, az);
                if (neighbor != null && neighbor[0] == root[0] && neighbor[1] == root[1] && neighbor[2] == root[2]) {
                    throw incomplete(ax, ay, az);
                }
            }
        }
        boolean core = root[0] == x && root[1] == y && root[2] == z;
        Item item = Item.getItemFromBlock(block);
        String name = Block.blockRegistry.getNameForObject(block);
        int role = core ? item == null ? Blueprint.State.UNSUPPORTED : Blueprint.State.HBM_CORE : Blueprint.State.HBM_DUMMY;
        Blueprint.Material material = core && item != null ? new Blueprint.Material(Item.itemRegistry.getNameForObject(item), 0) : null;
        return new Blueprint.State(name, meta, role, -1, material);
    }

    static boolean check(BlueprintGeometry.Region region, Block block, int x, int y, int z, int role) {
        if (!isMachine(block)) return false;
        int[] root = ((BlockDummyable) block).findCore(region, x, y, z);
        boolean core = root != null && root[0] == x && root[1] == y && root[2] == z;
        return root != null && region.contains(root[0], root[1], root[2])
            && (role == Blueprint.State.HBM_CORE ? core : !core);
    }

    static boolean setQuiet(boolean quiet) {
        boolean old = BlockDummyable.safeRem;
        BlockDummyable.safeRem = quiet;
        return old;
    }

    private static IllegalArgumentException incomplete(int x, int y, int z) {
        return new IllegalArgumentException("Include the complete HBM machine near " + x + ", " + y + ", " + z + ".");
    }

    private BlueprintHbm() {}
}
