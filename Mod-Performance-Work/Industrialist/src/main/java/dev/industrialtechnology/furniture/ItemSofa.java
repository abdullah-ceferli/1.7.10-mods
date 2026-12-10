package dev.industrialtechnology.furniture;
import net.minecraft.block.Block;import net.minecraft.item.*;
public final class ItemSofa extends ItemBlock {
    public ItemSofa(Block b){super(b);setHasSubtypes(true);setMaxDamage(0);}
    public int getMetadata(int d){return d&15;}
    public String getUnlocalizedName(ItemStack s){return "tile.industrialtech.sofa."+dev.industrialtechnology.lighting.LampColors.NAMES[s.getItemDamage()&15];}
}
