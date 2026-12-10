package dev.industrialtechnology.railway;

import cpw.mods.fml.relauncher.Side;
import cpw.mods.fml.relauncher.SideOnly;
import dev.industrialtechnology.core.ModRegistry;
import java.util.List;
import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.item.Item;
import net.minecraft.item.ItemStack;

final class ItemRailwayPickupTool extends Item {
    ItemRailwayPickupTool() {
        setUnlocalizedName("industrialtech.rail_pickup_tool");
        setTextureName("industrialtech:rail_pickup_tool");
        setCreativeTab(ModRegistry.TAB);
        setMaxStackSize(1);
    }

    @Override
    @SideOnly(Side.CLIENT)
    public void addInformation(ItemStack stack, EntityPlayer player, List lines, boolean advanced) {
        lines.add("Left-click a stopped vehicle to pack it up.");
        lines.add("The tool releases adjacent couplers and puts the vehicle in your inventory.");
    }
}
