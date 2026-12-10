package dev.industrialtechnology.furniture;
import net.minecraft.block.*;import net.minecraft.block.material.Material;import net.minecraft.entity.*;import net.minecraft.entity.player.EntityPlayer;import net.minecraft.init.Blocks;import net.minecraft.item.*;import net.minecraft.tileentity.TileEntity;import net.minecraft.util.*;import net.minecraft.world.*;import net.minecraft.inventory.Container;import cpw.mods.fml.relauncher.*;import java.util.Random;
public final class BlockKitchen extends BlockContainer {
    public static int renderId;public final boolean fridge;
    public BlockKitchen(boolean fridge){super(fridge?Material.iron:Material.wood);this.fridge=fridge;setBlockName("industrialtech."+(fridge?"fridge":"knife_block"));setCreativeTab(dev.industrialtechnology.core.ModRegistry.TAB);setHardness(fridge?3:1.5F);setStepSound(fridge?soundTypeMetal:soundTypeWood);setLightOpacity(0);if(!fridge)setBlockBounds(.1875F,0,.1875F,.8125F,.5F,.8125F);}
    public boolean isOpaqueCube(){return false;}public boolean renderAsNormalBlock(){return false;}public int getRenderType(){return renderId;}
    public boolean hasTileEntity(int meta){return !fridge||(meta&8)==0;}
    public TileEntity createNewTileEntity(World w,int meta){return fridge?(meta&8)==0?new TileFridge():null:new TileKnifeBlock();}
    public boolean isSideSolid(IBlockAccess w,int x,int y,int z,net.minecraftforge.common.util.ForgeDirection side){return fridge;}
    public boolean canPlaceBlockAt(World w,int x,int y,int z){return super.canPlaceBlockAt(w,x,y,z)&&(fridge?y<254&&w.isAirBlock(x,y+1,z):supported(w,x,y,z));}
    private boolean supported(World w,int x,int y,int z){return w.isSideSolid(x,y-1,z,net.minecraftforge.common.util.ForgeDirection.UP);}
    public void onBlockPlacedBy(World w,int x,int y,int z,EntityLivingBase p,ItemStack s){int d=MathHelper.floor_double(p.rotationYaw*4/360+.5)&3;w.setBlockMetadataWithNotify(x,y,z,d,2);if(fridge)w.setBlock(x,y+1,z,this,d|8,3);}
    public boolean onBlockActivated(World w,int x,int y,int z,EntityPlayer p,int side,float hx,float hy,float hz){
        if(p.isSneaking())return false;if(w.isRemote)return true;if(p.getDistanceSq(x+.5,y+.5,z+.5)>64||!w.canMineBlock(p,x,y,z))return true;
        int m=w.getBlockMetadata(x,y,z);if(fridge&&(m&8)!=0)y--;
        TileEntity raw=w.getTileEntity(x,y,z);if(!(raw instanceof KitchenInventory))return true;KitchenInventory tile=(KitchenInventory)raw;
        if(fridge){p.displayGUIChest(tile);return true;}
        double local=m==0?hx:m==1?hz:m==2?1-hx:1-hz;int slot=Math.max(0,Math.min(3,(int)((local-.25)*8)));
        ItemStack held=p.getHeldItem();
        if(held==null){ItemStack take=tile.decrStackSize(slot,1);if(take==null)for(int i=0;i<4&&take==null;i++)take=tile.decrStackSize(i,1);if(take!=null){if(!p.inventory.addItemStackToInventory(take))p.dropPlayerItemWithRandomChoice(take,false);p.inventory.markDirty();}}
        else if(TileKnifeBlock.knife(held)){if(tile.getStackInSlot(slot)!=null){slot=-1;for(int i=0;i<4;i++)if(tile.getStackInSlot(i)==null){slot=i;break;}}if(slot>=0){ItemStack one=held.copy();one.stackSize=1;tile.setInventorySlotContents(slot,one);if(!p.capabilities.isCreativeMode){held.stackSize--;if(held.stackSize<=0)p.inventory.setInventorySlotContents(p.inventory.currentItem,null);}p.inventory.markDirty();}}
        return true;
    }
    public void onNeighborBlockChange(World w,int x,int y,int z,Block neighbor){if(w.isRemote)return;int m=w.getBlockMetadata(x,y,z);boolean lost=fridge?((m&8)!=0?w.getBlock(x,y-1,z)!=this||(w.getBlockMetadata(x,y-1,z)&8)!=0:w.getBlock(x,y+1,z)!=this||(w.getBlockMetadata(x,y+1,z)&8)==0):!supported(w,x,y,z);if(lost){dropBlockAsItem(w,x,y,z,m,0);w.setBlockToAir(x,y,z);}}
    public Item getItemDropped(int m,Random r,int fortune){return fridge&&(m&8)!=0?null:Item.getItemFromBlock(this);}
    public int damageDropped(int m){return 0;}
    public void onBlockHarvested(World w,int x,int y,int z,int m,EntityPlayer p){if(fridge&&!w.isRemote&&p.capabilities.isCreativeMode){int otherY=(m&8)!=0?y-1:y+1;if(w.getBlock(x,otherY,z)==this)w.setBlockToAir(x,otherY,z);}super.onBlockHarvested(w,x,y,z,m,p);}
    public void breakBlock(World w,int x,int y,int z,Block old,int m){
        TileEntity raw=w.getTileEntity(x,y,z);
        if(!w.isRemote&&raw instanceof KitchenInventory){KitchenInventory t=(KitchenInventory)raw;for(int i=0;i<t.getSizeInventory();i++){ItemStack s=t.decrStackSize(i,Integer.MAX_VALUE);if(s!=null)dropBlockAsItem(w,x,y,z,s);}}
        super.breakBlock(w,x,y,z,old,m);
        // Removing the upper half harvests the lower item once; lower removal simply clears its cap.
        if(fridge&&!w.isRemote){int otherY=(m&8)!=0?y-1:y+1;if(w.getBlock(x,otherY,z)==this){int om=w.getBlockMetadata(x,otherY,z);if((m&8)!=0)dropBlockAsItem(w,x,otherY,z,om,0);w.setBlockToAir(x,otherY,z);}}
    }
    public boolean hasComparatorInputOverride(){return true;}
    public int getComparatorInputOverride(World w,int x,int y,int z,int side){if(fridge&&(w.getBlockMetadata(x,y,z)&8)!=0)y--;TileEntity t=w.getTileEntity(x,y,z);return t instanceof KitchenInventory?Container.calcRedstoneFromInventory((KitchenInventory)t):0;}
    @SideOnly(Side.CLIENT) public void registerBlockIcons(net.minecraft.client.renderer.texture.IIconRegister r){}
    @SideOnly(Side.CLIENT) public IIcon getIcon(int side,int meta){return (fridge?Blocks.quartz_block:Blocks.planks).getIcon(side,0);}
}
