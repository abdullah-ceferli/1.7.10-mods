package dev.industrialtechnology.blueprint;

import appeng.api.AEApi;
import appeng.api.config.Actionable;
import appeng.api.config.SecurityPermissions;
import appeng.api.networking.IGrid;
import appeng.api.networking.IGridNode;
import appeng.api.networking.energy.IEnergyGrid;
import appeng.api.networking.security.*;
import appeng.api.networking.storage.IStorageGrid;
import appeng.api.storage.IMEMonitor;
import appeng.api.storage.data.IAEItemStack;
import appeng.helpers.IInterfaceHost;
import net.minecraft.entity.player.EntityPlayerMP;
import net.minecraft.item.ItemStack;
import net.minecraft.nbt.NBTTagCompound;
import net.minecraft.tileentity.TileEntity;

final class BlueprintME implements BlueprintMaterials.Network {
    private final IMEMonitor<IAEItemStack> items;
    private final IEnergyGrid energy;
    private final PlayerSource source;
    private final boolean canReturn;

    private BlueprintME(IMEMonitor<IAEItemStack> items, IEnergyGrid energy, PlayerSource source, boolean canReturn) {
        this.items = items;
        this.energy = energy;
        this.source = source;
        this.canReturn = canReturn;
    }

    static boolean interfaceBlock(TileEntity tile) { return tile instanceof IInterfaceHost && tile instanceof IActionHost; }

    static void bind(EntityPlayerMP player, ItemStack stick, int x, int y, int z) {
        if (connect(player, player.worldObj.getTileEntity(x, y, z)) == null) {
            throw new IllegalArgumentException("Use an active ME Interface on a network that lets you extract items.");
        }
        NBTTagCompound link = new NBTTagCompound();
        link.setInteger("X", x);
        link.setInteger("Y", y);
        link.setInteger("Z", z);
        link.setInteger("Dimension", player.dimension);
        link.setString("World", worldName(player));
        link.setString("Owner", player.getUniqueID().toString());
        if (!stick.hasTagCompound()) stick.setTagCompound(new NBTTagCompound());
        stick.getTagCompound().setTag("BlueprintME", link);
        player.inventory.markDirty();
        player.inventoryContainer.detectAndSendChanges();
    }

    private static String worldName(EntityPlayerMP player) {
        return player.worldObj.getSaveHandler().getWorldDirectory().getName();
    }

    static BlueprintMaterials.Network open(EntityPlayerMP player, ItemStack stick) {
        if (!stick.hasTagCompound() || !stick.getTagCompound().hasKey("BlueprintME", 10)) return null;
        NBTTagCompound link = stick.getTagCompound().getCompoundTag("BlueprintME");
        if (player.dimension != link.getInteger("Dimension") || !worldName(player).equals(link.getString("World"))
                || !player.getUniqueID().toString().equals(link.getString("Owner"))) return null;
        int x = link.getInteger("X"), y = link.getInteger("Y"), z = link.getInteger("Z");
        return y >= 0 && y < player.worldObj.getHeight() && player.worldObj.getChunkProvider().chunkExists(x >> 4, z >> 4)
            ? connect(player, player.worldObj.getTileEntity(x, y, z)) : null;
    }

    private static BlueprintME connect(EntityPlayerMP player, TileEntity tile) {
        if (!interfaceBlock(tile)) return null;
        IActionHost host = (IActionHost) tile;
        IGridNode node = host.getActionableNode();
        if (node == null || !node.isActive()) return null;
        IGrid grid = node.getGrid();
        if (grid == null) return null;
        ISecurityGrid security = grid.getCache(ISecurityGrid.class);
        IEnergyGrid energy = grid.getCache(IEnergyGrid.class);
        IStorageGrid storage = grid.getCache(IStorageGrid.class);
        if (security == null || energy == null || storage == null || !energy.isNetworkPowered()
                || !security.hasPermission(player, SecurityPermissions.EXTRACT)) return null;
        return new BlueprintME(storage.getItemInventory(), energy, new PlayerSource(player, host),
            security.hasPermission(player, SecurityPermissions.INJECT));
    }

    @Override public int take(Blueprint.Material material, int count, boolean simulate) {
        IAEItemStack requested = AEApi.instance().storage().createItemStack(material.stack()).setStackSize(count);
        IAEItemStack found = simulate ? items.extractItems(requested, Actionable.SIMULATE, source)
            : AEApi.instance().storage().poweredExtraction(energy, items, requested, source);
        return found == null ? 0 : (int) Math.min(count, found.getStackSize());
    }

    @Override public int putBack(Blueprint.Material material, int count) {
        if (!canReturn) return count;
        IAEItemStack returned = AEApi.instance().storage().createItemStack(material.stack()).setStackSize(count);
        IAEItemStack left = items.injectItems(returned, Actionable.MODULATE, source);
        return left == null ? 0 : (int) left.getStackSize();
    }
}
