package dev.industrialtechnology.blueprint;

import cpw.mods.fml.common.registry.GameRegistry;
import cpw.mods.fml.relauncher.Side;
import cpw.mods.fml.relauncher.SideOnly;
import dev.industrialtechnology.core.ModRegistry;
import java.util.List;
import net.minecraft.entity.player.*;
import net.minecraft.init.Items;
import net.minecraft.item.Item;
import net.minecraft.item.ItemStack;
import net.minecraft.world.World;

public final class ItemBlueprintStick extends Item {
    public static ItemBlueprintStick item;

    private ItemBlueprintStick() {
        setMaxStackSize(1);
        setFull3D();
        setUnlocalizedName("industrialtech.blueprint_stick");
        setTextureName("industrialtech:blueprint_stick");
        setCreativeTab(ModRegistry.TAB);
    }

    public static void register() {
        item = new ItemBlueprintStick();
        GameRegistry.registerItem(item, "blueprint_stick");
    }

    public static void recipe(Item yellowStick) {
        GameRegistry.addShapelessRecipe(new ItemStack(item), yellowStick, new ItemStack(Items.dye, 1, 5), Items.book);
    }

    @Override public boolean onItemUse(ItemStack stack, EntityPlayer player, World world,
            int x, int y, int z, int face, float hitX, float hitY, float hitZ) {
        return world.isRemote;
    }

    @Override public ItemStack onItemRightClick(ItemStack stack, World world, EntityPlayer player) {
        if (!world.isRemote && player instanceof EntityPlayerMP) BlueprintService.air((EntityPlayerMP) player);
        return stack;
    }

    @Override @SideOnly(Side.CLIENT) @SuppressWarnings({"rawtypes", "unchecked"})
    public void addInformation(ItemStack stack, EntityPlayer player, List lines, boolean advanced) {
        lines.add("Right-click to open saved buildings");
        lines.add("Sneak-right-click a powered ME Interface to link storage");
    }
}
