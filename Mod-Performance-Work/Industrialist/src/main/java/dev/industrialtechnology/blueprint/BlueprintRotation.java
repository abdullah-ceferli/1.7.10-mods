package dev.industrialtechnology.blueprint;

import cpw.mods.fml.common.Loader;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import net.minecraft.block.Block;
import net.minecraft.block.BlockButton;
import net.minecraft.block.BlockDirectional;
import net.minecraft.block.BlockPistonBase;
import net.minecraft.block.BlockPistonExtension;
import net.minecraft.block.BlockRailBase;
import net.minecraft.block.BlockRotatedPillar;
import net.minecraft.block.BlockStairs;
import net.minecraft.block.BlockTorch;
import net.minecraft.init.Blocks;

final class BlueprintRotation {
    private static final int[] FACES = { 0, 1, 5, 4, 2, 3, 6, 7 };
    private static final int[] STAIRS = { 2, 3, 1, 0 };
    private static final int[] WALL_ATTACHMENTS = { 0, 3, 4, 2, 1, 5, 6, 7 };
    private static final int[] LEVER = { 7, 3, 4, 2, 1, 6, 5, 0 };
    private static final int[] RAILS = { 1, 0, 5, 4, 2, 3, 7, 8, 9, 6 };
    private static final int[] TRAPDOOR = { 3, 2, 0, 1 };

    static Blueprint turn(Blueprint original, int quarterTurns) {
        int turns = Math.floorMod(quarterTurns, 4);
        if (turns == 0) return original;
        int width = (turns & 1) != 0 ? original.depth : original.width;
        int depth = (turns & 1) != 0 ? original.width : original.depth;
        long[] cells = new long[original.cells()];
        for (int i = 0; i < cells.length; i++) {
            int position = original.layout[i * 2];
            int x = position % original.width, y = position / (original.width * original.depth);
            int z = position / original.width % original.depth;
            int rx, rz;
            if (turns == 1) {
                rx = original.depth - 1 - z;
                rz = x;
            } else if (turns == 2) {
                rx = original.width - 1 - x;
                rz = original.depth - 1 - z;
            } else {
                rx = z;
                rz = original.width - 1 - x;
            }
            cells[i] = ((long) ((y * depth + rz) * width + rx) << 32) | original.layout[i * 2 + 1];
        }
        Arrays.sort(cells);
        int[] layout = new int[original.layout.length];
        for (int i = 0; i < cells.length; i++) {
            layout[i * 2] = (int) (cells[i] >>> 32);
            layout[i * 2 + 1] = (int) cells[i];
        }
        List<Blueprint.State> states = new ArrayList<>(original.palette.size());
        for (Blueprint.State state : original.palette) {
            Block block = state.block();
            int meta = state.meta, facing = state.facing;
            boolean lamp = Loader.isModLoaded("hbm") && BlueprintHbm.isSpotlight(block);
            for (int i = 0; i < turns; i++) {
                meta = lamp ? (FACES[meta >>> 1] << 1) | (meta & 1) : clockwise(block, meta, state.role);
                if (facing >= 0) facing = FACES[facing];
            }
            states.add(new Blueprint.State(state.block, meta, state.role, facing, state.material));
        }
        return new Blueprint(original.id, original.name, width, original.height, depth, states, layout);
    }

    private static int clockwise(Block block, int meta, int role) {
        if (role == Blueprint.State.HBM_CORE && meta >= 10) return 10 + FACES[meta - 10];
        if (role == Blueprint.State.HBM_DUMMY) {
            int offset = meta >= 6 ? 6 : 0;
            return meta - offset < 6 ? offset + FACES[meta - offset] : meta;
        }
        if (block instanceof BlockStairs) return (meta & ~3) | STAIRS[meta & 3];
        if (block instanceof BlockRotatedPillar && ((meta & 12) == 4 || (meta & 12) == 8)) return meta ^ 12;
        if (block == Blocks.quartz_block && (meta == 3 || meta == 4)) return 7 - meta;
        if (block == Blocks.standing_sign) return (meta + 4) & 15;
        if (block == Blocks.wooden_door || block == Blocks.iron_door) return (meta & 8) == 0 ? rotateLowTwo(meta) : meta;
        if (block instanceof BlockDirectional) return rotateLowTwo(meta);
        if (block == Blocks.chest || block == Blocks.trapped_chest || block == Blocks.ender_chest
                || block == Blocks.furnace || block == Blocks.lit_furnace || block == Blocks.ladder
                || block == Blocks.wall_sign || block == Blocks.dispenser || block == Blocks.dropper || block == Blocks.hopper
                || block instanceof BlockPistonBase || block instanceof BlockPistonExtension) {
            return (meta & 8) | FACES[meta & 7];
        }
        if (block instanceof BlockTorch || block instanceof BlockButton) return (meta & 8) | WALL_ATTACHMENTS[meta & 7];
        if (block == Blocks.lever) return (meta & 8) | LEVER[meta & 7];
        if (block == Blocks.trapdoor) return (meta & ~3) | TRAPDOOR[meta & 3];
        if (block == Blocks.vine) return (meta << 1 & 15) | (meta >>> 3);
        if (block == Blocks.rail) return meta < RAILS.length ? RAILS[meta] : meta;
        if (block instanceof BlockRailBase && (meta & 7) < 6) return (meta & 8) | RAILS[meta & 7];
        return meta;
    }

    private static int rotateLowTwo(int meta) {
        return (meta & ~3) | ((meta + 1) & 3);
    }

    private BlueprintRotation() {}
}
