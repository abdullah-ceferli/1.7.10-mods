package dev.industrialtechnology.blueprint;

import cpw.mods.fml.common.Loader;
import java.util.*;
import net.minecraft.entity.player.EntityPlayerMP;
import net.minecraft.item.ItemStack;
import net.minecraft.nbt.NBTTagCompound;

final class BlueprintMaterials {
    interface Network {
        int take(Blueprint.Material material, int count, boolean simulate);
        int putBack(Blueprint.Material material, int count);
    }

    private final EntityPlayerMP player;
    private final Network network;
    private final Map<Blueprint.Material, Integer> reservedInventory = new LinkedHashMap<>();
    private final Map<Blueprint.Material, Integer> reservedNetwork = new LinkedHashMap<>();

    BlueprintMaterials(EntityPlayerMP player, ItemStack stick) {
        this.player = player;
        network = Loader.isModLoaded("appliedenergistics2") ? BlueprintME.open(player, stick) : null;
    }

    boolean linked() { return network != null; }
    int inME(Blueprint.Material material, int limit) {
        return network == null || material.stack() == null ? 0 : network.take(material, limit, true);
    }

    int carried(Blueprint.Material material) {
        ItemStack template = material.stack();
        int count = 0;
        for (ItemStack stack : player.inventory.mainInventory) {
            if (matches(stack, template)) count += stack.stackSize;
        }
        return count;
    }

    void reserve(Map<Blueprint.Material, Integer> required) {
        if (player.capabilities.isCreativeMode) return;
        for (Map.Entry<Blueprint.Material, Integer> entry : required.entrySet()) {
            int missing = entry.getValue() - carried(entry.getKey());
            if (missing > 0 && inME(entry.getKey(), missing) < missing) {
                throw new IllegalArgumentException("Missing " + entry.getKey().stack().getDisplayName() + ". Build did not start.");
            }
        }
        for (Map.Entry<Blueprint.Material, Integer> entry : required.entrySet()) {
            Blueprint.Material material = entry.getKey();
            int requested = entry.getValue();
            int removed = takeInventory(material.stack(), requested);
            if (removed > 0) reservedInventory.put(material, removed);
            if (removed < requested) {
                int pulled = network == null ? 0 : network.take(material, requested - removed, false);
                if (pulled > 0) reservedNetwork.put(material, pulled);
                if (removed + pulled != requested) throw new IllegalArgumentException("ME could not supply the complete build.");
            }
        }
    }

    private int takeInventory(ItemStack template, int count) {
        int taken = 0;
        for (int slot = 0; slot < player.inventory.mainInventory.length && taken < count; slot++) {
            ItemStack stack = player.inventory.mainInventory[slot];
            if (matches(stack, template)) {
                ItemStack removed = player.inventory.decrStackSize(slot, Math.min(stack.stackSize, count - taken));
                if (removed != null) taken += removed.stackSize;
            }
        }
        return taken;
    }

    private static boolean matches(ItemStack stack, ItemStack template) {
        return stack != null && template != null && stack.stackSize > 0 && !stack.hasTagCompound()
            && stack.getItem() == template.getItem() && stack.getItemDamage() == template.getItemDamage();
    }

    void refund() {
        for (Map.Entry<Blueprint.Material, Integer> entry : reservedNetwork.entrySet()) {
            int left;
            try { left = network.putBack(entry.getKey(), entry.getValue()); }
            catch (RuntimeException e) { left = entry.getValue(); }
            give(entry.getKey(), left);
        }
        for (Map.Entry<Blueprint.Material, Integer> entry : reservedInventory.entrySet()) give(entry.getKey(), entry.getValue());
    }

    private void give(Blueprint.Material material, int count) {
        while (count > 0) {
            ItemStack stack = material.stack();
            stack.stackSize = Math.min(count, stack.getMaxStackSize());
            count -= stack.stackSize;
            player.inventory.addItemStackToInventory(stack);
            if (stack.stackSize > 0) player.entityDropItem(stack, 0);
        }
    }
}
