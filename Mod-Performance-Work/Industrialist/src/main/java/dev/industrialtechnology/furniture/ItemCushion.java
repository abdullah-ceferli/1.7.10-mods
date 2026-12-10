package dev.industrialtechnology.furniture;

import java.util.List;
import cpw.mods.fml.relauncher.*;
import dev.industrialtechnology.core.ModRegistry;
import dev.industrialtechnology.lighting.LampColors;
import net.minecraft.creativetab.CreativeTabs;
import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.init.Blocks;
import net.minecraft.item.*;
import net.minecraft.util.*;
import net.minecraft.world.World;

public final class ItemCushion extends Item {
    @SideOnly(Side.CLIENT) private IIcon[] icons;
    public ItemCushion(){setUnlocalizedName("industrialtech.cushion");setCreativeTab(ModRegistry.TAB);setHasSubtypes(true);setMaxDamage(0);}
    @Override public String getUnlocalizedName(ItemStack s){return "item.industrialtech.cushion."+LampColors.NAMES[s.getItemDamage()&15];}
    @Override public boolean onItemUse(ItemStack stack,EntityPlayer p,World w,int x,int y,int z,int side,float hx,float hy,float hz){
        if(side!=1||stack.stackSize<=0||!p.canPlayerEdit(x,y,z,side,stack)||!w.canMineBlock(p,x,y,z))return false;
        double top=CushionSupport.placementTop(w,x,y,z,hy);if(top<0)return false;
        EntitySeat seat=new EntitySeat(w,x,y,z,top,true,stack.getItemDamage()&15);
        for(Object o:w.getEntitiesWithinAABB(EntitySeat.class,seat.boundingBox.contract(.001,.001,.001)))if(!((EntitySeat)o).isDead)return false;
        if(w.isRemote)return true;
        seat.rotationYaw=(MathHelper.floor_double(p.rotationYaw*4/360+.5)&3)*90;
        if(!w.spawnEntityInWorld(seat))return false;
        w.playSoundEffect(x+.5,y+top,z+.5,"step.cloth",.8F,1);if(!p.capabilities.isCreativeMode)--stack.stackSize;return true;
    }
    @SideOnly(Side.CLIENT) @Override public int getSpriteNumber(){return 1;}
    @SideOnly(Side.CLIENT) @Override public IIcon getIconFromDamage(int damage){return icons[damage&15];}
    @SideOnly(Side.CLIENT) @Override public void registerIcons(net.minecraft.client.renderer.texture.IIconRegister r){icons=new IIcon[16];for(int i=0;i<16;i++)icons[i]=r.registerIcon("industrialtech:cushion/"+LampColors.NAMES[i]+"_cushion");}
    @SideOnly(Side.CLIENT) @Override @SuppressWarnings({"rawtypes","unchecked"}) public void getSubItems(Item item,CreativeTabs tab,List out){for(int c=0;c<16;c++)out.add(new ItemStack(item,1,c));}
}
