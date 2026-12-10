package dev.industrialtechnology.furniture.client;

import java.nio.ByteBuffer;
import java.util.Arrays;
import net.minecraft.client.Minecraft;
import net.minecraft.client.model.*;
import net.minecraft.client.renderer.OpenGlHelper;
import net.minecraft.client.shader.Framebuffer;
import net.minecraft.util.ResourceLocation;
import org.lwjgl.BufferUtils;
import org.lwjgl.opengl.*;

/** Exact native pixels for the original modern cuboid/pivot/UV reference and its batched mesh. */
public final class CushionRenderChecks {
    public static int run(){Minecraft mc=Minecraft.getMinecraft();int original=GL11.glGetInteger(GL30.GL_FRAMEBUFFER_BINDING);Framebuffer target=null;GL11.glPushAttrib(GL11.GL_ALL_ATTRIB_BITS);GL11.glMatrixMode(GL11.GL_PROJECTION);GL11.glPushMatrix();GL11.glLoadIdentity();GL11.glOrtho(-1,1,-1,1,-10,10);GL11.glMatrixMode(GL11.GL_MODELVIEW);GL11.glPushMatrix();
        try{target=new Framebuffer(192,192,true);target.bindFramebuffer(true);OpenGlHelper.setActiveTexture(OpenGlHelper.lightmapTexUnit);GL11.glDisable(GL11.GL_TEXTURE_2D);OpenGlHelper.setActiveTexture(OpenGlHelper.defaultTexUnit);GL11.glEnable(GL11.GL_TEXTURE_2D);GL11.glDisable(GL11.GL_LIGHTING);GL11.glDisable(GL11.GL_BLEND);GL11.glEnable(GL11.GL_DEPTH_TEST);GL11.glDepthMask(true);GL11.glDisable(GL11.GL_CULL_FACE);GL11.glTexEnvi(GL11.GL_TEXTURE_ENV,GL11.GL_TEXTURE_ENV_MODE,GL11.GL_MODULATE);
            ModelBase model=new ModelBase(){};model.textureWidth=64;model.textureHeight=64;ModelRenderer reference=new ModelRenderer(model,0,0);reference.addBox(-31,-4,-1,16,4,16,-.005F);reference.setRotationPoint(23,4,-7);
            for(String color:new String[]{"white","blue","red","black"})for(int yaw:new int[]{0,90,180,270}){
                mc.getTextureManager().bindTexture(new ResourceLocation("industrialtech","textures/entity/cushion/"+color+"_cushion.png"));transform(yaw);clear();reference.render(1/16F);byte[] before=pixels();clear();OriginalCushionMesh.draw();if(!Arrays.equals(before,pixels()))throw new AssertionError("Original cushion model/UV pixels differ for "+color+" facing "+yaw);
            }
            if(GL11.glGetError()!=0)throw new AssertionError("Cushion pixel checks caused a GL error");return 16;
        }finally{if(target!=null)target.deleteFramebuffer();OpenGlHelper.func_153171_g(OpenGlHelper.field_153198_e,original);GL11.glMatrixMode(GL11.GL_MODELVIEW);GL11.glPopMatrix();GL11.glMatrixMode(GL11.GL_PROJECTION);GL11.glPopMatrix();GL11.glPopAttrib();GL11.glMatrixMode(GL11.GL_MODELVIEW);}
    }
    private static void transform(int yaw){GL11.glMatrixMode(GL11.GL_MODELVIEW);GL11.glLoadIdentity();GL11.glRotatef(25,1,0,0);GL11.glRotatef(35,0,1,0);GL11.glRotatef(180-yaw,0,1,0);GL11.glRotatef(180,1,0,0);GL11.glTranslatef(0,-.25F,0);}
    private static void clear(){GL11.glClearColor(.2F,.3F,.4F,1);GL11.glClear(GL11.GL_COLOR_BUFFER_BIT|GL11.GL_DEPTH_BUFFER_BIT);GL11.glColor4f(1,1,1,1);}
    private static byte[] pixels(){ByteBuffer b=BufferUtils.createByteBuffer(192*192*4);GL11.glReadPixels(0,0,192,192,GL11.GL_RGBA,GL11.GL_UNSIGNED_BYTE,b);byte[] out=new byte[b.capacity()];b.get(out);return out;}
}
