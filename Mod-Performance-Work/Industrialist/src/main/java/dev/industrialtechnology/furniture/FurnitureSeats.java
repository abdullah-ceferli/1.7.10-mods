package dev.industrialtechnology.furniture;
import net.minecraft.world.World;
import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.util.AxisAlignedBB;
public final class FurnitureSeats {
    public static boolean activate(World w,int x,int y,int z,EntityPlayer p){
        if(p.isSneaking()||p.getHeldItem()!=null&&p.getHeldItem().getItem()==FurnitureRegistry.cushion)return false;
        if(w.isRemote)return true;
        if(!w.canMineBlock(p,x,y,z)||p.getDistanceSq(x+.5,y+.5,z+.5)>36||p.ridingEntity!=null)return true;
        EntitySeat found=null;
        for(Object o:w.getEntitiesWithinAABB(EntitySeat.class,AxisAlignedBB.getBoundingBox(x,y,z,x+1,y+1.5,z+1))){EntitySeat s=(EntitySeat)o;if(!s.isDead&&s.anchorX()==x&&s.anchorY()==y&&s.anchorZ()==z){found=s;break;}}
        if(found==null){double top=EntitySeat.supportTop(w,x,y,z);if(top<0)return true;found=new EntitySeat(w,x,y,z,top,false,0);if(!EntitySeat.clearance(w,found.posX,found.posY+found.getMountedYOffset(),found.posZ,p)||!w.spawnEntityInWorld(found))return true;}
        found.sit(p);return true;
    }
    private FurnitureSeats(){}
}
