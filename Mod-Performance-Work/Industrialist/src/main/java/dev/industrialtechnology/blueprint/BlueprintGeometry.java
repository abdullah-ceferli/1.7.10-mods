package dev.industrialtechnology.blueprint;

import cpw.mods.fml.common.Loader;
import dev.industrialtechnology.builder.BuildPos;
import java.util.*;
import net.minecraft.block.Block;
import net.minecraft.init.Blocks;
import net.minecraft.init.Items;
import net.minecraft.item.Item;
import net.minecraft.tileentity.TileEntity;
import net.minecraft.world.*;
import net.minecraft.world.biome.BiomeGenBase;
import net.minecraft.world.chunk.Chunk;
import net.minecraftforge.common.util.ForgeDirection;

final class BlueprintGeometry {
    static Blueprint capture(World world, BuildPos a, BuildPos b, String name) {
        BuildPos origin = new BuildPos(Math.min(a.x, b.x), Math.min(a.y, b.y), Math.min(a.z, b.z));
        BuildPos far = new BuildPos(Math.max(a.x, b.x), Math.max(a.y, b.y), Math.max(a.z, b.z));
        int width = far.x - origin.x + 1, height = far.y - origin.y + 1, depth = far.z - origin.z + 1;
        if (width > Blueprint.MAX_AXIS || height > Blueprint.MAX_AXIS || depth > Blueprint.MAX_AXIS) {
            throw new IllegalArgumentException("A blueprint can span up to 96 blocks on each axis.");
        }
        if (width * height * depth > Blueprint.MAX_VOLUME) {
            throw new IllegalArgumentException("The selection box is too large. Select closer corners.");
        }
        for (int x = origin.x >> 4; x <= far.x >> 4; x++) {
            for (int z = origin.z >> 4; z <= far.z >> 4; z++) {
                if (!world.getChunkProvider().chunkExists(x, z)) throw new IllegalArgumentException("Load the entire selection first.");
            }
        }
        Region region = new Region(world, origin, far);
        boolean hbm = Loader.isModLoaded("hbm");
        List<Blueprint.State> palette = new ArrayList<>();
        Map<String, Integer> index = new HashMap<>();
        int[] layout = new int[Blueprint.MAX_BLOCKS * 2];
        int length = 0;
        for (int y = origin.y; y <= far.y; y++) {
            for (int z = origin.z; z <= far.z; z++) {
                Chunk chunk = null;
                for (int x = origin.x; x <= far.x; x++) {
                    if (chunk == null || (x & 15) == 0) chunk = world.getChunkFromChunkCoords(x >> 4, z >> 4);
                    Block block = chunk.getBlock(x & 15, y, z & 15);
                    if (block == Blocks.air || hbm && BlueprintHbm.transientBlock(block)) continue;
                    if (length == layout.length) throw new IllegalArgumentException("A blueprint can contain up to 8,192 blocks.");
                    int meta = chunk.getBlockMetadata(x & 15, y, z & 15);
                    Blueprint.State state;
                    if (hbm && BlueprintHbm.isMachine(block)) state = BlueprintHbm.capture(region, block, x, y, z, meta);
                    else if (hbm && BlueprintHbm.isSpotlight(block)) state = BlueprintHbm.captureSpotlight(block, meta);
                    else state = ordinary(region, block, x, y, z, meta);
                    String key = state.key();
                    Integer value = index.get(key);
                    if (value == null) {
                        value = palette.size();
                        index.put(key, value);
                        palette.add(state);
                    }
                    layout[length++] = ((y - origin.y) * depth + (z - origin.z)) * width + x - origin.x;
                    layout[length++] = value;
                }
            }
        }
        if (length == 0) throw new IllegalArgumentException("The selection is empty.");
        return new Blueprint(UUID.randomUUID(), Blueprint.validName(name), width, height, depth, palette,
            Arrays.copyOf(layout, length));
    }

    private static Blueprint.State ordinary(Region region, Block block, int x, int y, int z, int meta) {
        String name = Block.blockRegistry.getNameForObject(block);
        Item item = Item.getItemFromBlock(block);
        int damage = item == null ? 0 : Math.max(0, block.getDamageValue(region.world, x, y, z));
        int role = Blueprint.State.PLAIN;
        if (block == Blocks.standing_sign || block == Blocks.wall_sign) { item = Items.sign; damage = 0; }
        if (block == Blocks.redstone_wire) { item = Items.redstone; damage = 0; meta = 0; }
        if (block == Blocks.wooden_door || block == Blocks.iron_door) {
            boolean upper = (meta & 8) != 0;
            int mate = y + (upper ? -1 : 1);
            if (!region.contains(x, mate, z) || region.getBlock(x, mate, z) != block) {
                throw new IllegalArgumentException("Select both halves of the door at " + x + ", " + y + ", " + z + ".");
            }
            item = upper ? null : block == Blocks.wooden_door ? Items.wooden_door : Items.iron_door;
            damage = 0;
            if (upper) role = Blueprint.State.DECORATION;
        }
        if ((item == null && role == Blueprint.State.PLAIN) || block.getMaterial().isLiquid()
                || name.equals("industrialtech:rail_anchor") || name.equals("industrialtech:sliding_hatch")
                || name.contains("multipart") || name.endsWith(":tile.BlockCableBus")) role = Blueprint.State.UNSUPPORTED;
        Blueprint.Material material = item == null || role == Blueprint.State.UNSUPPORTED ? null
            : new Blueprint.Material(Item.itemRegistry.getNameForObject(item), damage);
        return new Blueprint.State(name, meta, role, facing(region.world.getTileEntity(x, y, z)), material);
    }

    private static int facing(TileEntity tile) {
        if (tile == null || !tile.getClass().getName().startsWith("mekanism.")) return -1;
        try {
            // Mekanism's getFacing method is stripped by Forge when IC2 is absent.
            int direction = tile.getClass().getField("facing").getInt(tile);
            return direction >= 0 && direction <= 5 ? direction : -1;
        } catch (ReflectiveOperationException e) {
            return -1;
        }
    }

    static void applyFacing(TileEntity tile, int facing) throws ReflectiveOperationException {
        if (facing >= 0 && tile != null && tile.getClass().getName().startsWith("mekanism.")) {
            tile.getClass().getMethod("setFacing", short.class).invoke(tile, (short) facing);
        }
    }

    static final class Region implements IBlockAccess {
        final World world;
        final BuildPos min, max;

        Region(World world, BuildPos min, BuildPos max) {
            this.world = world;
            this.min = min;
            this.max = max;
        }

        boolean contains(int x, int y, int z) {
            return x >= min.x && x <= max.x && y >= min.y && y <= max.y && z >= min.z && z <= max.z;
        }

        private boolean available(int x, int y, int z) {
            return x >= min.x - 1 && x <= max.x + 1 && y >= Math.max(0, min.y - 1)
                && y <= Math.min(world.getHeight() - 1, max.y + 1) && z >= min.z - 1 && z <= max.z + 1
                && world.getChunkProvider().chunkExists(x >> 4, z >> 4);
        }

        @Override public Block getBlock(int x, int y, int z) { return available(x, y, z) ? world.getBlock(x, y, z) : Blocks.air; }
        @Override public int getBlockMetadata(int x, int y, int z) { return available(x, y, z) ? world.getBlockMetadata(x, y, z) : 0; }
        @Override public TileEntity getTileEntity(int x, int y, int z) { return available(x, y, z) ? world.getTileEntity(x, y, z) : null; }
        @Override public boolean isAirBlock(int x, int y, int z) { return getBlock(x, y, z) == Blocks.air; }
        @Override public int getLightBrightnessForSkyBlocks(int x, int y, int z, int sky) { return 0; }
        @Override public BiomeGenBase getBiomeGenForCoords(int x, int z) { return BiomeGenBase.plains; }
        @Override public int getHeight() { return world.getHeight(); }
        @Override public boolean extendedLevelsInChunkCache() { return false; }
        @Override public int isBlockProvidingPowerTo(int x, int y, int z, int side) { return 0; }
        @Override public boolean isSideSolid(int x, int y, int z, ForgeDirection side, boolean fallback) {
            return available(x, y, z) ? getBlock(x, y, z).isSideSolid(this, x, y, z, side) : fallback;
        }
    }

    private BlueprintGeometry() {}
}
