package dev.industrialtechnology.railway;

import net.minecraft.entity.Entity;
import net.minecraft.nbt.NBTTagCompound;
import net.minecraft.util.MathHelper;
import net.minecraft.world.World;

/** A temporary mount for one modeled chair. Vanilla tracks and synchronizes its rider. */
public final class RailPassengerSeat extends Entity {
    private EntityRollingStock coach;
    private double targetX, targetY, targetZ;
    private float targetYaw;
    private int interpolation;

    public RailPassengerSeat(World world) {
        super(world);
        setSize(.1F, .1F);
        noClip = true;
    }

    RailPassengerSeat(EntityRollingStock coach) {
        this(coach.worldObj);
        this.coach = coach;
    }

    @Override protected void entityInit() {}
    @Override public double getMountedYOffset() { return -.1; }
    @Override public boolean shouldRiderSit() { return true; }

    boolean occupied() {
        return !isDead && riddenByEntity != null && !riddenByEntity.isDead && riddenByEntity.ridingEntity == this;
    }

    @Override public void onUpdate() {
        super.onUpdate();
        if (!worldObj.isRemote) {
            if (!occupied() || coach == null || RailwayWorld.get(worldObj, coach.getUniqueID()) != coach) {
                setDead();
                return;
            }
        } else if (interpolation > 0) {
            int remaining = interpolation--;
            setPosition(posX + (targetX - posX) / remaining, posY + (targetY - posY) / remaining,
                    posZ + (targetZ - posZ) / remaining);
            rotationYaw += MathHelper.wrapAngleTo180_float(targetYaw - rotationYaw) / remaining;
        }
        updateRiderPosition();
    }

    @Override public void setPositionAndRotation2(double x, double y, double z, float yaw, float pitch, int ticks) {
        targetX = x;
        targetY = y;
        targetZ = z;
        targetYaw = yaw;
        interpolation = Math.max(1, ticks);
    }

    void moveWithCoach(double x, double y, double z, float yaw) {
        setPosition(x, y, z);
        rotationYaw = yaw;
        updateRiderPosition();
    }

    @Override public void setDead() {
        if (riddenByEntity != null && riddenByEntity.ridingEntity == this) riddenByEntity.mountEntity(null);
        super.setDead();
    }

    @Override public boolean writeMountToNBT(NBTTagCompound tag) { return false; }
    @Override public boolean writeToNBTOptional(NBTTagCompound tag) { return false; }
    @Override protected void readEntityFromNBT(NBTTagCompound tag) {}
    @Override protected void writeEntityToNBT(NBTTagCompound tag) {}
}
