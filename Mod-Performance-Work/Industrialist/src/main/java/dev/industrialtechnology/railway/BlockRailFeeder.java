package dev.industrialtechnology.railway;

import dev.industrialtechnology.core.ModRegistry;
import net.minecraft.block.BlockContainer;
import net.minecraft.block.material.Material;
import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.tileentity.TileEntity;
import net.minecraft.util.ChatComponentText;
import net.minecraft.world.World;

public final class BlockRailFeeder extends BlockContainer {
    public BlockRailFeeder() {
        super(Material.iron);
        setBlockName("industrialtech.rail_feeder");
        setBlockTextureName("industrialtech:rail_feeder");
        setCreativeTab(ModRegistry.TAB);
        setHardness(5);
        setResistance(20);
    }

    @Override public TileEntity createNewTileEntity(World world, int metadata) {
        return new TileRailFeeder();
    }

    @Override public boolean onBlockActivated(World world, int x, int y, int z, EntityPlayer player,
            int side, float hitX, float hitY, float hitZ) {
        if (!world.isRemote && world.getTileEntity(x, y, z) instanceof TileRailFeeder) {
            TileRailFeeder feeder = (TileRailFeeder) world.getTileEntity(x, y, z);
            player.addChatMessage(new ChatComponentText("Track Power Feeder: " + feeder.getEnergyStored(null)
                + " / " + TileRailFeeder.CAPACITY + " RF. Place against a track anchor."));
        }
        return true;
    }
}
