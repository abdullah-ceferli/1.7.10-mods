package dev.industrialtechnology.furniture.client;

import cpw.mods.fml.client.registry.*;
import dev.industrialtechnology.furniture.*;
import net.minecraft.block.Block;
import net.minecraft.client.renderer.*;
import net.minecraft.client.renderer.entity.Render;
import net.minecraft.client.renderer.texture.TextureMap;
import net.minecraft.entity.Entity;
import net.minecraft.init.Blocks;
import net.minecraft.item.ItemStack;
import net.minecraft.util.*;
import net.minecraft.world.IBlockAccess;
import net.minecraftforge.client.*;
import org.lwjgl.opengl.GL11;

public final class FurnitureRenderer implements ISimpleBlockRenderingHandler {
    public static void install(){KitchenRenderer.install();net.minecraftforge.common.MinecraftForge.EVENT_BUS.register(new SeatPoseCleanup());BlockFurniture.renderId=RenderingRegistry.getNextAvailableRenderId();FurnitureRenderer r=new FurnitureRenderer();RenderingRegistry.registerBlockHandler(r);RenderingRegistry.registerEntityRenderingHandler(EntitySeat.class,new CushionRenderer());}
    @Override public boolean renderWorldBlock(IBlockAccess w,int x,int y,int z,Block block,int id,RenderBlocks r){BlockFurniture b=(BlockFurniture)block;boolean all=r.renderAllFaces;try{r.renderAllFaces=true;for(double[] box:FurnitureShape.boxes(b.chair,w.getBlockMetadata(x,y,z))){r.setRenderBounds(box[0],box[1],box[2],box[3],box[4],box[5]);r.renderStandardBlock(b,x,y,z);}return true;}finally{r.renderAllFaces=all;r.setRenderBounds(0,0,0,1,1,1);}}
    @Override public void renderInventoryBlock(Block block,int meta,int id,RenderBlocks r){BlockFurniture b=(BlockFurniture)block;GL11.glPushMatrix();try{GL11.glTranslatef(-.5F,-.5F,-.5F);for(double[] box:FurnitureShape.boxes(b.chair,meta&12)){r.setRenderBounds(box[0],box[1],box[2],box[3],box[4],box[5]);cube(r,b,b.getIcon(0,0));}}finally{r.setRenderBounds(0,0,0,1,1,1);GL11.glPopMatrix();}}
    static void cube(RenderBlocks r,Block b,IIcon icon){Tessellator t=Tessellator.instance;t.startDrawingQuads();faces(r,b,icon);t.draw();}
    static void faces(RenderBlocks r,Block b,IIcon icon){Tessellator t=Tessellator.instance;for(int face=0;face<6;face++){t.setColorOpaque_F(1,1,1);switch(face){case 0:t.setNormal(0,-1,0);r.renderFaceYNeg(b,0,0,0,icon);break;case 1:t.setNormal(0,1,0);r.renderFaceYPos(b,0,0,0,icon);break;case 2:t.setNormal(0,0,-1);r.renderFaceZNeg(b,0,0,0,icon);break;case 3:t.setNormal(0,0,1);r.renderFaceZPos(b,0,0,0,icon);break;case 4:t.setNormal(-1,0,0);r.renderFaceXNeg(b,0,0,0,icon);break;default:t.setNormal(1,0,0);r.renderFaceXPos(b,0,0,0,icon);}}}
    @Override public boolean shouldRender3DInInventory(int id){return true;}
    @Override public int getRenderId(){return BlockFurniture.renderId;}
    private static final class CushionRenderer extends Render {
        private static final ResourceLocation[] TEXTURES=new ResourceLocation[16];
        static {for(int i=0;i<16;i++)TEXTURES[i]=new ResourceLocation("industrialtech","textures/entity/cushion/"+dev.industrialtechnology.lighting.LampColors.NAMES[i]+"_cushion.png");}
        @Override public void doRender(Entity e,double x,double y,double z,float yaw,float partial){EntitySeat seat=(EntitySeat)e;if(!seat.cushion())return;bindTexture(getEntityTexture(e));GL11.glPushMatrix();try{GL11.glTranslated(x,y,z);GL11.glRotatef(180-seat.rotationYaw,0,1,0);GL11.glRotatef(180,1,0,0);GL11.glTranslatef(0,-.25F,0);OriginalCushionMesh.draw();}finally{GL11.glColor4f(1,1,1,1);GL11.glPopMatrix();}}
        @Override protected ResourceLocation getEntityTexture(Entity e){return TEXTURES[((EntitySeat)e).color()];}
    }
}
