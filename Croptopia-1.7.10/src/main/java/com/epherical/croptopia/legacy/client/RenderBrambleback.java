package com.epherical.croptopia.legacy.client;

import net.minecraft.client.renderer.entity.RenderLiving;
import net.minecraft.entity.Entity;
import net.minecraft.entity.EntityLivingBase;
import net.minecraft.util.ResourceLocation;
import org.lwjgl.opengl.GL11;

final class RenderBrambleback extends RenderLiving {
    private static final ResourceLocation SKIN = new ResourceLocation("croptopia", "textures/entity/brambleback.png");

    RenderBrambleback() {
        super(new ModelBrambleback(), 0.95F);
    }

    @Override protected ResourceLocation getEntityTexture(Entity entity) {
        return SKIN;
    }

    @Override protected void preRenderCallback(EntityLivingBase entity, float partialTick) {
        GL11.glScalef(1.08F, 1.08F, 1.08F);
    }
}
