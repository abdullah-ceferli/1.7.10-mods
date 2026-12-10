package com.pockyl.handson_delight.client;

import java.util.Arrays;
import java.nio.ByteBuffer;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.OpenGlHelper;
import net.minecraft.client.shader.Framebuffer;
import org.lwjgl.BufferUtils;
import org.lwjgl.opengl.GL11;

/** Compare native framebuffer pixels with the previous renderer at several animation angles. */
public final class BookMeshChecks {
    public static int run(Minecraft mc){int original=GL11.glGetInteger(org.lwjgl.opengl.GL30.GL_FRAMEBUFFER_BINDING);RenderState state=RenderState.capture();Framebuffer target=null;GL11.glMatrixMode(GL11.GL_PROJECTION);GL11.glPushMatrix();GL11.glLoadIdentity();GL11.glOrtho(-12,12,-12,12,-40,40);GL11.glMatrixMode(GL11.GL_MODELVIEW);GL11.glPushMatrix();GL11.glLoadIdentity();GL11.glTranslatef(-2,-2,0);GL11.glRotatef(35,1,0,0);GL11.glRotatef(-30,0,1,0);
        try{target=new Framebuffer(192,192,true);target.bindFramebuffer(true);OpenGlHelper.setActiveTexture(OpenGlHelper.lightmapTexUnit);GL11.glDisable(GL11.GL_TEXTURE_2D);OpenGlHelper.setActiveTexture(OpenGlHelper.defaultTexUnit);GL11.glDisable(GL11.GL_LIGHTING);GL11.glEnable(GL11.GL_DEPTH_TEST);GL11.glDepthMask(true);GL11.glDisable(GL11.GL_BLEND);GL11.glTexEnvi(GL11.GL_TEXTURE_ENV,GL11.GL_TEXTURE_ENV_MODE,GL11.GL_MODULATE);RecipeBookModel compiled=new RecipeBookModel();RecipeBookReferenceModel reference=new RecipeBookReferenceModel();
            if(compiled.batches()!=7||compiled.vertices()!=336)throw new AssertionError("Original cookbook geometry changed");
            for(float angle:new float[]{0,.7F,1.4625F}){GL11.glClearColor(.2F,.3F,.4F,1);GL11.glClear(GL11.GL_COLOR_BUFFER_BIT|GL11.GL_DEPTH_BUFFER_BIT);reference.render(angle);byte[] before=pixels();GL11.glClear(GL11.GL_COLOR_BUFFER_BIT|GL11.GL_DEPTH_BUFFER_BIT);compiled.render(angle);if(!Arrays.equals(before,pixels()))throw new AssertionError("Batched cookbook differs from original renderer at angle "+angle);}if(GL11.glGetError()!=0)throw new AssertionError("Book mesh checks produced an OpenGL error");return 3;
        }finally{if(target!=null)target.deleteFramebuffer();OpenGlHelper.func_153171_g(OpenGlHelper.field_153198_e,original);GL11.glMatrixMode(GL11.GL_MODELVIEW);GL11.glPopMatrix();GL11.glMatrixMode(GL11.GL_PROJECTION);GL11.glPopMatrix();state.close();}
    }
    private static byte[] pixels(){ByteBuffer data=BufferUtils.createByteBuffer(192*192*4);GL11.glReadPixels(0,0,192,192,GL11.GL_RGBA,GL11.GL_UNSIGNED_BYTE,data);byte[] out=new byte[data.capacity()];data.get(out);return out;}
}
