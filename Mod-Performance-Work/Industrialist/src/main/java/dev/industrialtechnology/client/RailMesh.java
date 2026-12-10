package dev.industrialtechnology.client;

import net.minecraft.util.ResourceLocation;
import org.lwjgl.opengl.GL11;

/** Uses the original material atlas for the Industrialist track geometry. */
public final class RailMesh {
 public static final ResourceLocation MATERIALS = new ResourceLocation("industrialtech:textures/entity/rail_materials.png");
 public static void box(double x,double y,double z,double w,double h,double l,int mat){double u=(mat%4)/4.0+.01,v=(mat/4)/4.0+.01,U=u+.23,V=v+.23;double a=x-w/2,b=x+w/2,c=z-l/2,d=z+l/2;double[][][] faces={{{a,y,c},{a,y+h,c},{b,y+h,c},{b,y,c}},{{b,y,d},{b,y+h,d},{a,y+h,d},{a,y,d}},{{a,y,d},{a,y+h,d},{a,y+h,c},{a,y,c}},{{b,y,c},{b,y+h,c},{b,y+h,d},{b,y,d}},{{a,y+h,c},{a,y+h,d},{b,y+h,d},{b,y+h,c}},{{a,y,d},{a,y,c},{b,y,c},{b,y,d}}};double[][] norms={{0,0,-1},{0,0,1},{-1,0,0},{1,0,0},{0,1,0},{0,-1,0}};GL11.glBegin(GL11.GL_QUADS);for(int i=0;i<6;i++){GL11.glNormal3d(norms[i][0],norms[i][1],norms[i][2]);double[][] p=faces[i];for(int j=0;j<4;j++){GL11.glTexCoord2d(j==1||j==2?U:u,j>=2?V:v);GL11.glVertex3d(p[j][0],p[j][1],p[j][2]);}}GL11.glEnd();}
}
