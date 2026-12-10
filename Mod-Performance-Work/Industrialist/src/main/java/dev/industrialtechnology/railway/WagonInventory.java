package dev.industrialtechnology.railway;

import java.util.ArrayDeque;
import java.util.Arrays;
import java.util.Deque;
import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.inventory.IInventory;
import net.minecraft.item.ItemStack;
import net.minecraft.nbt.NBTTagCompound;
import net.minecraft.nbt.NBTTagList;

/** Regular freight slots with a reserve for cargo carried forward from older saves. */
public final class WagonInventory implements IInventory {
    public static final int SLOTS = 27;
    private final ItemStack[] items = new ItemStack[SLOTS];
    private final Deque<ItemStack> reserve = new ArrayDeque<>();

    public int count(int slot) {
        ItemStack item = getStackInSlot(slot);
        return item == null ? 0 : item.stackSize;
    }

    public int free(int slot) {
        ItemStack item = getStackInSlot(slot);
        return item == null ? getInventoryStackLimit() : limit(item) - item.stackSize;
    }

    public int insert(int slot, ItemStack stack, int requested, boolean simulate) {
        if (!isItemValidForSlot(slot, stack) || requested <= 0) return 0;
        ItemStack existing = items[slot];
        if (existing != null && (!existing.isItemEqual(stack) || !ItemStack.areItemStackTagsEqual(existing, stack))) return 0;
        int quantity = Math.min(Math.min(requested, stack.stackSize), limit(stack) - count(slot));
        if (quantity > 0 && !simulate) {
            if (existing == null) {
                items[slot] = stack.copy();
                items[slot].stackSize = quantity;
            } else {
                existing.stackSize += quantity;
            }
        }
        return Math.max(0, quantity);
    }

    public ItemStack extract(int slot, int requested, boolean simulate) {
        ItemStack item = getStackInSlot(slot);
        if (item == null || requested <= 0) return null;
        if (!simulate) return decrStackSize(slot, requested);
        ItemStack result = item.copy();
        result.stackSize = Math.min(requested, result.stackSize);
        return result;
    }

    public int total() {
        int count = 0;
        for (ItemStack item : items) if (item != null) count += item.stackSize;
        for (ItemStack item : reserve) count += item.stackSize;
        return count;
    }

    public double mass() {
        double mass = 0;
        for (ItemStack item : items) if (item != null) mass += item.stackSize * CargoMass.of(item);
        for (ItemStack item : reserve) mass += item.stackSize * CargoMass.of(item);
        return mass;
    }

    public void write(NBTTagCompound root) {
        NBTTagList stored = new NBTTagList();
        for (int i = 0; i < items.length; i++) {
            if (items[i] == null) continue;
            NBTTagCompound tag = new NBTTagCompound();
            items[i].writeToNBT(tag);
            tag.setByte("Slot", (byte) i);
            stored.appendTag(tag);
        }
        root.setTag("FreightItems", stored);
        NBTTagList pending = new NBTTagList();
        for (ItemStack item : reserve) {
            NBTTagCompound tag = new NBTTagCompound();
            item.writeToNBT(tag);
            pending.appendTag(tag);
        }
        root.setTag("FreightReserve", pending);
    }

    public void read(NBTTagCompound root) {
        Arrays.fill(items, null);
        reserve.clear();
        if (root.hasKey("FreightItems", 9)) {
            NBTTagList stored = root.getTagList("FreightItems", 10);
            for (int i = 0; i < stored.tagCount() && i < SLOTS; i++) {
                NBTTagCompound tag = stored.getCompoundTagAt(i);
                int slot = tag.getByte("Slot") & 255;
                ItemStack item = readStack(tag);
                if (slot < SLOTS && items[slot] == null) items[slot] = item;
            }
            NBTTagList pending = root.getTagList("FreightReserve", 10);
            for (int i = 0; i < pending.tagCount() && i < 900; i++) {
                ItemStack item = readStack(pending.getCompoundTagAt(i));
                if (item != null) reserve.addLast(item);
            }
        } else {
            LogicalCargo legacy = new LogicalCargo(3, false);
            legacy.load(root.getTagList("Cargo", 10));
            for (int i = 0; i < legacy.slots(); i++) {
                ItemStack stack;
                while ((stack = legacy.extract(i, 64, false)) != null) reserve.addLast(stack);
            }
        }
        fillReserve();
    }

    public boolean hasReserve() { return !reserve.isEmpty(); }

    // Refill at the next inventory update, after the cursor operation has completed.
    public void fillReserve() {
        for (int i = 0; i < items.length && !reserve.isEmpty(); i++) {
            if (items[i] == null) items[i] = reserve.removeFirst();
        }
    }

    private ItemStack readStack(NBTTagCompound tag) {
        ItemStack item = ItemStack.loadItemStackFromNBT(tag);
        if (item == null || item.stackSize <= 0 || !CargoTagLimits.valid(item.getTagCompound())) return null;
        item.stackSize = Math.min(item.stackSize, limit(item));
        return item;
    }

    private int limit(ItemStack item) { return Math.min(getInventoryStackLimit(), item.getMaxStackSize()); }
    @Override public int getSizeInventory() { return items.length; }
    @Override public ItemStack getStackInSlot(int slot) { return slot >= 0 && slot < items.length ? items[slot] : null; }
    @Override public ItemStack decrStackSize(int slot, int quantity) {
        ItemStack item = getStackInSlot(slot);
        if (item == null || quantity <= 0) return null;
        if (quantity < item.stackSize) return item.splitStack(quantity);
        items[slot] = null;
        return item;
    }
    @Override public ItemStack getStackInSlotOnClosing(int slot) { return decrStackSize(slot, Integer.MAX_VALUE); }
    @Override public void setInventorySlotContents(int slot, ItemStack item) {
        if (slot < 0 || slot >= items.length) return;
        items[slot] = item;
        if (item != null) item.stackSize = Math.min(item.stackSize, limit(item));
    }
    @Override public String getInventoryName() { return "Freight"; }
    @Override public boolean hasCustomInventoryName() { return false; }
    @Override public int getInventoryStackLimit() { return 64; }
    @Override public void markDirty() {}
    @Override public boolean isUseableByPlayer(EntityPlayer player) { return true; }
    @Override public void openInventory() {}
    @Override public void closeInventory() {}
    @Override public boolean isItemValidForSlot(int slot, ItemStack stack) {
        return slot >= 0 && slot < items.length && stack != null && stack.stackSize > 0
                && CargoTagLimits.valid(stack.getTagCompound());
    }
}
