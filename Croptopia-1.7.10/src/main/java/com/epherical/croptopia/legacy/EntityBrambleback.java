package com.epherical.croptopia.legacy;

import cpw.mods.fml.relauncher.Side;
import cpw.mods.fml.relauncher.SideOnly;
import net.minecraft.block.Block;
import net.minecraft.entity.Entity;
import net.minecraft.entity.EntityLivingBase;
import net.minecraft.entity.SharedMonsterAttributes;
import net.minecraft.entity.ai.EntityAIAttackOnCollide;
import net.minecraft.entity.ai.EntityAIHurtByTarget;
import net.minecraft.entity.ai.EntityAILookIdle;
import net.minecraft.entity.ai.EntityAINearestAttackableTarget;
import net.minecraft.entity.ai.EntityAISwimming;
import net.minecraft.entity.ai.EntityAIWander;
import net.minecraft.entity.ai.EntityAIWatchClosest;
import net.minecraft.entity.monster.EntityMob;
import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.init.Blocks;
import net.minecraft.item.ItemStack;
import net.minecraft.util.DamageSource;
import net.minecraft.world.World;

public final class EntityBrambleback extends EntityMob {
    private static final String SOUND = "croptopia:brambleback.";
    private static final byte LUNGE = 4;
    private static final byte BELLOW = 11;
    private static final int LUNGE_TICKS = 10;
    private static final int BELLOW_TICKS = 20;
    private static final double BELLOW_RADIUS = 3.5D;
    private int lungeTicks;
    private int bellowTicks;
    private int bellowCooldown = 100;

    public EntityBrambleback(World world) {
        super(world);
        setSize(1.85F, 2.05F);
        experienceValue = 20;
        stepHeight = 1.0F;
        tasks.addTask(0, new EntityAISwimming(this));
        tasks.addTask(1, new EntityAIAttackOnCollide(this, 1.15D, true));
        tasks.addTask(2, new EntityAIWander(this, 0.75D));
        tasks.addTask(3, new EntityAIWatchClosest(this, EntityPlayer.class, 8.0F));
        tasks.addTask(4, new EntityAILookIdle(this));
        targetTasks.addTask(0, new EntityAIHurtByTarget(this, false));
        targetTasks.addTask(1, new EntityAINearestAttackableTarget(this, EntityPlayer.class, 0, true));
    }

    @Override protected void applyEntityAttributes() {
        super.applyEntityAttributes();
        getEntityAttribute(SharedMonsterAttributes.maxHealth).setBaseValue(100.0D);
        getEntityAttribute(SharedMonsterAttributes.attackDamage).setBaseValue(12.0D);
        getEntityAttribute(SharedMonsterAttributes.movementSpeed).setBaseValue(0.30D);
        getEntityAttribute(SharedMonsterAttributes.knockbackResistance).setBaseValue(0.75D);
        getEntityAttribute(SharedMonsterAttributes.followRange).setBaseValue(24.0D);
    }

    @Override protected boolean isAIEnabled() {
        return true;
    }

    @Override protected boolean canDespawn() {
        return false;
    }

    @Override public boolean getCanSpawnHere() {
        return false;
    }

    @Override public float getBlockPathWeight(int x, int y, int z) {
        return worldObj.getBlock(x, y - 1, z) == Blocks.grass ? 10.0F : worldObj.getLightBrightness(x, y, z) - 0.5F;
    }

    @Override public boolean attackEntityAsMob(Entity target) {
        if (bellowTicks > 0 || !super.attackEntityAsMob(target)) return false;
        lungeTicks = LUNGE_TICKS;
        worldObj.setEntityState(this, LUNGE);
        playSound(SOUND + "lunge", 1.0F, getSoundPitch());
        pushAway(target, 0.85D);
        return true;
    }

    @Override public void onLivingUpdate() {
        super.onLivingUpdate();
        if (lungeTicks > 0) --lungeTicks;
        if (bellowTicks > 0) {
            --bellowTicks;
            if (bellowTicks == 6 && !worldObj.isRemote) releaseBellow();
        }
        if (worldObj.isRemote) return;
        if (bellowCooldown > 0) --bellowCooldown;
        EntityLivingBase target = getAttackTarget();
        if (bellowCooldown == 0 && lungeTicks == 0 && target != null && target.isEntityAlive()
                && getDistanceSqToEntity(target) < BELLOW_RADIUS * BELLOW_RADIUS && canEntityBeSeen(target)) {
            bellowCooldown = 160;
            bellowTicks = BELLOW_TICKS;
            worldObj.setEntityState(this, BELLOW);
            playSound(SOUND + "bellow", 1.25F, getSoundPitch());
        }
    }

    private void releaseBellow() {
        for (Object nearby : worldObj.getEntitiesWithinAABB(EntityPlayer.class,
                boundingBox.expand(BELLOW_RADIUS, 1.0D, BELLOW_RADIUS))) {
            EntityPlayer player = (EntityPlayer) nearby;
            if (getDistanceSqToEntity(player) <= BELLOW_RADIUS * BELLOW_RADIUS && canEntityBeSeen(player)
                    && player.attackEntityFrom(DamageSource.causeMobDamage(this), 6.0F)) {
                pushAway(player, 0.95D);
            }
        }
    }

    private void pushAway(Entity target, double strength) {
        double x = target.posX - posX;
        double z = target.posZ - posZ;
        double length = Math.sqrt(x * x + z * z);
        if (length > 0.01D) target.addVelocity(x / length * strength, 0.18D, z / length * strength);
    }

    @Override @SideOnly(Side.CLIENT)
    public void handleHealthUpdate(byte status) {
        if (status == LUNGE) lungeTicks = LUNGE_TICKS;
        else if (status == BELLOW) bellowTicks = BELLOW_TICKS;
        else super.handleHealthUpdate(status);
    }

    @SideOnly(Side.CLIENT) public float lungeProgress(float partialTick) {
        return lungeTicks == 0 ? 0.0F : 1.0F - (lungeTicks - partialTick) / LUNGE_TICKS;
    }

    @SideOnly(Side.CLIENT) public float bellowProgress(float partialTick) {
        return bellowTicks == 0 ? 0.0F : 1.0F - (bellowTicks - partialTick) / BELLOW_TICKS;
    }

    @Override protected void dropFewItems(boolean hitByPlayer, int looting) {
        ItemStack meat = Port.CONTENT.stack(isBurning() ? "cooked_ravager_meat" : "raw_ravager_meat");
        meat.stackSize = 2 + rand.nextInt(2 + looting);
        entityDropItem(meat, 0.0F);
    }

    @Override protected String getLivingSound() { return SOUND + "idle"; }
    @Override protected String getHurtSound() { return SOUND + "hurt"; }
    @Override protected String getDeathSound() { return SOUND + "death"; }

    @Override protected void func_145780_a(int x, int y, int z, Block block) {
        playSound(SOUND + "step", 0.48F, getSoundPitch());
    }
}
