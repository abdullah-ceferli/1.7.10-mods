package dev.industrialtechnology.builder;
import cpw.mods.fml.common.registry.GameRegistry;
import net.minecraft.init.Items;
import net.minecraft.item.*;
public final class BuilderRegistry {
    public static Item stick, patternStick;

    public static void register() {
        stick = new ItemBuildingStick();
        GameRegistry.registerItem(stick, "building_stick");
        patternStick = new ItemPatternStick();
        GameRegistry.registerItem(patternStick, "pattern_stick");
    }

    public static void recipes() {
        GameRegistry.addRecipe(new ItemStack(stick), " I ", " R ", " S ",
            'I', Items.iron_ingot, 'R', Items.redstone, 'S', Items.stick);
        GameRegistry.addRecipe(new ItemStack(patternStick), "G", "R", "S",
            'G', Items.gold_ingot, 'R', Items.redstone, 'S', Items.stick);
    }
    private BuilderRegistry(){}
}
