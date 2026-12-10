package dev.industrialtechnology.furniture;
import net.minecraft.inventory.ISidedInventory;
import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.item.ItemStack;
import net.minecraft.nbt.*;
import net.minecraft.tileentity.TileEntity;
/** Container slot synchronization handles fridges; only four display slots need block packets. */
public abstract class KitchenInventory extends TileEntity implements ISidedInventory {
    protected final ItemStack[] items;private final int[] slots;
    protected KitchenInventory(int size){items=new ItemStack[size];slots=new int[size];for(int i=0;i<size;i++)slots[i]=i;}
    public boolean canUpdate(){return false;}
    public int getSizeInventory(){return items.length;}
    public ItemStack getStackInSlot(int i){return i>=0&&i<items.length?items[i]:null;}
    public ItemStack decrStackSize(int i,int n){ItemStack s=getStackInSlot(i);if(s==null||n<=0)return null;ItemStack result;if(s.stackSize<=n){result=s;items[i]=null;}else result=s.splitStack(n);markDirty();return result;}
    public ItemStack getStackInSlotOnClosing(int i){return decrStackSize(i,Integer.MAX_VALUE);}
    public void setInventorySlotContents(int i,ItemStack s){if(i<0||i>=items.length)return;if(s!=null&&!isItemValidForSlot(i,s))return;items[i]=s;if(s!=null)s.stackSize=Math.min(s.stackSize,Math.min(getInventoryStackLimit(),s.getMaxStackSize()));markDirty();}
    public boolean hasCustomInventoryName(){return false;}
    public boolean isUseableByPlayer(EntityPlayer p){return worldObj!=null&&worldObj.getTileEntity(xCoord,yCoord,zCoord)==this&&p.getDistanceSq(xCoord+.5,yCoord+.5,zCoord+.5)<=64;}
    public void openInventory(){}public void closeInventory(){}
    public int getInventoryStackLimit(){return 64;}
    public boolean isItemValidForSlot(int i,ItemStack s){return s!=null;}
    public int[] getAccessibleSlotsFromSide(int s){return slots;}
    public boolean canInsertItem(int i,ItemStack s,int side){return isItemValidForSlot(i,s);}
    public boolean canExtractItem(int i,ItemStack s,int side){return true;}
    public void writeToNBT(NBTTagCompound n){super.writeToNBT(n);NBTTagList list=new NBTTagList();for(int i=0;i<items.length;i++)if(items[i]!=null){NBTTagCompound row=new NBTTagCompound();row.setByte("Slot",(byte)i);items[i].writeToNBT(row);list.appendTag(row);}n.setTag("Items",list);}
    public void readFromNBT(NBTTagCompound n){super.readFromNBT(n);java.util.Arrays.fill(items,null);NBTTagList list=n.getTagList("Items",10);for(int j=0;j<list.tagCount();j++){NBTTagCompound row=list.getCompoundTagAt(j);int i=row.getByte("Slot")&255;if(i<items.length)items[i]=ItemStack.loadItemStackFromNBT(row);}}
}
