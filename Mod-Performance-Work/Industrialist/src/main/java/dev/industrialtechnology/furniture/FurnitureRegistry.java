package dev.industrialtechnology.furniture;

import cpw.mods.fml.common.registry.*;
import dev.industrialtechnology.core.*;
import net.minecraft.init.*;
import net.minecraft.item.*;
import net.minecraftforge.oredict.OreDictionary;

public final class FurnitureRegistry {
    public static final String[] WOODS={"oak","spruce","birch","jungle","acacia","dark_oak"};
    public static final BlockFurniture[] tables=new BlockFurniture[6],chairs=new BlockFurniture[6];
    public static ItemCushion cushion;
    public static final BlockSofa[] sofas=new BlockSofa[4];
    public static BlockKitchen fridge,knifeBlock;
    public static void register(){
        for(int i=0;i<6;i++){
            tables[i]=new BlockFurniture(i,false);chairs[i]=new BlockFurniture(i,true);
            GameRegistry.registerBlock(tables[i],ItemTable.class,WOODS[i]+"_table");
            GameRegistry.registerBlock(chairs[i],WOODS[i]+"_chair");
        }
        for(int d=0;d<4;d++){sofas[d]=new BlockSofa(d);if(d==0)GameRegistry.registerBlock(sofas[d],ItemSofa.class,"sofa");else GameRegistry.registerBlock(sofas[d],(Class<? extends ItemBlock>)null,"sofa_facing_"+d);}
        fridge=new BlockKitchen(true);knifeBlock=new BlockKitchen(false);
        GameRegistry.registerBlock(fridge,ItemFridge.class,"fridge");GameRegistry.registerBlock(knifeBlock,"knife_block");
        GameRegistry.registerTileEntity(TileFridge.class,"industrialtech:fridge");GameRegistry.registerTileEntity(TileKnifeBlock.class,"industrialtech:knife_block");
        cushion=new ItemCushion();GameRegistry.registerItem(cushion,"cushion");
        EntityRegistry.registerModEntity(EntitySeat.class,"furniture_seat",4,IndustrialTechnology.instance,64,20,false);
    }
    public static void recipes(){
        for(int i=0;i<6;i++){
            ItemStack planks=new ItemStack(Blocks.planks,1,i);
            GameRegistry.addRecipe(new ItemStack(tables[i],2),"PPP","S S","S S",'P',planks,'S',Items.stick);
            for(int style=0;style<4;style++)GameRegistry.addShapelessRecipe(new ItemStack(tables[i],1,((style+1)&3)<<2),new ItemStack(tables[i],1,style<<2));
            GameRegistry.addRecipe(new ItemStack(chairs[i],2),"P  ","PPP","S S",'P',planks,'S',Items.stick);
        }
        GameRegistry.addRecipe(new ItemStack(fridge),"III","ICI","ISI",'I',Items.iron_ingot,'C',Blocks.chest,'S',Blocks.snow);
        GameRegistry.addRecipe(new net.minecraftforge.oredict.ShapedOreRecipe(new ItemStack(knifeBlock),"PIP","PPP",'P',"plankWood",'I',Items.iron_ingot));
        for(int c=0;c<16;c++){
            GameRegistry.addRecipe(new net.minecraftforge.oredict.ShapedOreRecipe(new ItemStack(sofas[0],2,c),"W W","WWW","PPP",'W',new ItemStack(Blocks.wool,1,c),'P',"plankWood"));
            GameRegistry.addShapelessRecipe(new ItemStack(sofas[0],1,c),new ItemStack(sofas[0],1,OreDictionary.WILDCARD_VALUE),new ItemStack(Items.dye,1,15-c));
            // Carpet supplies the thin wool layer available in native 1.7.10.
            GameRegistry.addRecipe(new ItemStack(cushion,1,c),"WWW",'W',new ItemStack(Blocks.carpet,1,c));
            GameRegistry.addShapelessRecipe(new ItemStack(cushion,1,c),new ItemStack(cushion,1,OreDictionary.WILDCARD_VALUE),new ItemStack(Items.dye,1,15-c));
        }
    }
    private FurnitureRegistry(){}
}
