package dev.industrialtechnology.furniture;
import net.minecraft.block.Block;import net.minecraft.item.*;import net.minecraft.world.World;import net.minecraft.entity.player.EntityPlayer;
public final class ItemFridge extends ItemBlock {
    public ItemFridge(Block b){super(b);}
    public boolean placeBlockAt(ItemStack s,EntityPlayer p,World w,int x,int y,int z,int side,float hx,float hy,float hz,int m){if(y>=254||!w.isAirBlock(x,y+1,z)||!p.canPlayerEdit(x,y+1,z,side,s))return false;return super.placeBlockAt(s,p,w,x,y,z,side,hx,hy,hz,m);}
}
