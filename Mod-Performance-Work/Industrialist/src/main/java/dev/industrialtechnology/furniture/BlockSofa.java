package dev.industrialtechnology.furniture;
import java.util.*;
import net.minecraft.block.*;
import net.minecraft.block.material.Material;
import net.minecraft.entity.*;
import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.init.Blocks;
import net.minecraft.item.*;
import net.minecraft.util.*;
import net.minecraft.world.*;
import cpw.mods.fml.relauncher.*;
import dev.industrialtechnology.core.ModRegistry;
public final class BlockSofa extends Block {
    public final int facing;
    public BlockSofa(int facing){super(Material.cloth);this.facing=facing;setBlockName("industrialtech.sofa");setHardness(1.2F);setStepSound(soundTypeCloth);setCreativeTab(facing==0?ModRegistry.TAB:null);setBlockBounds(0,0,0,1,1,1);setLightOpacity(0);}
    public boolean isOpaqueCube(){return false;}public boolean renderAsNormalBlock(){return false;}public int getRenderType(){return BlockKitchen.renderId;}
    public boolean isSideSolid(IBlockAccess w,int x,int y,int z,net.minecraftforge.common.util.ForgeDirection f){return false;}
    public int damageDropped(int meta){return meta&15;}
    public Item getItemDropped(int meta,Random r,int fortune){return Item.getItemFromBlock(FurnitureRegistry.sofas[0]);}
    @SideOnly(Side.CLIENT) public Item getItem(World w,int x,int y,int z){return Item.getItemFromBlock(FurnitureRegistry.sofas[0]);}
    @SuppressWarnings({"unchecked","rawtypes"}) @SideOnly(Side.CLIENT) public void getSubBlocks(Item item,net.minecraft.creativetab.CreativeTabs tab,List list){for(int c=0;c<16;c++)list.add(new ItemStack(item,1,c));}
    public void onBlockPlacedBy(World w,int x,int y,int z,EntityLivingBase e,ItemStack s){int d=MathHelper.floor_double(e.rotationYaw*4/360+.5)&3;if(d!=facing)w.setBlock(x,y,z,FurnitureRegistry.sofas[d],s.getItemDamage()&15,3);changed(w,x,y,z);}
    public void onBlockAdded(World w,int x,int y,int z){changed(w,x,y,z);}
    public void breakBlock(World w,int x,int y,int z,Block b,int m){super.breakBlock(w,x,y,z,b,m);changed(w,x,y,z);}
    private static void changed(World w,int x,int y,int z){w.markBlockRangeForRenderUpdate(x-1,y,z-1,x+1,y+1,z+1);}
    public int joins(IBlockAccess w,int x,int y,int z){int dx=facing==0?1:facing==2?-1:0,dz=facing==1?1:facing==3?-1:0;int c=w.getBlockMetadata(x,y,z);return (match(w,x-dx,y,z-dz,c)?1:0)|(match(w,x+dx,y,z+dz,c)?2:0);}
    private boolean match(IBlockAccess w,int x,int y,int z,int c){return w.getBlock(x,y,z)==this&&w.getBlockMetadata(x,y,z)==c;}
    public boolean onBlockActivated(World w,int x,int y,int z,EntityPlayer p,int side,float a,float b,float c){return FurnitureSeats.activate(w,x,y,z,p);}
    @SuppressWarnings({"unchecked","rawtypes"}) public void addCollisionBoxesToList(World w,int x,int y,int z,AxisAlignedBB mask,List out,Entity e){for(double[] b:KitchenShapes.sofa(facing,joins(w,x,y,z))){AxisAlignedBB a=AxisAlignedBB.getBoundingBox(x+b[0],y+b[1],z+b[2],x+b[3],y+b[4],z+b[5]);if(mask.intersectsWith(a))out.add(a);}}
    public MovingObjectPosition collisionRayTrace(World w,int x,int y,int z,Vec3 a,Vec3 b){MovingObjectPosition best=null;double dist=Double.MAX_VALUE;try{for(double[] box:KitchenShapes.sofa(facing,joins(w,x,y,z))){setBlockBounds((float)box[0],(float)box[1],(float)box[2],(float)box[3],(float)box[4],(float)box[5]);MovingObjectPosition h=super.collisionRayTrace(w,x,y,z,a,b);if(h!=null&&a.squareDistanceTo(h.hitVec)<dist){best=h;dist=a.squareDistanceTo(h.hitVec);}}}finally{setBlockBounds(0,0,0,1,1,1);}return best;}
    @SideOnly(Side.CLIENT) public void registerBlockIcons(net.minecraft.client.renderer.texture.IIconRegister r){}
    @SideOnly(Side.CLIENT) public IIcon getIcon(int side,int meta){return Blocks.wool.getIcon(side,meta&15);}
}
