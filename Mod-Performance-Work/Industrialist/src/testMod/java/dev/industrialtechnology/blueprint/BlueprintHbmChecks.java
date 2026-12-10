package dev.industrialtechnology.blueprint;

import com.hbm.blocks.BlockDummyable;
import com.hbm.blocks.ModBlocks;
import com.hbm.world.dungeon.AncientTomb;
import dev.industrialtechnology.builder.BuildPos;
import java.util.BitSet;
import java.util.Random;
import net.minecraft.block.Block;
import net.minecraft.init.Items;
import net.minecraft.inventory.IInventory;
import net.minecraft.item.ItemStack;
import net.minecraft.nbt.NBTTagCompound;
import net.minecraft.tileentity.TileEntity;
import net.minecraft.world.WorldServer;

public final class BlueprintHbmChecks {
    public static void pyramid(WorldServer world, BlueprintNativeChecks checks) {
        int x = 192, z = 160;
        new AncientTomb().build(world, new Random(127), x, 0, z);
        BlueprintSelection selection = new BlueprintSelection(true);
        BlueprintNativeChecks.check(!selection.choose(new BuildPos(x-14,19,z-14), false), "saved at the first corner");
        BlueprintNativeChecks.check(!selection.choose(new BuildPos(x+14,30,z+14), false), "saved at the second corner");
        BlueprintNativeChecks.check(!selection.choose(new BuildPos(x,45,z), false)
            && selection.stage() == BlueprintSelection.READY, "top click did not enter review");
        BlueprintSelection synced = BlueprintSelection.read(selection.write());
        BlueprintNativeChecks.check(synced.opposite(null).equals(new BuildPos(x+14,45,z+14)),
            "the top click moved the footprint or lost its height");
        Blueprint saved = BlueprintGeometry.capture(world, synced.first(), synced.opposite(null), "HBM Ancient Tomb");
        BlueprintNativeChecks.check(saved.cells() > 640 && saved.width == 29 && saved.height == 27 && saved.depth == 29
            && saved.problems().isEmpty(), "could not save the generated HBM tomb: " + saved.problems());
        NBTTagCompound view = BlueprintService.rendering(saved, 640);
        int step = view.getInteger("Step"), width = (saved.width + step - 1) / step;
        int depth = (saved.depth + step - 1) / step;
        int[] preview = view.getIntArray("Points");
        BitSet covered = new BitSet();
        for (int i = 0; i < preview.length; i += 2) covered.set(preview[i]);
        BlueprintNativeChecks.check(step > 1 && preview.length <= 1280, "gallery preview exceeded its budget");
        for (int i = 0; i < saved.cells(); i++) {
            BuildPos pos = saved.position(i, new BuildPos(0,0,0));
            BlueprintNativeChecks.check(covered.get(((pos.y / step) * depth + pos.z / step) * width + pos.x / step),
                "gallery omitted occupied geometry");
            BlueprintNativeChecks.check(saved.state(i).block() != ModBlocks.gas_radon_tomb, "transient tomb gas was copied");
        }
        checks.player.capabilities.isCreativeMode = true;
        try {
            BuildPos target = new BuildPos(276,185,147);
            BlueprintPlacement.place(checks.player, checks.stick, saved, target, 1);
            for (int i = 0; i < saved.cells(); i++) {
                BuildPos pos = saved.position(i, target);
                BlueprintNativeChecks.check(world.getBlock(pos.x, pos.y, pos.z) == saved.state(i).block(),
                    "the pasted tomb is missing blocks");
            }
        } catch (ReflectiveOperationException e) {
            throw new IllegalStateException(e);
        } finally {
            checks.player.capabilities.isCreativeMode = false;
        }
    }

    public static void run(WorldServer world, BlueprintNativeChecks checks) {
        try {
            Block block = ModBlocks.machine_assembly_factory;
            BlockDummyable machine = (BlockDummyable) block;
            int x = 112, y = 81, z = 140;
            checks.player.capabilities.isCreativeMode = true;
            checks.player.rotationYaw = -90;
            world.setBlock(x,y,z,block,0,2);
            block.onBlockPlacedBy(world,x,y,z,checks.player,new ItemStack(block));
            int[] core = machine.findCore(world,x,y,z);
            BlueprintNativeChecks.check(core != null, "original HBM assembly factory could not place");
            TileEntity original = world.getTileEntity(core[0],core[1],core[2]);
            BlueprintNativeChecks.check(original instanceof IInventory, "wrong HBM test tile");
            ((IInventory) original).setInventorySlotContents(0, new ItemStack(Items.diamond));
            BuildPos min = new BuildPos(x-5,y-5,z-5), max = new BuildPos(x+5,y+5,z+5);
            BuildPos root = new BuildPos(core[0],core[1],core[2]);
            try {
                BlueprintGeometry.capture(world,root,root,"Partial factory");
                BlueprintNativeChecks.check(false, "partial machine selection did not ask for its full footprint");
            } catch (IllegalArgumentException expected) {
                BlueprintNativeChecks.check(expected.getMessage().contains("complete HBM machine"), "wrong partial-selection diagnostic");
            }
            Blueprint saved = BlueprintGeometry.capture(world,min,max,"HBM Assembly Factory");
            BlueprintNativeChecks.check(saved.cells() > 1 && saved.materials().values().stream().mapToInt(i->i).sum() == 1,
                "HBM footprint charged per dummy rather than once per machine");
            BuildPos target = new BuildPos(129,min.y,min.z);
            BlueprintPlacement.place(checks.player, checks.stick, saved, target, 1);
            int dx = target.x-min.x;
            TileEntity copy = world.getTileEntity(core[0]+dx,core[1],core[2]);
            BlueprintNativeChecks.check(copy != null && copy.getClass() == original.getClass(), "HBM tile type lost");
            BlueprintNativeChecks.check(((IInventory) copy).getStackInSlot(0) == null
                && ((IInventory) original).getStackInSlot(0) != null, "HBM inventory was cloned");
            BlueprintNativeChecks.check(world.getBlockMetadata(core[0]+dx,core[1],core[2])
                == world.getBlockMetadata(core[0],core[1],core[2]), "HBM orientation lost");
            for (int i = 0; i < saved.cells(); i++) {
                BuildPos cell = saved.position(i,target);
                int[] copiedCore = machine.findCore(world,cell.x,cell.y,cell.z);
                BlueprintNativeChecks.check(copiedCore != null && copiedCore[0] == core[0]+dx
                    && copiedCore[1] == core[1] && copiedCore[2] == core[2], "HBM dummy did not resolve after placement");
            }
            Blueprint turned = BlueprintRotation.turn(saved, 1);
            BuildPos turnedTarget = new BuildPos(166,min.y,min.z);
            BlueprintPlacement.place(checks.player, checks.stick, turned, turnedTarget, 1);
            int turnedX = turnedTarget.x + saved.depth - 1 - (core[2] - min.z);
            int turnedZ = turnedTarget.z + core[0] - min.x;
            int oldMeta = world.getBlockMetadata(core[0],core[1],core[2]);
            int expected = oldMeta == 12 ? 15 : oldMeta == 15 ? 13 : oldMeta == 13 ? 14 : 12;
            BlueprintNativeChecks.check(oldMeta >= 12 && world.getBlockMetadata(turnedX,core[1],turnedZ) == expected,
                "HBM core facing did not turn");
            for (int i = 0; i < turned.cells(); i++) {
                BuildPos cell = turned.position(i, turnedTarget);
                int[] turnedCore = machine.findCore(world,cell.x,cell.y,cell.z);
                BlueprintNativeChecks.check(turnedCore != null && turnedCore[0] == turnedX && turnedCore[1] == core[1]
                    && turnedCore[2] == turnedZ, "rotated HBM dummy did not resolve");
            }
            checks.player.capabilities.isCreativeMode = false;
        } catch (Exception e) {
            throw new IllegalStateException(e);
        }
    }
}
