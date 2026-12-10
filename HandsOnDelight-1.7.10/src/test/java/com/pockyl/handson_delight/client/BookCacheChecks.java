package com.pockyl.handson_delight.client;

import com.pockyl.handson_delight.*;
import java.util.*;
import net.minecraft.client.Minecraft;
import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.item.ItemStack;
import net.minecraft.init.*;
import vectorwing.farmersdelight.legacy.*;

public final class BookCacheChecks {
    private static void check(boolean value,String why){if(!value)throw new AssertionError(why);}
    public static int run(Minecraft mc)throws Exception{
        EntityPlayer p=mc.thePlayer;ItemStack[] old=new ItemStack[36];for(int i=0;i<36;i++){old[i]=p.inventory.mainInventory[i];p.inventory.mainInventory[i]=null;}ItemStack cursor=p.inventory.getItemStack();p.inventory.setItemStack(null);
        CuttingBoardTile tile=(CuttingBoardTile)mc.theWorld.getTileEntity(0,80,0);ItemStack input=tile.getStackInSlot(0);List<ItemStack> layers=new ArrayList<ItemStack>(StationHooks.state(tile).layers);tile.setInventorySlotContents(0,null);StationHooks.state(tile).layers.clear();
        try{
            StationScreen screen=new StationScreen(tile,0);BookTabs.put("CuttingBoardTile",null);BookTabs.put("CuttingBoardTile.ready",null);screen.book=new FoldingBook(screen);InventoryDrawer drawer=new InventoryDrawer(screen);
            check(screen.book.visibleRecipes()==screen.book.recipes(),"Empty default inventory must show every installed board recipe");
            java.lang.reflect.Method usable=InventoryDrawer.class.getDeclaredMethod("usableSlot",int.class);usable.setAccessible(true);p.inventory.mainInventory[35]=new ItemStack(Blocks.bedrock);check(!(Boolean)usable.invoke(drawer,35),"Unrelated bedrock leaked into compact drawer");p.inventory.mainInventory[35]=new ItemStack(Items.beef);check((Boolean)usable.invoke(drawer,35),"Replacing a cached slot with food was not detected");p.inventory.mainInventory[35]=null;check(!(Boolean)usable.invoke(drawer,35),"Empty slot retained a stale food cache");
            RecipeBook.Entry recipe=null;for(RecipeBook.Entry e:screen.book.catalog())if(e.assembly!=null&&e.inputs.size()>=2){recipe=e;break;}check(recipe!=null,"No assembly recipe");
            for(int i=0;i<recipe.inputs.size();i++)p.inventory.mainInventory[i]=Stacks.copy(recipe.inputs.get(i).get(0),1);
            check(new BookInventory(p,tile).evaluate(recipe).ready,"Exact ingredient pool was not ready");ItemStack first=p.inventory.mainInventory[0];p.inventory.mainInventory[0]=null;check(!new BookInventory(p,tile).evaluate(recipe).ready,"Missing ingredient was counted twice");p.inventory.setItemStack(first);check(new BookInventory(p,tile).evaluate(recipe).ready,"Carried ingredient was excluded");p.inventory.setItemStack(null);tile.setInventorySlotContents(0,first);check(new BookInventory(p,tile).evaluate(recipe).ready,"Ingredient already on board was excluded");check(first.stackSize==1,"Readiness calculation consumed actual ingredients");
            tile.setInventorySlotContents(0,null);for(int i=0;i<36;i++)p.inventory.mainInventory[i]=null;BookTabs.put("CuttingBoardTile","recent");FoldingBook recent=new FoldingBook(screen);check(recent.visibleRecipes()>0,"An empty remembered Recent tab hid the catalog");BookTabs.put("CuttingBoardTile",null);
            return 10;
        }finally{for(int i=0;i<36;i++)p.inventory.mainInventory[i]=old[i];p.inventory.setItemStack(cursor);tile.setInventorySlotContents(0,input);StationHooks.state(tile).layers.clear();StationHooks.state(tile).layers.addAll(layers);BookTabs.put("CuttingBoardTile",null);BookTabs.put("CuttingBoardTile.ready",null);}
    }
}
