package com.epherical.croptopia.legacy.client;

import com.epherical.croptopia.legacy.EntityBrambleback;
import net.minecraft.client.model.ModelBase;
import net.minecraft.client.model.ModelRenderer;
import net.minecraft.entity.Entity;
import net.minecraft.entity.EntityLivingBase;
import net.minecraft.util.MathHelper;

final class ModelBrambleback extends ModelBase {
    private final ModelRenderer torso, head, jaw, tail;
    private final ModelRenderer[] legs = new ModelRenderer[4];
    private float lunge, bellow;

    ModelBrambleback() {
        textureWidth = 128;
        textureHeight = 128;

        torso = box(0, 0, -11.5F, -11, -14, 23, 20, 32);
        torso.setRotationPoint(0, 2, 1);
        attach(torso, box(0, 52, -13, -9, -5, 26, 17, 12), 0, -3, -10);
        for (int i = 0; i < 3; ++i) {
            ModelRenderer plate = attach(torso, box(0, 100, -4.5F, -4, -4.5F, 9, 6, 9),
                    i == 1 ? 2 : -2, -10, -6 + 8 * i);
            plate.rotateAngleY = (i - 1) * 0.24F;
            plate.rotateAngleZ = i == 1 ? 0.18F : -0.18F;
        }
        tail = attach(torso, box(92, 100, -1.5F, 0, -1.5F, 3, 9, 3), 0, 0, 17);

        head = box(76, 52, -7, -7, -9, 14, 13, 12);
        head.setRotationPoint(0, 4, -15);
        ModelRenderer snout = attach(head, box(0, 82, -5, -3, -10, 10, 7, 9), 0, 2, -6);
        jaw = attach(head, box(38, 82, -5, 0, -8, 10, 4, 8), 0, 6, -8);
        for (int side = -1; side <= 1; side += 2) {
            ModelRenderer tusk = attach(snout, box(74, 82, -1.5F, -6, -2, 3, 7, 4),
                    side * 5, 3, -7);
            tusk.rotateAngleZ = side * 0.32F;
            ModelRenderer ear = attach(head, box(88, 82, -2.5F, -4, -1.5F, 5, 4, 3),
                    side * 7, -4, -1);
            ear.rotateAngleZ = side * 0.62F;
        }

        for (int i = 0; i < legs.length; ++i) {
            legs[i] = box(36, 100, -3, -2, -3.5F, 6, 13, 7);
            legs[i].setRotationPoint(i % 2 == 0 ? -8.5F : 8.5F, 10, i < 2 ? -9 : 12);
            attach(legs[i], box(62, 100, -3.5F, 0, -4.5F, 7, 4, 8), 0, 10, 0);
        }
    }

    private ModelRenderer box(int u, int v, float x, float y, float z, int w, int h, int d) {
        return new ModelRenderer(this, u, v).addBox(x, y, z, w, h, d);
    }

    private ModelRenderer attach(ModelRenderer parent, ModelRenderer child, float x, float y, float z) {
        child.setRotationPoint(x, y, z);
        parent.addChild(child);
        return child;
    }

    @Override public void setLivingAnimations(EntityLivingBase entity, float walk, float stride, float partialTick) {
        EntityBrambleback beast = (EntityBrambleback) entity;
        lunge = MathHelper.sin(beast.lungeProgress(partialTick) * (float) Math.PI);
        bellow = MathHelper.sin(beast.bellowProgress(partialTick) * (float) Math.PI);
    }

    @Override public void setRotationAngles(float walk, float stride, float age, float yaw, float pitch,
                                            float scale, Entity entity) {
        float phase = walk * 0.78F;
        for (int i = 0; i < legs.length; ++i) {
            float offset = i == 0 || i == 3 ? 0.0F : (float) Math.PI;
            legs[i].rotateAngleX = MathHelper.cos(phase + offset) * 0.76F * stride;
        }
        torso.rotateAngleX = -0.08F * lunge + 0.095F * bellow;
        torso.rotationPointY = 2.0F + MathHelper.sin(phase * 2.0F) * stride * 0.48F - 0.8F * bellow;
        head.rotateAngleY = yaw / 57.29578F * (1.0F - 0.65F * lunge);
        head.rotateAngleX = pitch / 57.29578F + 0.18F * lunge - 0.31F * bellow
                + MathHelper.sin(age * 0.12F) * 0.035F;
        head.rotationPointY = 4.0F + 1.6F * lunge - 1.2F * bellow;
        head.rotationPointZ = -15.0F - 4.4F * lunge;
        jaw.rotateAngleX = 0.33F * lunge + 0.62F * bellow;
        tail.rotateAngleX = 0.62F + MathHelper.cos(phase) * stride * 0.22F;
        tail.rotateAngleZ = MathHelper.sin(age * 0.18F) * 0.19F;
    }

    @Override public void render(Entity entity, float walk, float stride, float age, float yaw,
                                 float pitch, float scale) {
        setRotationAngles(walk, stride, age, yaw, pitch, scale, entity);
        torso.render(scale);
        head.render(scale);
        for (ModelRenderer leg : legs) leg.render(scale);
    }
}
