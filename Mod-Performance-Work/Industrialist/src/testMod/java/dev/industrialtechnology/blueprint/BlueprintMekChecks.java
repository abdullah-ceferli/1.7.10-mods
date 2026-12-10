package dev.industrialtechnology.blueprint;

import cpw.mods.fml.common.registry.GameRegistry;
import dev.industrialtechnology.builder.BuildPos;
import net.minecraft.block.Block;
import net.minecraft.init.Items;
import net.minecraft.inventory.IInventory;
import net.minecraft.item.ItemStack;
import net.minecraft.tileentity.TileEntity;
import net.minecraft.world.WorldServer;

public final class BlueprintMekChecks {
    public static void run(WorldServer world, BlueprintNativeChecks checks) {
        try {
            Block block = GameRegistry.findBlock("Mekanism","MachineBlock");
            BlueprintNativeChecks.check(block != null, "Mekanism MachineBlock registry");
            world.setBlock(100,81,140,block,5,2);
            TileEntity source = world.getTileEntity(100,81,140);
            BlueprintNativeChecks.check(source != null && source.getClass().getName().contains("TileEntityFactory"), "native Basic Factory");
            BlueprintGeometry.applyFacing(source, 5);
            ((IInventory) source).setInventorySlotContents(0,new ItemStack(Items.diamond));
            BuildPos first = new BuildPos(100,81,140);
            Blueprint blueprint = BlueprintGeometry.capture(world,first,first,"Mekanism Basic Factory");
            BlueprintNativeChecks.check(blueprint.state(0).facing == 5,"source facing did not capture");
            checks.player.capabilities.isCreativeMode = true;
            BlueprintPlacement.place(checks.player,checks.stick,blueprint,new BuildPos(104,81,140),1);
            BlueprintPlacement.place(checks.player,checks.stick,BlueprintRotation.turn(blueprint,1),new BuildPos(106,81,140),1);
            checks.player.capabilities.isCreativeMode = false;
            TileEntity placed = world.getTileEntity(104,81,140);
            BlueprintNativeChecks.check(placed != null && placed.getClass() == source.getClass(),"copied factory class changed");
            BlueprintNativeChecks.check(placed.getClass().getField("facing").getInt(placed) == 5,
                "factory facing changed");
            BlueprintNativeChecks.check(((IInventory)placed).getStackInSlot(0) == null
                && ((IInventory)source).getStackInSlot(0) != null,"factory inventory copied");
            TileEntity turned = world.getTileEntity(106,81,140);
            BlueprintNativeChecks.check(turned.getClass() == source.getClass()
                && turned.getClass().getField("facing").getInt(turned) == 3, "factory facing did not turn");
        } catch (Exception e) {
            throw new IllegalStateException(e);
        }
    }
}
