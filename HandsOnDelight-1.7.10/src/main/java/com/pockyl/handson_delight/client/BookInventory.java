package com.pockyl.handson_delight.client;

import java.util.*;
import com.pockyl.handson_delight.*;
import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.item.ItemStack;
import vectorwing.farmersdelight.legacy.*;

/** One original-style inventory/cursor/station pool per refresh, never per icon or comparison. */
final class BookInventory {
    static final class Owned {final boolean[] found;final boolean ready;Owned(boolean[] found,boolean ready){this.found=found;this.ready=ready;}}
    private final List<ItemStack> pool=new ArrayList<ItemStack>();
    BookInventory(EntityPlayer player,InventoryTile tile){
        if(player!=null){for(int i=0;i<36;i++)add(player.inventory.getStackInSlot(i));add(player.inventory.getItemStack());}
        int count=tile instanceof CookingPotTile?6:tile.getSizeInventory();for(int i=0;i<count;i++)add(tile.getStackInSlot(i));if(tile instanceof CuttingBoardTile)for(ItemStack s:StationHooks.state(tile).layers)add(s);
    }
    private void add(ItemStack s){if(!Stacks.empty(s))pool.add(s.copy());}
    Owned evaluate(RecipeBook.Entry entry){
        List<List<ItemStack>> inputs=entry.displayInputs();int[] left=new int[pool.size()];for(int i=0;i<left.length;i++)left[i]=pool.get(i).stackSize;boolean[] found=new boolean[inputs.size()];boolean ready=true;
        for(int i=0;i<found.length;i++){for(int j=0;j<left.length;j++)if(left[j]>0&&Stacks.matches(inputs.get(i),pool.get(j))){left[j]--;found[i]=true;break;}ready&=found[i];}return new Owned(found,ready);
    }
}
