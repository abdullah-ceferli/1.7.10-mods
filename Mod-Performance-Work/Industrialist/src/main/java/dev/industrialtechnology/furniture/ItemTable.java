package dev.industrialtechnology.furniture;
import java.util.List;
import cpw.mods.fml.relauncher.*;
import net.minecraft.block.Block;
import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.item.*;
import net.minecraft.util.StatCollector;
/** Only leg style is stored on the item; block rotation is chosen when placed. */
public final class ItemTable extends ItemBlock {
    public static final String[] STYLES={"",".left_legs",".right_legs",".no_legs"};
    public ItemTable(Block b){super(b);setHasSubtypes(true);setMaxDamage(0);}
    @Override public int getMetadata(int damage){return damage&12;}
    @Override public String getUnlocalizedName(ItemStack s){return field_150939_a.getUnlocalizedName()+STYLES[(s.getItemDamage()>>2)&3];}
    @SideOnly(Side.CLIENT) @Override @SuppressWarnings({"rawtypes","unchecked"}) public void addInformation(ItemStack stack,EntityPlayer p,List info,boolean advanced){info.add(StatCollector.translateToLocal("industrialtech.table.cycle"));}
}
