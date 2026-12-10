package com.pockyl.handson_delight.client;

import com.google.gson.*;
import java.io.*;
import java.nio.charset.StandardCharsets;
import java.util.*;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.Tessellator;
import net.minecraft.util.ResourceLocation;
import org.lwjgl.opengl.GL11;

/** Original fractional cubes and UVs, compiled once and batched by moving part. */
final class RecipeBookModel {
    static final ResourceLocation TEXTURE=new ResourceLocation("handson_delight:textures/entity/recipe_book.png");
    private static final String[] FACES={"north","south","west","east","up","down"};
    private static final class Part {final boolean front,back,cover;final double[] vertices;Part(String name,List<Double> values){front=name.startsWith("front");back=name.startsWith("back");cover=name.contains("cover");vertices=new double[values.size()];for(int i=0;i<vertices.length;i++)vertices[i]=values.get(i);}}
    private static Part[] cached;
    private final Part[] parts;
    RecipeBookModel(){if(cached==null)cached=load();parts=cached;}
    private static Part[] load(){
        try(InputStream in=RecipeBookModel.class.getResourceAsStream("/assets/handson_delight/models/recipe_book.json")){
            JsonArray source=new JsonParser().parse(new InputStreamReader(in,StandardCharsets.UTF_8)).getAsJsonObject().getAsJsonArray("parts");List<Part> out=new ArrayList<Part>();
            for(JsonElement e:source){JsonObject part=e.getAsJsonObject();List<Double> vertices=new ArrayList<Double>();for(JsonElement cube:part.getAsJsonArray("cubes"))compile(cube.getAsJsonObject(),vertices);out.add(new Part(part.get("name").getAsString(),vertices));}return out.toArray(new Part[out.size()]);
        }catch(IOException e){throw new IllegalStateException("Cannot load original cookbook model",e);}
    }
    int batches(){return parts.length;}
    int vertices(){int n=0;for(Part p:parts)n+=p.vertices.length/5;return n;}
    void render(float angle){
        Minecraft.getMinecraft().getTextureManager().bindTexture(TEXTURE);GL11.glColor4f(1,1,1,1);GL11.glEnable(GL11.GL_TEXTURE_2D);GL11.glEnable(GL11.GL_ALPHA_TEST);GL11.glAlphaFunc(GL11.GL_GREATER,.1F);GL11.glDisable(GL11.GL_CULL_FACE);
        for(Part p:parts){GL11.glPushMatrix();if((p.front||p.back)&&!p.cover)GL11.glTranslatef((float)Math.sin(angle),0,0);float pivot=p.cover?(p.front?1:-1):0;GL11.glTranslatef(0,0,pivot);if(p.front||p.back)GL11.glRotatef((p.front?-angle:angle)*180F/(float)Math.PI,0,1,0);GL11.glTranslatef(0,0,-pivot);
            Tessellator t=Tessellator.instance;t.startDrawingQuads();double[] a=p.vertices;for(int i=0;i<a.length;i+=5)t.addVertexWithUV(a[i],a[i+1],a[i+2],a[i+3],a[i+4]);t.draw();GL11.glPopMatrix();}
    }
    private static void compile(JsonObject c,List<Double> out){
        JsonArray from=c.getAsJsonArray("from"),to=c.getAsJsonArray("to");float inflate=c.has("inflate")?c.get("inflate").getAsFloat():0;
        double x=from.get(0).getAsDouble()-inflate,y=from.get(1).getAsDouble()-24-inflate,z=from.get(2).getAsDouble()-inflate,X=to.get(0).getAsDouble()+inflate,Y=to.get(1).getAsDouble()-24+inflate,Z=to.get(2).getAsDouble()+inflate;
        double[][][] p={{{X,Y,z},{X,y,z},{x,y,z},{x,Y,z}},{{x,Y,Z},{x,y,Z},{X,y,Z},{X,Y,Z}},{{x,Y,z},{x,y,z},{x,y,Z},{x,Y,Z}},{{X,Y,Z},{X,y,Z},{X,y,z},{X,Y,z}},{{x,Y,z},{x,Y,Z},{X,Y,Z},{X,Y,z}},{{x,y,Z},{x,y,z},{X,y,z},{X,y,Z}}};
        for(int face=0;face<6;face++){JsonArray uv=c.getAsJsonObject("faces").getAsJsonObject(FACES[face]).getAsJsonArray("uv");double u=uv.get(0).getAsDouble()/64,v=uv.get(1).getAsDouble()/32,U=uv.get(2).getAsDouble()/64,V=uv.get(3).getAsDouble()/32;double[][] tex={{u,v},{u,V},{U,V},{U,v}};for(int i=0;i<4;i++){for(int axis=0;axis<3;axis++)out.add(p[face][i][axis]);out.add(tex[i][0]);out.add(tex[i][1]);}}
    }
}
