package dev.industrialtechnology.blueprint;

import appeng.api.AEApi;
import appeng.api.config.Actionable;
import appeng.api.definitions.IDefinitions;
import appeng.api.networking.security.IActionHost;
import appeng.api.networking.security.MachineSource;
import appeng.api.networking.storage.IStorageGrid;
import appeng.api.storage.IMEMonitor;
import appeng.api.storage.data.IAEItemStack;
import dev.industrialtechnology.builder.BuildPos;
import dev.industrialtechnology.core.IndustrialTechnology;
import net.minecraft.init.Blocks;
import net.minecraft.inventory.IInventory;
import net.minecraft.item.ItemStack;
import net.minecraft.world.WorldServer;
import net.minecraft.world.ChunkCoordIntPair;
import net.minecraftforge.common.ForgeChunkManager;

public final class BlueprintMEChecks {
    private static ForgeChunkManager.Ticket loadedGrid;
    static void supplyLarge(WorldServer world, BlueprintNativeChecks checks, int count) {
        IActionHost iface = (IActionHost) world.getTileEntity(84, 80, 151);
        IStorageGrid storage = iface.getActionableNode().getGrid().getCache(IStorageGrid.class);
        BlueprintME.bind(checks.player, checks.stick, 84, 80, 151);
        IAEItemStack stone = AEApi.instance().storage().createItemStack(new ItemStack(Blocks.stone));
        stone.setStackSize(count);
        BlueprintNativeChecks.check(storage.getItemInventory().injectItems(stone, Actionable.MODULATE, new MachineSource(iface)) == null,
            "ME drive could not store bulk materials");
    }

    public static void setup(WorldServer world) {
        loadedGrid = ForgeChunkManager.requestTicket(IndustrialTechnology.instance, world, ForgeChunkManager.Type.NORMAL);
        BlueprintNativeChecks.check(loadedGrid != null, "no chunk ticket for the unattended ME fixture");
        ForgeChunkManager.forceChunk(loadedGrid, new ChunkCoordIntPair(84 >> 4, 151 >> 4));
        IDefinitions definitions = AEApi.instance().definitions();
        world.setBlock(84,80,151,definitions.blocks().iface().maybeBlock().get(),0,3);
        world.setBlock(85,80,151,definitions.blocks().controller().maybeBlock().get(),0,3);
        world.setBlock(86,80,151,definitions.blocks().energyCellCreative().maybeBlock().get(),0,3);
        world.setBlock(85,80,152,definitions.blocks().drive().maybeBlock().get(),0,3);
        IInventory drive = (IInventory) world.getTileEntity(85,80,152);
        drive.setInventorySlotContents(0, definitions.items().cell1k().maybeStack(1).get());
    }

    public static void run(WorldServer world, BlueprintNativeChecks checks) {
        try {
            checks.player.capabilities.isCreativeMode = false;
            IActionHost iface = (IActionHost) world.getTileEntity(84,80,151);
            IStorageGrid storage = iface.getActionableNode().getGrid().getCache(IStorageGrid.class);
            IMEMonitor<IAEItemStack> monitor = storage.getItemInventory();
            BlueprintME.bind(checks.player, checks.stick, 84,80,151);
            IAEItemStack supplied = AEApi.instance().storage().createItemStack(new ItemStack(Blocks.stone,3));
            BlueprintNativeChecks.check(monitor.injectItems(supplied, Actionable.MODULATE, new MachineSource(iface)) == null,
                "ME drive could not store fixture items");
            world.setBlock(102,80,158,Blocks.stone,0,2);
            world.setBlock(103,80,158,Blocks.planks,0,2);
            Blueprint blueprint = BlueprintGeometry.capture(world,new BuildPos(102,80,158),new BuildPos(103,80,158),"ME mixed");
            Blueprint.Material stone = blueprint.state(0).material;
            BlueprintMaterials counting = new BlueprintMaterials(checks.player,checks.stick);
            BlueprintNativeChecks.check(counting.linked() && counting.inME(stone,10) == 3, "ME inventory count mismatch");
            BuildPos target = new BuildPos(109,80,158);
            try {
                BlueprintPlacement.place(checks.player,checks.stick,blueprint,target,1);
                BlueprintNativeChecks.check(false,"ME build started with missing wood");
            } catch (IllegalArgumentException expected) {
                BlueprintNativeChecks.check(world.isAirBlock(109,80,158) && counting.inME(stone,10) == 3,
                    "missing wood still modified world or ME");
            }
            checks.player.inventory.mainInventory[1] = new ItemStack(Blocks.planks);
            BlueprintPlacement.place(checks.player,checks.stick,blueprint,target,1);
            BlueprintNativeChecks.check(world.getBlock(109,80,158)==Blocks.stone && world.getBlock(110,80,158)==Blocks.planks
                && counting.inME(stone,10)==2 && checks.player.inventory.mainInventory[1]==null,"mixed ME/inventory debit failed");
        } catch (Exception e) {
            throw new IllegalStateException(e);
        } finally {
            if (loadedGrid != null) {
                ForgeChunkManager.releaseTicket(loadedGrid);
                loadedGrid = null;
            }
        }
    }
}
