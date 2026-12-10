package dev.industrialtechnology.furniture;
import net.minecraft.item.ItemStack;import net.minecraft.nbt.NBTTagCompound;import net.minecraft.network.*;import net.minecraft.network.play.server.S35PacketUpdateTileEntity;
public final class TileKnifeBlock extends KitchenInventory {
    public TileKnifeBlock(){super(4);}
    public String getInventoryName(){return "container.industrialtech.knife_block";}
    public int getInventoryStackLimit(){return 1;}
    public static boolean knife(ItemStack s){if(s==null)return false;String id=net.minecraft.item.Item.itemRegistry.getNameForObject(s.getItem());return s.getItem().getToolClasses(s).contains("knife")||id!=null&&(id.endsWith(":knife")||id.endsWith("_knife"));}
    public boolean isItemValidForSlot(int i,ItemStack s){return knife(s);}
    public void markDirty(){super.markDirty();if(worldObj!=null&&!worldObj.isRemote)worldObj.markBlockForUpdate(xCoord,yCoord,zCoord);}
    public Packet getDescriptionPacket(){NBTTagCompound n=new NBTTagCompound();writeToNBT(n);return new S35PacketUpdateTileEntity(xCoord,yCoord,zCoord,1,n);}
    public void onDataPacket(NetworkManager net,S35PacketUpdateTileEntity p){readFromNBT(p.func_148857_g());}
}
