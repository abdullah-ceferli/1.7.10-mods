package dev.industrialtechnology.railway;

import net.minecraft.block.Block;
import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.init.Blocks;
import net.minecraft.item.ItemStack;
import net.minecraft.util.MathHelper;
import net.minecraft.world.World;

/** The same route and clearance rules power item use and the client placement preview. */
public final class TrackPlacement {
    public enum Result {
        READY(null),
        FACE("Aim at the top of a block to place the track."),
        OCCUPIED("The track anchor is occupied."),
        HEIGHT("The track needs 5 m of clearance within world height."),
        UNLOADED("Load the full track footprint before placing it."),
        PROTECTED("You cannot build along this track route."),
        BLOCKED("Clear a 3 m wide, 5 m high track route first.");

        final String message;
        Result(String message) { this.message = message; }
    }

    public final int x, y, z, facing, shape;
    public final boolean station;
    private final RailPath[] paths;

    public TrackPlacement(int x, int supportY, int z, int facing, int kind) {
        this.x = x;
        this.y = supportY + 1;
        this.z = z;
        this.facing = facing;
        station = kind == 5;
        shape = station ? 0 : kind;
        paths = new RailPath[shape == 4 ? 2 : 1];
        for (int branch = 0; branch < paths.length; branch++) {
            paths[branch] = new RailPath(x + .5, y + .125, z + .5, facing, shape, branch);
        }
    }

    public static int facing(EntityPlayer player) {
        return Math.floorMod((int) Math.floor(player.rotationYaw / 90.0 + .5) + 1, 4);
    }

    public int branches() { return paths.length; }
    public RailPath path(int branch) { return paths[branch]; }

    public Result check(EntityPlayer player, World world, ItemStack stack, int side) {
        if (side != 1) return Result.FACE;
        if (y < 0 || y + 4 >= world.getHeight()) return Result.HEIGHT;
        if (!world.getChunkProvider().chunkExists(x >> 4, z >> 4)) return Result.UNLOADED;
        if (!editable(player, world, stack, x, y, z, side)) return Result.PROTECTED;
        if (!world.isAirBlock(x, y, z) || world.getBlock(x, y - 1, z) == RailwayRegistry.anchor) return Result.OCCUPIED;
        for (RailPath path : paths) {
            Result result = checkPath(player, world, stack, path, side);
            if (result != Result.READY) return result;
        }
        return Result.READY;
    }

    private static Result checkPath(EntityPlayer player, World world, ItemStack stack, RailPath path, int side) {
        int previousX = Integer.MIN_VALUE, previousY = Integer.MIN_VALUE, previousZ = Integer.MIN_VALUE;
        for (double distance = 0; ; distance = Math.min(distance + .5, path.length)) {
            double[] point = path.point(distance);
            int x = MathHelper.floor_double(point[0]), y = MathHelper.floor_double(point[1]), z = MathHelper.floor_double(point[2]);
            if (x != previousX || y != previousY || z != previousZ) {
                Result result = checkClearance(player, world, stack, side, path.facing, x, y, z);
                if (result != Result.READY) return result;
                previousX = x;
                previousY = y;
                previousZ = z;
            }
            if (distance == path.length) return Result.READY;
        }
    }

    private static Result checkClearance(EntityPlayer player, World world, ItemStack stack, int side, int facing, int x, int y, int z) {
        if (y < 0 || y + 4 >= world.getHeight()) return Result.HEIGHT;
        for (int width = -1; width <= 1; width++) {
            int checkX = x + (facing % 2 == 0 ? 0 : width);
            int checkZ = z + (facing % 2 == 0 ? width : 0);
            if (!world.getChunkProvider().chunkExists(checkX >> 4, checkZ >> 4)) return Result.UNLOADED;
            for (int dy = 0; dy < 5; dy++) {
                int checkY = y + dy;
                if (!editable(player, world, stack, checkX, checkY, checkZ, side)) return Result.PROTECTED;
                Block block = world.getBlock(checkX, checkY, checkZ);
                if (block != Blocks.air && block != RailwayRegistry.anchor && !block.isReplaceable(world, checkX, checkY, checkZ)) {
                    return Result.BLOCKED;
                }
            }
        }
        return Result.READY;
    }

    private static boolean editable(EntityPlayer player, World world, ItemStack stack, int x, int y, int z, int side) {
        return player.canPlayerEdit(x, y, z, side, stack) && world.canMineBlock(player, x, y, z);
    }
}
