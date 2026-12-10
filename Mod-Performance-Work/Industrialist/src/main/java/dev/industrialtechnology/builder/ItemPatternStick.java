package dev.industrialtechnology.builder;

import cpw.mods.fml.relauncher.Side;
import cpw.mods.fml.relauncher.SideOnly;
import dev.industrialtechnology.core.ModRegistry;
import java.util.List;
import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.entity.player.EntityPlayerMP;
import net.minecraft.item.Item;
import net.minecraft.item.ItemStack;
import net.minecraft.world.World;

public final class ItemPatternStick extends Item {
    public ItemPatternStick() {
        setUnlocalizedName("industrialtech.pattern_stick");
        setTextureName("industrialtech:pattern_stick");
        setCreativeTab(ModRegistry.TAB);
        setMaxStackSize(1);
        setFull3D();
    }

    @Override
    public boolean onItemUse(ItemStack tool, EntityPlayer player, World world, int x, int y, int z,
            int side, float hitX, float hitY, float hitZ) {
        // The server's interaction event handles the click after protection handlers.
        return world.isRemote;
    }

    @Override
    public ItemStack onItemRightClick(ItemStack tool, World world, EntityPlayer player) {
        if (!world.isRemote && player instanceof EntityPlayerMP && player.isSneaking()) {
            BuilderService.patternAir((EntityPlayerMP) player, tool);
        }
        return tool;
    }

    @Override
    @SideOnly(Side.CLIENT)
    @SuppressWarnings({"unchecked", "rawtypes"})
    public void addInformation(ItemStack tool, EntityPlayer player, List text, boolean advanced) {
        boolean random = BuilderData.randomFill(tool);
        text.add(random ? "Mode: Random Fill" : "Mode: Copy/Paste");
        text.add("Right-click two source corners to copy blocks");
        text.add(random ? "Sneak + right-click two faces to mark the fill" : "Sneak + right-click a face to paste beside it");
        text.add("Sneak + right-click air: switch mode or cancel");
        text.add("Survival uses the matching blocks in your inventory");
        text.add(BuilderPattern.summary(tool));
    }
}
