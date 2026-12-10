package dev.industrialtechnology.furniture.client;

import net.minecraft.client.renderer.Tessellator;

/** Native vertex submission for the original 26.3 cushion cuboid and polygon UV layout. */
public final class OriginalCushionMesh {
    private static final float[][] VERTICES=new float[24][8];
    static {
        float grow=-.005F,x=-31-grow,y=-4-grow,z=-1-grow,a=-15+grow,b=0+grow,c=15+grow;
        float[][] v={{x,y,z},{a,y,z},{a,b,z},{x,b,z},{x,y,c},{a,y,c},{a,b,c},{x,b,c}};
        face(0,v,new int[]{5,4,0,1},16,0,32,16,0,-1,0);
        face(1,v,new int[]{2,3,7,6},32,16,48,0,0,1,0);
        face(2,v,new int[]{0,4,7,3},0,16,16,20,-1,0,0);
        face(3,v,new int[]{1,0,3,2},16,16,32,20,0,0,-1);
        face(4,v,new int[]{5,1,2,6},32,16,48,20,1,0,0);
        face(5,v,new int[]{4,5,6,7},48,16,64,20,0,0,1);
    }
    private static void face(int face,float[][] points,int[] order,float u0,float v0,float u1,float v1,float nx,float ny,float nz){for(int i=0;i<4;i++){float[] p=points[order[i]];VERTICES[face*4+i]=new float[]{(p[0]+23)/16F,(p[1]+4)/16F,(p[2]-7)/16F,(i==0||i==3?u1:u0)/64F,(i<2?v0:v1)/64F,nx,ny,nz};}}
    public static void draw(){Tessellator t=Tessellator.instance;t.startDrawingQuads();t.setColorOpaque_F(1,1,1);for(float[] v:VERTICES){t.setNormal(v[5],v[6],v[7]);t.addVertexWithUV(v[0],v[1],v[2],v[3],v[4]);}t.draw();}
    private OriginalCushionMesh(){}
}
