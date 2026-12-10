package dev.industrialtechnology.furniture;

import net.minecraft.block.Block;
import net.minecraft.entity.*;
import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.item.ItemStack;
import net.minecraft.nbt.NBTTagCompound;
import net.minecraft.util.*;
import net.minecraft.world.World;

/** A persistent cushion or a short-lived invisible chair mount. No equipment is replaced. */
public final class EntitySeat extends Entity {
    public EntitySeat(World w){super(w);setSize(1F,.25F);noClip=true;}
    public EntitySeat(World w,int x,int y,int z,double top,boolean cushion,int color){this(w);dataWatcher.updateObject(20,(byte)(cushion?1:0));dataWatcher.updateObject(21,(byte)(color&15));dataWatcher.updateObject(22,x);dataWatcher.updateObject(23,y);dataWatcher.updateObject(24,z);dataWatcher.updateObject(25,(float)top);setPosition(x+.5,y+top,z+.5);}
    @Override protected void entityInit(){dataWatcher.addObject(20,(byte)0);dataWatcher.addObject(21,(byte)0);dataWatcher.addObject(22,0);dataWatcher.addObject(23,0);dataWatcher.addObject(24,0);dataWatcher.addObject(25,0F);}
    public boolean cushion(){return dataWatcher.getWatchableObjectByte(20)!=0;}
    public int color(){return dataWatcher.getWatchableObjectByte(21)&15;}
    public int anchorX(){return dataWatcher.getWatchableObjectInt(22);}
    public int anchorY(){return dataWatcher.getWatchableObjectInt(23);}
    public int anchorZ(){return dataWatcher.getWatchableObjectInt(24);}
    public static double supportTop(World w,int x,int y,int z){if(!w.blockExists(x,y,z)||w.isAirBlock(x,y,z))return -1;Block b=w.getBlock(x,y,z);if(b instanceof BlockFurniture&&((BlockFurniture)b).chair)return .5625;if(b instanceof BlockSofa)return .5;if(b.getMaterial().isLiquid())return -1;b.setBlockBoundsBasedOnState(w,x,y,z);AxisAlignedBB box=b.getCollisionBoundingBoxFromPool(w,x,y,z);return box==null?-1:box.maxY-y;}
    public static boolean clearance(World w,double x,double y,double z,EntityPlayer p){return w.getCollidingBoundingBoxes(p,AxisAlignedBB.getBoundingBox(x-.29,y+.4,z-.29,x+.29,y+1.35,z+.29)).isEmpty();}
    public boolean sit(EntityPlayer p){
        if(worldObj.isRemote||isDead||p.isDead||p.ridingEntity!=null||riddenByEntity!=null||p.isSneaking()||p.worldObj!=worldObj||p.getDistanceSqToEntity(this)>36||!worldObj.canMineBlock(p,anchorX(),anchorY(),anchorZ())||!clearance(worldObj,posX,posY+getMountedYOffset(),posZ,p))return false;
        p.mountEntity(this);p.fallDistance=0;updateRiderPosition();return p.ridingEntity==this;
    }
    @Override public boolean interactFirst(EntityPlayer p){if(!cushion())return false;if(!worldObj.isRemote)sit(p);return true;}
    // Native RenderPlayer subtracts yOffset; the riding biped's rear thigh contacts
    // the surface about 0.6 blocks above its feet. Include the cushion's thickness.
    @Override public double getMountedYOffset(){return (cushion()?.25:0)-.1;}
    @cpw.mods.fml.relauncher.SideOnly(cpw.mods.fml.relauncher.Side.CLIENT)
    @Override public void setPositionAndRotation2(double x,double y,double z,float yaw,float pitch,int ticks){
        // Native S18 handling adds 1/64 to Y, then Entity lifts intersecting boxes.
        // Fixed furniture uses the synchronized support coordinates instead.
        if(!restoreClientAnchor())setPosition(x,y,z);setRotation(yaw,pitch);
    }
    @cpw.mods.fml.relauncher.SideOnly(cpw.mods.fml.relauncher.Side.CLIENT)
    @Override public void func_145781_i(int key){if(key>=22&&key<=25)restoreClientAnchor();}
    @cpw.mods.fml.relauncher.SideOnly(cpw.mods.fml.relauncher.Side.CLIENT)
    private boolean restoreClientAnchor(){
        float surface=dataWatcher.getWatchableObjectFloat(25);
        if(!(surface>0&&surface<=2))return false;
        setPosition(anchorX()+.5,anchorY()+surface,anchorZ()+.5);return true;
    }
    @Override public void onUpdate(){
        super.onUpdate();motionX=motionY=motionZ=0;
        if(worldObj.isRemote)return;
        if(riddenByEntity!=null&&(riddenByEntity.isDead||riddenByEntity.ridingEntity!=this)){riddenByEntity=null;}
        if(!cushion()&&riddenByEntity==null){setDead();return;}
        if((ticksExisted+getEntityId())%10==0){
            boolean supported=cushion()?CushionSupport.supports(worldObj,anchorX(),anchorY(),anchorZ(),dataWatcher.getWatchableObjectFloat(25)):Math.abs(supportTop(worldObj,anchorX(),anchorY(),anchorZ())-dataWatcher.getWatchableObjectFloat(25))<.001&&(worldObj.getBlock(anchorX(),anchorY(),anchorZ()) instanceof BlockFurniture||worldObj.getBlock(anchorX(),anchorY(),anchorZ()) instanceof BlockSofa);
            if(!supported){remove(cushion());return;}
        }
        if(riddenByEntity!=null){riddenByEntity.fallDistance=0;updateRiderPosition();}
    }
    @Override public boolean canBePushed(){return false;}
    @Override public boolean canBeCollidedWith(){return cushion()&&!isDead;}
    @Override public AxisAlignedBB getCollisionBox(Entity e){return null;}
    @Override public AxisAlignedBB getBoundingBox(){return null;}
    @Override public boolean attackEntityFrom(DamageSource source,float amount){if(worldObj.isRemote||!cushion()||isDead)return false;Entity e=source.getEntity();if(e instanceof EntityPlayer&&!worldObj.canMineBlock((EntityPlayer)e,anchorX(),anchorY(),anchorZ()))return false;remove(!(e instanceof EntityPlayer)||!((EntityPlayer)e).capabilities.isCreativeMode);return true;}
    public void remove(boolean drop){if(isDead)return;if(riddenByEntity!=null)riddenByEntity.mountEntity(null);if(drop&&!worldObj.isRemote&&worldObj.getGameRules().getGameRuleBooleanValue("doTileDrops"))entityDropItem(new ItemStack(FurnitureRegistry.cushion,1,color()),0);setDead();}
    @Override public void setDead(){if(riddenByEntity!=null)riddenByEntity.mountEntity(null);super.setDead();}
    @Override public boolean writeMountToNBT(NBTTagCompound n){return false;}
    @Override public boolean writeToNBTOptional(NBTTagCompound n){return cushion()&&super.writeMountToNBT(n);}
    @Override protected void writeEntityToNBT(NBTTagCompound n){n.setInteger("Color",color());n.setInteger("SupportX",anchorX());n.setInteger("SupportY",anchorY());n.setInteger("SupportZ",anchorZ());n.setFloat("Surface",dataWatcher.getWatchableObjectFloat(25));}
    @Override protected void readEntityFromNBT(NBTTagCompound n){dataWatcher.updateObject(20,(byte)1);dataWatcher.updateObject(21,(byte)(n.getInteger("Color")&15));dataWatcher.updateObject(22,n.getInteger("SupportX"));dataWatcher.updateObject(23,n.getInteger("SupportY"));dataWatcher.updateObject(24,n.getInteger("SupportZ"));float top=n.getFloat("Surface");if(!Float.isFinite(top)||top<0||top>2){setDead();return;}dataWatcher.updateObject(25,top);setPosition(anchorX()+.5,anchorY()+top,anchorZ()+.5);}
}
