package dev.industrialtechnology.furniture.client;
import cpw.mods.fml.client.registry.*;
import dev.industrialtechnology.furniture.*;
import net.minecraft.block.Block;import net.minecraft.client.renderer.*;import net.minecraft.client.renderer.tileentity.TileEntitySpecialRenderer;import net.minecraft.client.renderer.texture.TextureMap;import net.minecraft.init.Blocks;import net.minecraft.item.ItemStack;import net.minecraft.tileentity.TileEntity;import net.minecraft.util.IIcon;import net.minecraft.world.IBlockAccess;import org.lwjgl.opengl.GL11;
/** Stationary furniture uses the chunk mesh. Only stored knife icons have a tile renderer. */
public final class KitchenRenderer implements ISimpleBlockRenderingHandler {
    private static final double[][][][] FRIDGE=new double[4][2][][];
    static{for(int d=0;d<4;d++)for(int u=0;u<2;u++)FRIDGE[d][u]=KitchenShapes.turn(new double[][]{
        {0,0,.0625,.0625,1,1},{.9375,0,.0625,1,1,1},{.0625,0,.9375,.9375,1,1},
        {.0625,0,.0625,.9375,.0625,.9375},{.0625,.9375,.0625,.9375,1,.9375},
        {0,.015625,0,1,.984375,.09375},{.8125,u==0?.625:.125,-.03125,.875,u==0?.875:.375,0}},d);}
    public static void install(){BlockKitchen.renderId=RenderingRegistry.getNextAvailableRenderId();RenderingRegistry.registerBlockHandler(new KitchenRenderer());ClientRegistry.bindTileEntitySpecialRenderer(TileKnifeBlock.class,new Knives());}
    public int getRenderId(){return BlockKitchen.renderId;}public boolean shouldRender3DInInventory(int id){return true;}
    private static double[][] boxes(Block b,int meta,int join){if(b instanceof BlockSofa)return KitchenShapes.sofa(((BlockSofa)b).facing,join);BlockKitchen k=(BlockKitchen)b;return k.fridge?FRIDGE[meta&3][(meta&8)==0?0:1]:KitchenShapes.knives(meta&3);}
    public boolean renderWorldBlock(IBlockAccess w,int x,int y,int z,Block b,int id,RenderBlocks r){boolean all=r.renderAllFaces;try{r.renderAllFaces=true;double[][] boxes=boxes(b,w.getBlockMetadata(x,y,z),b instanceof BlockSofa?((BlockSofa)b).joins(w,x,y,z):0);for(int i=0;i<boxes.length;i++){double[] a=boxes[i];r.setRenderBounds(a[0],a[1],a[2],a[3],a[4],a[5]);if(b instanceof BlockSofa&&i>=2&&i<6)r.setOverrideBlockTexture(Blocks.planks.getIcon(0,1));try{r.renderStandardBlock(b,x,y,z);}finally{if(b instanceof BlockSofa&&i>=2&&i<6)r.clearOverrideBlockTexture();}}return true;}finally{r.renderAllFaces=all;r.setRenderBounds(0,0,0,1,1,1);}}
    public void renderInventoryBlock(Block b,int meta,int id,RenderBlocks r){GL11.glPushMatrix();try{boolean fridge=b instanceof BlockKitchen&&((BlockKitchen)b).fridge;if(fridge){GL11.glScalef(.65F,.65F,.65F);GL11.glTranslatef(-.5F,-1,-.5F);}else GL11.glTranslatef(-.5F,-.5F,-.5F);draw(b,meta,0,r);if(fridge){GL11.glTranslatef(0,1,0);draw(b,8,0,r);}}finally{r.setRenderBounds(0,0,0,1,1,1);GL11.glPopMatrix();}}
    private static void draw(Block b,int m,int join,RenderBlocks r){double[][] boxes=boxes(b,m,join);for(int i=0;i<boxes.length;i++){double[] a=boxes[i];r.setRenderBounds(a[0],a[1],a[2],a[3],a[4],a[5]);IIcon icon=b instanceof BlockSofa&&i>=2&&i<6?Blocks.planks.getIcon(0,1):b.getIcon(1,m);FurnitureRenderer.cube(r,b,icon);}}
    private static final class Knives extends TileEntitySpecialRenderer {
        public void renderTileEntityAt(TileEntity raw,double x,double y,double z,float partial){TileKnifeBlock t=(TileKnifeBlock)raw;boolean any=false;for(int i=0;i<4;i++)any|=t.getStackInSlot(i)!=null;if(!any)return;
            GL11.glPushAttrib(GL11.GL_ENABLE_BIT|GL11.GL_CURRENT_BIT|GL11.GL_LIGHTING_BIT);GL11.glPushMatrix();try{GL11.glTranslated(x+.5,y,z+.5);GL11.glRotatef(-90*(t.getBlockMetadata()&3),0,1,0);GL11.glDisable(GL11.GL_CULL_FACE);GL11.glEnable(GL11.GL_ALPHA_TEST);GL11.glColor4f(1,1,1,1);
                for(int i=0;i<4;i++){ItemStack s=t.getStackInSlot(i);if(s==null)continue;bindTexture(s.getItemSpriteNumber()==0?TextureMap.locationBlocksTexture:TextureMap.locationItemsTexture);int passes=s.getItem().requiresMultipleRenderPasses()?s.getItem().getRenderPasses(s.getItemDamage()):1;GL11.glPushMatrix();try{GL11.glTranslatef(-.1875F+i*.125F,.5F,0);GL11.glRotatef(-135,0,0,1);GL11.glScalef(.45F,.45F,.45F);for(int p=0;p<passes;p++){IIcon icon=s.getItem().getIcon(s,p);if(icon==null)continue;int c=s.getItem().getColorFromItemStack(s,p);GL11.glColor4f((c>>16&255)/255F,(c>>8&255)/255F,(c&255)/255F,1);Tessellator v=Tessellator.instance;v.startDrawingQuads();v.setNormal(0,0,1);v.addVertexWithUV(-.5,-.5,0,icon.getMinU(),icon.getMaxV());v.addVertexWithUV(.5,-.5,0,icon.getMaxU(),icon.getMaxV());v.addVertexWithUV(.5,.5,0,icon.getMaxU(),icon.getMinV());v.addVertexWithUV(-.5,.5,0,icon.getMinU(),icon.getMinV());v.draw();}}finally{GL11.glPopMatrix();}}
            }finally{GL11.glPopMatrix();GL11.glPopAttrib();}}
    }
}
