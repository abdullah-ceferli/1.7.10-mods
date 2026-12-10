package dev.industrialtechnology.railway;

import cofh.api.energy.IEnergyReceiver;
import dev.industrialtechnology.expansion.ExpansionConfig;
import net.minecraft.nbt.NBTTagCompound;
import net.minecraft.tileentity.TileEntity;
import net.minecraftforge.common.util.ForgeDirection;

public final class TileRailFeeder extends TileEntity implements IEnergyReceiver {
    public static final int CAPACITY = 2000000;
    private int energy, received, sent;
    private long budgetTick = Long.MIN_VALUE;

    @Override public boolean canUpdate() { return false; }

    @Override public void validate() {
        super.validate();
        RailPower.invalidate(worldObj);
    }

    @Override public void invalidate() {
        RailPower.invalidate(worldObj);
        super.invalidate();
    }

    @Override public void onChunkUnload() {
        RailPower.invalidate(worldObj);
        super.onChunkUnload();
    }

    private void beginTick() {
        long now = worldObj.getTotalWorldTime();
        if (now != budgetTick) {
            budgetTick = now;
            received = sent = 0;
        }
    }

    void charge(EntityRollingStock train) {
        if (energy == 0 || isInvalid() || !worldObj.getChunkProvider().chunkExists(xCoord >> 4, zCoord >> 4)) return;
        beginTick();
        int amount = train.charge(Math.min(energy, ExpansionConfig.chargeRate - sent), false);
        if (amount > 0) {
            energy -= amount;
            sent += amount;
            markDirty();
        }
    }

    @Override public boolean canConnectEnergy(ForgeDirection side) { return side != ForgeDirection.UNKNOWN; }
    @Override public int getEnergyStored(ForgeDirection side) { return energy; }
    @Override public int getMaxEnergyStored(ForgeDirection side) { return CAPACITY; }

    @Override public int receiveEnergy(ForgeDirection side, int request, boolean simulate) {
        if (worldObj == null || worldObj.isRemote || request <= 0) return 0;
        beginTick();
        int amount = Math.min(request, Math.min(CAPACITY - energy, ExpansionConfig.chargeRate - received));
        if (!simulate && amount > 0) {
            received += amount;
            energy += amount;
            markDirty();
        }
        return Math.max(0, amount);
    }

    @Override public void writeToNBT(NBTTagCompound tag) {
        super.writeToNBT(tag);
        tag.setInteger("RF", energy);
    }

    @Override public void readFromNBT(NBTTagCompound tag) {
        super.readFromNBT(tag);
        energy = Math.max(0, Math.min(CAPACITY, tag.getInteger("RF")));
    }
}
