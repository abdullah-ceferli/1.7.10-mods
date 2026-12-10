package dev.industrialtechnology.furniture;
import java.util.*;import net.minecraft.block.Block;import net.minecraft.entity.item.EntityItem;import net.minecraft.entity.player.*;import net.minecraft.init.*;import net.minecraft.inventory.*;import net.minecraft.item.*;import net.minecraft.item.crafting.CraftingManager;import net.minecraft.nbt.NBTTagCompound;import net.minecraft.util.*;import net.minecraft.world.*;import net.minecraftforge.common.util.ForgeDirection;
import static dev.industrialtechnology.furniture.FurnitureChecks.check;
public final class PartialFurnitureChecks {
    private static final Block[] STAIRS={Blocks.oak_stairs,Blocks.stone_stairs,Blocks.brick_stairs};
    private static boolean collides(World w,BlockFurniture block,int x,int y,int z,double px,double pz){List<AxisAlignedBB> pieces=new ArrayList<AxisAlignedBB>();block.addCollisionBoxesToList(w,x,y,z,AxisAlignedBB.getBoundingBox(x+px-.01,y+.2,z+pz-.01,x+px+.01,y+.7,z+pz+.01),pieces,null);return !pieces.isEmpty();}
    private static EntitySeat place(World w,EntityPlayer p,int x,int y,int z,float top,int color){p.setPosition(x+.5,y+2,z-1);p.inventory.mainInventory[p.inventory.currentItem]=null;ItemStack s=new ItemStack(FurnitureRegistry.cushion,2,color);check(FurnitureRegistry.cushion.onItemUse(s,p,w,x,y,z,1,.25F,top,.25F),"Cushion rejected surface "+top+" at "+x+","+z);check(s.stackSize==1,"Cushion item cost");for(Object o:w.getEntitiesWithinAABB(EntitySeat.class,AxisAlignedBB.getBoundingBox(x,y,z,x+1,y+2,z+1))){EntitySeat seat=(EntitySeat)o;if(!seat.isDead&&seat.color()==color&&Math.abs(seat.posY-y-top)<.001)return seat;}throw new AssertionError("No cushion at chosen height");}
    public static void run(WorldServer w,EntityPlayerMP p){
        p.inventory.mainInventory[p.inventory.currentItem]=null;p.capabilities.isCreativeMode=false;
        for(int wood=0;wood<6;wood++)for(int style=0;style<4;style++){
            for(int size=2;size<=3;size++){
                InventoryCrafting grid=new InventoryCrafting(new Container(){public boolean canInteractWith(EntityPlayer who){return true;}},size,size);grid.setInventorySlotContents(0,new ItemStack(FurnitureRegistry.tables[wood],2,style<<2));ItemStack result=CraftingManager.getInstance().findMatchingRecipe(grid,w);check(result!=null&&result.getItem()==Item.getItemFromBlock(FurnitureRegistry.tables[wood])&&result.getItemDamage()==(((style+1)&3)<<2)&&result.stackSize==1,"Table cycle recipe in "+size+" grid");InventoryCraftResult output=new InventoryCraftResult();output.setInventorySlotContents(0,result);SlotCrafting slot=new SlotCrafting(p,grid,output,0,0,0);ItemStack made=slot.decrStackSize(1);slot.onPickupFromSlot(p,made);check(grid.getStackInSlot(0).stackSize==1,"Table conversion lost/duplicated input");
            }
            for(int d=0;d<4;d++){
                int x=164+wood*5,z=24+style*5+d;w.setBlock(x,69,z,Blocks.stone);p.setPosition(x+.5,70,z-1);p.rotationYaw=d*90;ItemStack s=new ItemStack(FurnitureRegistry.tables[wood],2,style<<2);check(s.tryPlaceItemIntoWorld(p,w,x,69,z,1,.5F,1,.5F),"Table native placement");BlockFurniture b=FurnitureRegistry.tables[wood];int meta=(style<<2)|d;check(w.getBlockMetadata(x,70,z)==meta&&s.stackSize==1&&w.getTileEntity(x,70,z)==null,"Table style/rotation/item cost");check(b.isSideSolid(w,x,70,z,ForgeDirection.UP),"Table lost food support");
                double lx=.875,lz=.125,rx=.125,rz=.125;for(int turn=0;turn<d;turn++){double t=lx;lx=1-lz;lz=t;t=rx;rx=1-rz;rz=t;}
                check(collides(w,b,x,70,z,lx,lz)==(style==0||style==1),"Wrong left-leg collision");check(collides(w,b,x,70,z,rx,rz)==(style==0||style==2),"Wrong right-leg collision");
                ArrayList<ItemStack> drops=b.getDrops(w,x,70,z,meta,0);check(drops.size()==1&&drops.get(0).getItemDamage()==style*4,"Table drop lost selected style");
                check(FurnitureShape.boxes(false,meta)==FurnitureShape.boxes(false,meta),"Table rebuilt geometry");
            }
        }
        for(int kind=0;kind<STAIRS.length;kind++)for(int meta=0;meta<8;meta++){
            int x=164+kind*5,z=52+meta*3;w.setBlock(x,70,z,STAIRS[kind],meta,3);double top=(meta&4)==0?.5:1;EntitySeat seat=place(w,p,x,70,z,(float)top,(kind+meta)&15);check(Math.abs(seat.posX-(x+.5))<.001&&Math.abs(seat.posZ-(z+.5))<.001,"Cushion not centered");for(int n=0;n<32;n++)FurnitureChecks.tickSeat(seat);check(!seat.isDead&&Math.abs(seat.posY-(70+top))<.001,"Stair cushion snapped to whole-block height or dropped");
            check(seat.sit(p)&&p.ridingEntity==seat,"Stair cushion cannot be sat on");p.mountEntity(null);NBTTagCompound n=new NBTTagCompound();seat.writeToNBTOptional(n);EntitySeat loaded=new EntitySeat(w);loaded.readFromNBT(n);for(int k=0;k<12;k++)FurnitureChecks.tickSeat(loaded);check(!loaded.isDead&&Math.abs(loaded.posY-seat.posY)<.001&&loaded.color()==seat.color(),"Stair NBT roundtrip");loaded.setDead();
            ItemStack duplicate=new ItemStack(FurnitureRegistry.cushion);check(!FurnitureRegistry.cushion.onItemUse(duplicate,p,w,x,70,z,1,.25F,(float)top,.25F)&&duplicate.stackSize==1,"Overlapping stair cushion accepted");
            if((meta&4)==0){EntitySeat upper=place(w,p,x,70,z,1,15);check(Math.abs(upper.posY-71)<.001,"Upper stair tread unavailable");upper.remove(false);}else check(CushionSupport.placementTop(w,x,70,z,.5F)<0,"Buried upside-down stair surface accepted");
            w.setBlockToAir(x,70,z);int before=0;for(Object o:w.getEntitiesWithinAABB(EntityItem.class,AxisAlignedBB.getBoundingBox(x-1,69,z-1,x+2,74,z+2)))if(((EntityItem)o).getEntityItem().getItem()==FurnitureRegistry.cushion)before+=((EntityItem)o).getEntityItem().stackSize;for(int k=0;k<25;k++)FurnitureChecks.tickSeat(seat);int after=0;for(Object o:w.getEntitiesWithinAABB(EntityItem.class,AxisAlignedBB.getBoundingBox(x-1,69,z-1,x+2,74,z+2)))if(((EntityItem)o).getEntityItem().getItem()==FurnitureRegistry.cushion)after+=((EntityItem)o).getEntityItem().stackSize;check(seat.isDead&&after-before==1,"Support removal: dead="+seat.isDead+", delta="+(after-before)+", kind="+kind+", meta="+meta);
        }
        // Inner and outer corner stairs use native neighbor-dependent collision pieces.
        w.setBlock(184,70,76,Blocks.oak_stairs,0,3);w.setBlock(185,70,76,Blocks.oak_stairs,2,3);check(CushionSupport.placementTop(w,184,70,76,.5F)==.5,"Corner stair lower tread");
        w.setBlock(184,70,79,Blocks.stone);check(CushionSupport.placementTop(w,184,70,79,.5F)<0,"Cushion placed inside a full cube");w.setBlock(184,71,79,Blocks.stone);check(CushionSupport.placementTop(w,184,70,79,1)<0,"Cushion placed inside a solid ceiling");
        // Touching borders are allowed; actual volume overlap remains rejected above.
        w.setBlock(190,70,76,Blocks.stone);w.setBlock(191,70,76,Blocks.stone);
        EntitySeat a=place(w,p,190,70,76,1,3),b=place(w,p,191,70,76,1,4);check(!a.isDead&&!b.isDead,"Adjacent cushions rejected");a.remove(false);b.remove(false);
        // Leave one bottom-step cushion for a fresh JVM and table metadata for saved worlds.
        w.setBlock(184,70,84,Blocks.oak_stairs,2,3);place(w,p,184,70,84,.5F,11);w.setBlock(188,70,84,FurnitureRegistry.tables[4],11,3);
    }
    public static void reload(WorldServer w){w.getChunkFromBlockCoords(184,84);w.getChunkFromBlockCoords(188,84);int count=0;for(Object o:w.loadedEntityList)if(o instanceof EntitySeat){EntitySeat s=(EntitySeat)o;if(s.cushion()&&s.anchorX()==184&&s.anchorY()==70&&s.anchorZ()==84){check(s.color()==11&&Math.abs(s.posY-70.5)<.001,"Stair cushion saved height/color lost");for(int i=0;i<12;i++)FurnitureChecks.tickSeat(s);check(!s.isDead,"Saved stair support rejected");count++;}}check(count==1,"Saved stair cushion missing/duplicated");check(w.getBlock(188,70,84)==FurnitureRegistry.tables[4]&&w.getBlockMetadata(188,70,84)==11,"Saved table style/rotation lost");}
    private PartialFurnitureChecks(){}
}
