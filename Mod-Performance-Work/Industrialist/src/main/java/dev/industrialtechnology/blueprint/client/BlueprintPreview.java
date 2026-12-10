package dev.industrialtechnology.blueprint.client;

import dev.industrialtechnology.blueprint.Blueprint;
import java.util.Arrays;
import java.util.BitSet;
import net.minecraft.block.Block;
import net.minecraft.block.BlockSlab;
import net.minecraft.block.BlockStairs;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.Tessellator;
import net.minecraft.client.renderer.texture.TextureMap;
import net.minecraft.init.Blocks;
import net.minecraft.nbt.*;
import net.minecraft.util.IIcon;
import org.lwjgl.opengl.GL11;

final class BlueprintPreview {
    private static final int[][] CORNERS = {{0,0,0},{1,0,0},{1,0,1},{0,0,1},{0,1,0},{1,1,0},{1,1,1},{0,1,1}};
    private static final int[][] FACES = {{3,2,1,0},{4,5,6,7},{0,1,5,4},{2,3,7,6},{3,0,4,7},{1,2,6,5}};
    private static final float[] LIGHT = {.55f, 1f, .74f, .74f, .85f, .85f};
    private static final float[][] CUBE = {{0, 0, 0, 1, 1, 1}};
    final int width, height, depth;
    private final int step, gridWidth, gridHeight, gridDepth;
    private final int[] layout;
    private final IIcon[][] icons;
    private final float[][][] shapes;
    private final int[] visibleFaces;

    BlueprintPreview(NBTTagCompound tag) {
        width = Math.max(1, tag.getInteger("W"));
        height = Math.max(1, tag.getInteger("H"));
        depth = Math.max(1, tag.getInteger("D"));
        step = Math.max(1, tag.getInteger("Step"));
        gridWidth = (width + step - 1) / step;
        gridHeight = (height + step - 1) / step;
        gridDepth = (depth + step - 1) / step;
        layout = tag.getIntArray("Points");
        NBTTagList palette = tag.getTagList("Palette", 10);
        icons = new IIcon[palette.tagCount()][6];
        shapes = new float[icons.length][][];
        boolean[] opaque = new boolean[icons.length];
        for (int i = 0; i < palette.tagCount(); i++) {
            NBTTagCompound state = palette.getCompoundTagAt(i);
            Block block = Blueprint.resolve(state.getString("Block"));
            int meta = state.getInteger("Meta");
            opaque[i] = block != null && block.isOpaqueCube();
            shapes[i] = step == 1 ? shape(block, meta) : CUBE;
            for (int side = 0; side < 6; side++) {
                IIcon icon = null;
                if (block != null && !state.getBoolean("Dummy")) {
                    try { icon = block.getIcon(side, meta); }
                    catch (RuntimeException ignored) {}
                }
                icons[i][side] = icon == null ? (block == null ? Blocks.wool.getIcon(side, 2) : Blocks.stone.getIcon(side, 0)) : icon;
            }
        }
        visibleFaces = surface(opaque);
    }

    private static float[][] shape(Block block, int meta) {
        if (block instanceof BlockSlab && !block.isOpaqueCube()) {
            return (meta & 8) == 0 ? new float[][] {{0, 0, 0, 1, .5f, 1}}
                : new float[][] {{0, .5f, 0, 1, 1, 1}};
        }
        if (block instanceof BlockStairs) {
            boolean upsideDown = (meta & 4) != 0;
            float[] base = {0, upsideDown ? .5f : 0, 0, 1, upsideDown ? 1 : .5f, 1};
            float[] step = {0, upsideDown ? 0 : .5f, 0, 1, upsideDown ? .5f : 1, 1};
            switch (meta & 3) {
                case 0: step[0] = .5f; break;
                case 1: step[3] = .5f; break;
                case 2: step[2] = .5f; break;
                default: step[5] = .5f; break;
            }
            return new float[][] {base, step};
        }
        return CUBE;
    }

    private int[] surface(boolean[] opaque) {
        int layer = gridWidth * gridDepth, volume = layer * gridHeight;
        BitSet solid = new BitSet();
        for (int i = 0; i + 1 < layout.length; i += 2) {
            int pos = layout[i], material = layout[i + 1];
            if (pos >= 0 && pos < volume && material >= 0 && material < opaque.length && opaque[material]) solid.set(pos);
        }
        int[] faces = new int[(layout.length / 2) * 6];
        int count = 0;
        for (int i = 0; i + 1 < layout.length; i += 2) {
            int pos = layout[i], material = layout[i + 1];
            if (pos < 0 || pos >= volume || material < 0 || material >= opaque.length) continue;
            if (shapes[material] != CUBE) {
                for (int side = 0; side < 6; side++) faces[count++] = i * 6 + side;
                continue;
            }
            int x = pos % gridWidth, y = pos / layer, z = pos / gridWidth % gridDepth;
            if (y == 0 || !solid.get(pos - layer)) faces[count++] = i * 6;
            if (y == gridHeight - 1 || !solid.get(pos + layer)) faces[count++] = i * 6 + 1;
            if (z == 0 || !solid.get(pos - gridWidth)) faces[count++] = i * 6 + 2;
            if (z == gridDepth - 1 || !solid.get(pos + gridWidth)) faces[count++] = i * 6 + 3;
            if (x == 0 || !solid.get(pos - 1)) faces[count++] = i * 6 + 4;
            if (x == gridWidth - 1 || !solid.get(pos + 1)) faces[count++] = i * 6 + 5;
        }
        return Arrays.copyOf(faces, count);
    }

    void card(int x, int y, int w, int h, int guiWidth, int guiHeight, float rotation) {
        Minecraft mc = Minecraft.getMinecraft();
        float scaleX = mc.displayWidth / (float) guiWidth, scaleY = mc.displayHeight / (float) guiHeight;
        GL11.glPushAttrib(GL11.GL_ALL_ATTRIB_BITS);
        GL11.glPushMatrix();
        try {
            GL11.glEnable(GL11.GL_SCISSOR_TEST);
            GL11.glScissor((int)(x * scaleX), (int)((guiHeight - y - h) * scaleY), (int)(w * scaleX), (int)(h * scaleY));
            GL11.glDepthMask(true);
            GL11.glClear(GL11.GL_DEPTH_BUFFER_BIT);
            GL11.glTranslatef(x + w / 2F, y + h / 2F, 135);
            float diagonal = (float) Math.sqrt(width * width + height * height + depth * depth);
            float scale = Math.min(w, h) * .92f / diagonal;
            GL11.glScalef(scale, -scale, scale);
            GL11.glRotatef(25, 1, 0, 0);
            GL11.glRotatef(rotation, 0, 1, 0);
            GL11.glTranslated(-width / 2.0, -height / 2.0, -depth / 2.0);
            mesh(1);
        } finally {
            GL11.glPopMatrix();
            GL11.glPopAttrib();
        }
    }

    void mesh(float alpha) {
        Minecraft.getMinecraft().getTextureManager().bindTexture(TextureMap.locationBlocksTexture);
        GL11.glEnable(GL11.GL_TEXTURE_2D);
        GL11.glEnable(GL11.GL_DEPTH_TEST);
        GL11.glDisable(GL11.GL_LIGHTING);
        GL11.glDisable(GL11.GL_CULL_FACE);
        if (alpha < 1) {
            GL11.glEnable(GL11.GL_BLEND);
            GL11.glBlendFunc(GL11.GL_SRC_ALPHA, GL11.GL_ONE_MINUS_SRC_ALPHA);
            GL11.glDepthMask(false);
        }
        Tessellator draw = Tessellator.instance;
        draw.startDrawingQuads();
        for (int face : visibleFaces) {
            int i = face / 6, side = face % 6;
            int index = layout[i], material = layout[i + 1];
            int x = index % gridWidth * step, y = index / (gridWidth * gridDepth) * step;
            int z = index / gridWidth % gridDepth * step;
            int dx = Math.min(step, width - x), dy = Math.min(step, height - y), dz = Math.min(step, depth - z);
            IIcon icon = icons[material][side];
            if (icon == null) continue;
            float light = LIGHT[side];
            draw.setColorRGBA_F(light, light, light, alpha);
            for (float[] box : shapes[material]) {
                for (int vertex = 0; vertex < 4; vertex++) {
                    int[] corner = CORNERS[FACES[side][vertex]];
                    draw.addVertexWithUV(x + box[corner[0] * 3] * dx, y + box[1 + corner[1] * 3] * dy,
                        z + box[2 + corner[2] * 3] * dz,
                        vertex == 0 || vertex == 3 ? icon.getMinU() : icon.getMaxU(),
                        vertex < 2 ? icon.getMaxV() : icon.getMinV());
                }
            }
        }
        draw.draw();
    }
}
