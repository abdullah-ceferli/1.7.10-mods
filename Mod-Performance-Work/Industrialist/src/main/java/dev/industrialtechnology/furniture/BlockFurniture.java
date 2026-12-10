package dev.industrialtechnology.furniture;

import java.util.*;
import cpw.mods.fml.relauncher.*;
import dev.industrialtechnology.core.ModRegistry;
import net.minecraft.block.Block;
import net.minecraft.block.material.Material;
import net.minecraft.entity.*;
import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.init.Blocks;
import net.minecraft.item.ItemStack;
import net.minecraft.util.*;
import net.minecraft.world.*;
import net.minecraftforge.common.util.ForgeDirection;

public final class BlockFurniture extends Block {
    public static int renderId;public final int wood;public final boolean chair;
    public BlockFurniture(int wood,boolean chair){super(Material.wood);this.wood=wood;this.chair=chair;setBlockName("industrialtech."+FurnitureRegistry.WOODS[wood]+(chair?"_chair":"_table"));setCreativeTab(ModRegistry.TAB);setHardness(2);setResistance(5);setStepSound(soundTypeWood);setBlockBounds(0,0,0,1,chair?1.1875F:1,1);}
    @Override public boolean isOpaqueCube(){return false;}
    @Override public boolean renderAsNormalBlock(){return false;}
    @Override public int getRenderType(){return renderId;}
    @Override public boolean isSideSolid(IBlockAccess w,int x,int y,int z,ForgeDirection f){return !chair&&f==ForgeDirection.UP;}
    @Override public boolean canPlaceTorchOnTop(World w,int x,int y,int z){return !chair;}
    @Override public void onBlockPlacedBy(World w,int x,int y,int z,EntityLivingBase e,ItemStack stack){w.setBlockMetadataWithNotify(x,y,z,(chair?0:stack.getItemDamage()&12)|(MathHelper.floor_double(e.rotationYaw*4/360+.5)&3),2);}
    @Override public int damageDropped(int meta){return chair?0:meta&12;}
    @SideOnly(Side.CLIENT) @Override @SuppressWarnings({"rawtypes","unchecked"}) public void getSubBlocks(net.minecraft.item.Item item,net.minecraft.creativetab.CreativeTabs tab,List list){for(int style=0;style<(chair?1:4);style++)list.add(new ItemStack(item,1,style<<2));}
    @Override public boolean onBlockActivated(World w,int x,int y,int z,EntityPlayer p,int side,float hx,float hy,float hz){
        return chair&&FurnitureSeats.activate(w,x,y,z,p);
    }
    @Override @SuppressWarnings({"rawtypes","unchecked"}) public void addCollisionBoxesToList(World w,int x,int y,int z,AxisAlignedBB mask,List out,Entity entity){for(double[] b:FurnitureShape.boxes(chair,w.getBlockMetadata(x,y,z))){AxisAlignedBB box=AxisAlignedBB.getBoundingBox(x+b[0],y+b[1],z+b[2],x+b[3],y+b[4],z+b[5]);if(mask.intersectsWith(box))out.add(box);}}
    @Override public MovingObjectPosition collisionRayTrace(World w,int x,int y,int z,Vec3 from,Vec3 to){MovingObjectPosition best=null;double dist=Double.MAX_VALUE;try{for(double[] b:FurnitureShape.boxes(chair,w.getBlockMetadata(x,y,z))){setBlockBounds((float)b[0],(float)b[1],(float)b[2],(float)b[3],(float)b[4],(float)b[5]);MovingObjectPosition hit=super.collisionRayTrace(w,x,y,z,from,to);if(hit!=null&&from.squareDistanceTo(hit.hitVec)<dist){best=hit;dist=from.squareDistanceTo(hit.hitVec);}}}finally{setBlockBounds(0,0,0,1,chair?1.1875F:1,1);}return best;}
    @SideOnly(Side.CLIENT) @Override public void registerBlockIcons(net.minecraft.client.renderer.texture.IIconRegister r){}
    @SideOnly(Side.CLIENT) @Override public IIcon getIcon(int side,int metadata){return Blocks.planks.getIcon(side,wood);}
}
