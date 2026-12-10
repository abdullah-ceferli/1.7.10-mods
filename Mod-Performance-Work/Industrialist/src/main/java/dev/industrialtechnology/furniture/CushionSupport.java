package dev.industrialtechnology.furniture;
import java.util.ArrayList;
import java.util.List;
import net.minecraft.block.Block;
import net.minecraft.entity.Entity;
import net.minecraft.util.AxisAlignedBB;
import net.minecraft.world.World;

/** Local, bounded collision queries. Never scans entities or loads neighboring chunks. */
public final class CushionSupport {
    private static double furnitureTop(Block b){if(b instanceof BlockFurniture&&((BlockFurniture)b).chair)return .5625;if(b instanceof BlockSofa)return .5;return -1;}
    private static Block block(World w,int x,int y,int z){if(!w.blockExists(x,y,z)||w.isAirBlock(x,y,z))return null;Block b=w.getBlock(x,y,z);return b.getMaterial().isLiquid()?null:b;}
    public static double placementTop(World w,int x,int y,int z,float hitY){
        Block b=block(w,x,y,z);if(b==null)return -1;
        double seat=furnitureTop(b);if(seat>=0)return seat;
        if(!Float.isFinite(hitY)||hitY<=0||hitY>2)return -1;
        return supports(w,x,y,z,hitY)?hitY:-1;
    }
    public static boolean supports(World w,int x,int y,int z,double top){
        Block b=block(w,x,y,z);if(b==null||!Double.isFinite(top)||top<=0||top>2)return false;
        int bodyY=y+(int)Math.floor(top+.0001);
        if(bodyY>=256||top+.25<=(bodyY-y)+1&&w.getBlock(x,bodyY,z).isNormalCube())return false;
        if(b instanceof net.minecraft.block.BlockStairs&&(w.getBlockMetadata(x,y,z)&4)!=0&&top<.999)return false;
        double seat=furnitureTop(b);if(seat>=0)return Math.abs(top-seat)<.001;
        if(b.isNormalCube()){
            b.setBlockBoundsBasedOnState(w,x,y,z);AxisAlignedBB box=b.getCollisionBoundingBoxFromPool(w,x,y,z);
            return box!=null&&Math.abs(box.maxY-(y+top))<.001;
        }
        // A stair has multiple collision boxes; its overall bounding box hides the lower tread.
        // Keep a cushion's chosen surface rather than snapping it to the highest piece later.
        List<AxisAlignedBB> pieces=new ArrayList<AxisAlignedBB>(4);
        try{
            b.addCollisionBoxesToList(w,x,y,z,AxisAlignedBB.getBoundingBox(x+.0001,y+top-.002,z+.0001,x+.9999,y+top+.002,z+.9999),pieces,(Entity)null);
            for(AxisAlignedBB box:pieces)if(Math.abs(box.maxY-(y+top))<.001&&box.maxX>box.minX&&box.maxZ>box.minZ)return true;
            return false;
        }finally{b.setBlockBoundsBasedOnState(w,x,y,z);}
    }
    private CushionSupport(){}
}
