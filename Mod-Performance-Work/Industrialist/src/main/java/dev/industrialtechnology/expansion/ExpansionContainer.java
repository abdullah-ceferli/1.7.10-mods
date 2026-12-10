package dev.industrialtechnology.expansion;
import net.minecraft.inventory.*;import net.minecraft.entity.player.*;import net.minecraft.item.*;import net.minecraft.nbt.*;import dev.industrialtechnology.railway.*;import dev.industrialtechnology.core.IndustrialTechnology;
public final class ExpansionContainer extends Container {
 public final EntityRollingStock train;public final TileRailStation station;private NBTTagCompound previous;private int ticks,actions;private long actionAt=Long.MIN_VALUE;public final int playerStart;
 public static final int TOP = 17, SLOT = 18;
 public ExpansionContainer(EntityPlayer player, EntityRollingStock train, TileRailStation station) {
  this.train = train;
  this.station = station;
  if (station != null && station.kind() != 0) {
   for (int i = 0; i < 9; i++) addSlotToContainer(new Slot(station, i, 8 + i * SLOT, TOP + 3 * SLOT + 1));
  }
  if (freight()) {
   for (int i = 0; i < WagonInventory.SLOTS; i++) {
    addSlotToContainer(new Slot(train.cargo, i, 8 + i % 9 * SLOT, TOP + i / 9 * SLOT + 1));
   }
  }
  playerStart = inventorySlots.size();
  int left = playerLeft() + 8;
  int top = playerTop() + 10;
  for (int row = 0; row < 3; row++) {
   for (int column = 0; column < 9; column++) {
    addSlotToContainer(new Slot(player.inventory, 9 + row*9 + column, left + SLOT*column, top + SLOT*row));
   }
  }
  for (int column = 0; column < 9; column++) addSlotToContainer(new Slot(player.inventory, column, left + SLOT*column, top + 58));
 }
 public boolean firebox() { return train != null && train.stock == StockType.STEAM; }
 public boolean freight() { return train != null && train.stock == StockType.FREIGHT; }
 public boolean tankScreen() { return train != null && train.stock.electric() && !train.handCar(); }
 public int columns() { return tankScreen() ? 10 : 9; }
 public int topRows() { return tankScreen() || station != null ? 4 : freight() ? 3 : firebox() ? 2 : 1; }
 public int playerLeft() { return (columns() - 9) * SLOT / 2; }
 public int playerTop() { return TOP + topRows() * SLOT + (columns() > 9 ? 7 : 4); }
 @Override public boolean canInteractWith(EntityPlayer p){if(train!=null)return !train.isDead&&p.worldObj==train.worldObj&&train.permitted(p)&&(p.ridingEntity==train||p.getDistanceSqToEntity(train)<256);if(station!=null)return station.usable(p);return false;}
 public NBTTagCompound snapshot(){return train!=null?train.snapshot():station!=null?station.snapshot():new NBTTagCompound();}public void send(EntityPlayerMP p){IndustrialTechnology.network.sendTo(new ExpansionSnapshot(windowId,snapshot()),p);}
 @Override public void addCraftingToCrafters(ICrafting c){super.addCraftingToCrafters(c);if(c instanceof EntityPlayerMP){if(train!=null&&train.stock==StockType.FREIGHT)train.setCargoViewed(true);send((EntityPlayerMP)c);}}@Override public void detectAndSendChanges(){super.detectAndSendChanges();if(++ticks<10)return;ticks=0;NBTTagCompound n=snapshot();if(n.equals(previous))return;previous=n;for(Object c:crafters)if(c instanceof EntityPlayerMP)send((EntityPlayerMP)c);}
 @Override public void onContainerClosed(EntityPlayer player){super.onContainerClosed(player);if(train!=null&&!player.worldObj.isRemote&&train.stock==StockType.FREIGHT)train.setCargoViewed(false);}
 public boolean actionAllowed(EntityPlayer p){long now=p.worldObj.getTotalWorldTime();if(actionAt!=now){actionAt=now;actions=0;}return ++actions<=8;}
 public void logicalClick(EntityPlayer p,int slot,boolean one,boolean toInventory){if(!firebox()||!train.permitted(p)||slot!=0)return;LogicalCargo cargo=train.fuel;ItemStack cursor=p.inventory.getItemStack();if(cursor!=null&&!toInventory){int n=cargo.insert(slot,cursor,one?1:cursor.stackSize,false);cursor.stackSize-=n;if(cursor.stackSize<=0)p.inventory.setItemStack(null);}else{ItemStack out=cargo.extract(slot,one?1:64,true);if(out==null)return;if(toInventory){int before=out.stackSize;p.inventory.addItemStackToInventory(out);int inserted=before-out.stackSize;cargo.extract(slot,inserted,false);}else if(cursor==null){p.inventory.setItemStack(cargo.extract(slot,one?1:64,false));}}p.inventory.markDirty();if(p instanceof EntityPlayerMP){((EntityPlayerMP)p).updateHeldItem();send((EntityPlayerMP)p);}}
 @Override public ItemStack transferStackInSlot(EntityPlayer player, int index) {
  if (index < 0 || index >= inventorySlots.size()) return null;
  Slot slot = (Slot) inventorySlots.get(index);
  ItemStack stack = slot.getStack();
  if (stack == null) return null;
  ItemStack original = stack.copy();
  if (firebox()) {
   stack.stackSize -= train.fuel.insert(0, stack, stack.stackSize, false);
  } else if (freight() || station != null && station.kind() != 0) {
   if (index < playerStart) {
    if (!mergeItemStack(stack, playerStart, inventorySlots.size(), true)) return null;
   } else {
    if (freight() && !train.cargo.isItemValidForSlot(0, stack)) return null;
    if (!mergeItemStack(stack, 0, playerStart, false)) return null;
   }
  } else return null;
  if (stack.stackSize == original.stackSize) return null;
  if (stack.stackSize <= 0) slot.putStack(null); else slot.onSlotChanged();
  return original;
 }
}
