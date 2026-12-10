package dev.industrialtechnology.furniture.client;

import java.awt.image.BufferedImage;
import java.io.*;
import java.nio.ByteBuffer;
import java.security.MessageDigest;
import javax.imageio.ImageIO;
import com.google.gson.*;
import dev.industrialtechnology.furniture.FurnitureRegistry;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.*;
import net.minecraft.client.renderer.entity.RenderItem;
import net.minecraft.client.renderer.texture.TextureAtlasSprite;
import net.minecraft.client.shader.Framebuffer;
import net.minecraft.item.ItemStack;
import org.lwjgl.BufferUtils;
import org.lwjgl.opengl.*;

public final class CushionIconChecks {
    private static void check(boolean b,String why){if(!b)throw new AssertionError(why);}
    public static int run()throws Exception {
        JsonArray assets=new JsonParser().parse(new InputStreamReader(CushionIconChecks.class.getResourceAsStream("/META-INF/cushions/cushions.json"),"UTF-8")).getAsJsonObject().getAsJsonArray("assets");
        for(JsonElement entry:assets){JsonObject a=entry.getAsJsonObject();BufferedImage im=ImageIO.read(CushionIconChecks.class.getResourceAsStream("/"+a.get("path").getAsString()));MessageDigest hash=MessageDigest.getInstance("SHA-256");for(int y=0;y<im.getHeight();y++)for(int x=0;x<im.getWidth();x++){int c=im.getRGB(x,y);hash.update((byte)(c>>16));hash.update((byte)(c>>8));hash.update((byte)c);hash.update((byte)(c>>24));}StringBuilder digest=new StringBuilder();for(byte b:hash.digest())digest.append(String.format("%02x",b&255));check(digest.toString().equals(a.get("rgbaSha256").getAsString()),"Java 8 changed original texture pixels: "+a.get("path"));}
        // Static sprite CPU frames are released after upload. Inspect the actual GPU atlas.
        Minecraft atlasClient=Minecraft.getMinecraft();int active=GL11.glGetInteger(GL13.GL_ACTIVE_TEXTURE);OpenGlHelper.setActiveTexture(OpenGlHelper.defaultTexUnit);int binding=GL11.glGetInteger(GL11.GL_TEXTURE_BINDING_2D);
        try{atlasClient.getTextureManager().bindTexture(net.minecraft.client.renderer.texture.TextureMap.locationItemsTexture);int width=GL11.glGetTexLevelParameteri(GL11.GL_TEXTURE_2D,0,GL11.GL_TEXTURE_WIDTH),height=GL11.glGetTexLevelParameteri(GL11.GL_TEXTURE_2D,0,GL11.GL_TEXTURE_HEIGHT);ByteBuffer atlas=BufferUtils.createByteBuffer(width*height*4);GL11.glGetTexImage(GL11.GL_TEXTURE_2D,0,GL11.GL_RGBA,GL11.GL_UNSIGNED_BYTE,atlas);for(int color=0;color<16;color++){TextureAtlasSprite sprite=(TextureAtlasSprite)FurnitureRegistry.cushion.getIconFromDamage(color);int transparent=0;for(int y=0;y<sprite.getIconHeight();y++)for(int x=0;x<sprite.getIconWidth();x++)if((atlas.get(((sprite.getOriginY()+y)*width+sprite.getOriginX()+x)*4+3)&255)==0)transparent++;check(transparent==152,"GPU atlas lost cushion transparency for color "+color+": "+transparent);}}
        finally{GL11.glBindTexture(GL11.GL_TEXTURE_2D,binding);OpenGlHelper.setActiveTexture(active);}
        Minecraft mc=Minecraft.getMinecraft();int old=GL11.glGetInteger(GL30.GL_FRAMEBUFFER_BINDING);Framebuffer f=null;GL11.glPushAttrib(GL11.GL_ALL_ATTRIB_BITS);GL11.glMatrixMode(GL11.GL_PROJECTION);GL11.glPushMatrix();GL11.glLoadIdentity();GL11.glOrtho(0,32,32,0,-1000,1000);GL11.glMatrixMode(GL11.GL_MODELVIEW);GL11.glPushMatrix();GL11.glLoadIdentity();
        try{f=new Framebuffer(32,32,true);f.bindFramebuffer(true);OpenGlHelper.setActiveTexture(OpenGlHelper.lightmapTexUnit);GL11.glDisable(GL11.GL_TEXTURE_2D);OpenGlHelper.setActiveTexture(OpenGlHelper.defaultTexUnit);GL11.glEnable(GL11.GL_TEXTURE_2D);GL11.glEnable(GL11.GL_ALPHA_TEST);GL11.glAlphaFunc(GL11.GL_GREATER,.1F);GL11.glDisable(GL11.GL_LIGHTING);GL11.glDisable(GL11.GL_BLEND);GL11.glClearColor(.2F,.5F,.7F,1);GL11.glClear(GL11.GL_COLOR_BUFFER_BIT|GL11.GL_DEPTH_BUFFER_BIT);GL11.glColor4f(1,1,1,1);RenderItem renderer=new RenderItem();renderer.renderItemAndEffectIntoGUI(mc.fontRenderer,mc.getTextureManager(),new ItemStack(FurnitureRegistry.cushion,1,0),8,8);ByteBuffer bytes=BufferUtils.createByteBuffer(32*32*4);GL11.glReadPixels(0,0,32,32,GL11.GL_RGBA,GL11.GL_UNSIGNED_BYTE,bytes);int outside=(4*32+4)*4,corner=(23*32+8)*4;for(int c=0;c<3;c++)check(bytes.get(outside+c)==bytes.get(corner+c),"Native white GUI icon draws an opaque black rectangle");check(GL11.glGetError()==0,"Icon checks caused a GL error");}
        finally{if(f!=null)f.deleteFramebuffer();OpenGlHelper.func_153171_g(OpenGlHelper.field_153198_e,old);GL11.glMatrixMode(GL11.GL_MODELVIEW);GL11.glPopMatrix();GL11.glMatrixMode(GL11.GL_PROJECTION);GL11.glPopMatrix();GL11.glPopAttrib();GL11.glMatrixMode(GL11.GL_MODELVIEW);}
        return 49;
    }
}
