package dev.industrialtechnology.railway;

import dev.industrialtechnology.core.ModRegistry;
import java.util.List;
import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.entity.player.EntityPlayerMP;
import net.minecraft.item.Item;
import net.minecraft.item.ItemStack;
import net.minecraft.util.ChatComponentText;
import net.minecraft.world.World;

public final class ItemTrack extends Item {
    public final int kind;

    public ItemTrack(int kind) {
        this.kind = kind;
        setUnlocalizedName("industrialtech.track_" + kind);
        setTextureName("industrialtech:track_" + kind);
        setCreativeTab(ModRegistry.TAB);
    }

    @Override
    public boolean onItemUse(ItemStack stack, EntityPlayer player, World world, int x, int y, int z,
            int side, float hitX, float hitY, float hitZ) {
        if (side != 1) return false;
        if (world.isRemote) return true;

        TrackPlacement placement = new TrackPlacement(x, y, z, TrackPlacement.facing(player), kind);
        TrackPlacement.Result result = placement.check(player, world, stack, side);
        if (result != TrackPlacement.Result.READY) {
            if (!(player instanceof EntityPlayerMP) || ((EntityPlayerMP) player).playerNetServerHandler != null) {
                player.addChatMessage(new ChatComponentText(result.message));
            }
            return false;
        }
        if (!world.setBlock(x, placement.y, z, RailwayRegistry.anchor, kind, 3)) return false;
        TileTrack tile = (TileTrack) world.getTileEntity(x, placement.y, z);
        tile.shape = placement.shape;
        tile.station = placement.station;
        tile.facing = placement.facing;
        tile.markDirty();
        TrackWorld.remove(tile);
        TrackWorld.add(tile);
        world.markBlockForUpdate(x, placement.y, z);
        if (!player.capabilities.isCreativeMode) stack.stackSize--;
        return true;
    }

    @Override
    @SuppressWarnings({"rawtypes", "unchecked"})
    public void addInformation(ItemStack stack, EntityPlayer player, List tooltip, boolean advanced) {
        tooltip.add(kind == 1 || kind == 2 ? "90 degree curve, radius 16 m" : "16 m segment; face its travel direction");
        int drop = -RailPath.elevationChange(kind);
        if (drop > 0) tooltip.add("Starts high and ends " + drop + (drop == 1 ? " block" : " blocks") + " lower.");
        tooltip.add("Place on ground; endpoints join exactly.");
        tooltip.add("Green preview: clear. Red preview: blocked.");
        tooltip.add("Standard gauge 1.435 m; 3 m clearance");
        if (kind == 4) tooltip.add("Right click / redstone changes branch");
    }
}
