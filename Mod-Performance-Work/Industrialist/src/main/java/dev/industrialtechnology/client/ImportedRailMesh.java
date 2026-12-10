package dev.industrialtechnology.client;

import java.io.BufferedInputStream;
import java.io.DataInputStream;
import java.io.IOException;
import java.util.HashMap;
import java.util.Map;
import net.minecraft.client.Minecraft;
import net.minecraft.util.ResourceLocation;
import org.lwjgl.opengl.GL11;

/** Textured display lists for the checked and converted Immersive Railroading artwork. */
final class ImportedRailMesh {
    private static final String BASE = "models/railway/upstream/";
    private static final Map<String, ImportedRailMesh> MODELS = new HashMap<>();

    final Part[] parts;
    final double driverRadius;

    private ImportedRailMesh(Part[] parts) {
        this.parts = parts;
        double radius = 0;
        for (Part part : parts) {
            if (part.kind == Part.WHEEL && part.bogie == 0) {
                radius = part.radius;
                break;
            }
        }
        driverRadius = radius;
    }

    static ImportedRailMesh get(String name) {
        ImportedRailMesh model = MODELS.get(name);
        if (model == null) {
            model = load(name);
            MODELS.put(name, model);
        }
        return model;
    }

    static void clear() {
        for (ImportedRailMesh model : MODELS.values()) {
            for (Part part : model.parts) {
                for (Batch batch : part.batches) GL11.glDeleteLists(batch.list, 1);
            }
        }
        MODELS.clear();
    }

    private static ImportedRailMesh load(String model) {
        String base = BASE + model + "/";
        ResourceLocation mesh = new ResourceLocation("industrialtech", base + "mesh.bin");
        Minecraft minecraft = Minecraft.getMinecraft();
        try (DataInputStream stream = new DataInputStream(new BufferedInputStream(
                minecraft.getResourceManager().getResource(mesh).getInputStream()))) {
            if (stream.readInt() != 0x49525232) throw new IOException("Unknown railway mesh format");
            int count = stream.readUnsignedShort();
            if (count < 1 || count > 256) throw new IOException("Invalid railway mesh part count");
            Part[] parts = new Part[count];
            for (int i = 0; i < count; i++) {
                int kind = stream.readUnsignedByte();
                if (kind > Part.SLIDE_DOOR) throw new IOException("Unknown railway part");
                float x = stream.readFloat(), y = stream.readFloat(), z = stream.readFloat();
                float bogie = stream.readFloat(), radius = stream.readFloat();
                int batches = stream.readUnsignedShort();
                if (batches < 1 || batches > 80) throw new IOException("Invalid railway material count");
                Batch[] materials = new Batch[batches];
                for (int j = 0; j < batches; j++) {
                    String filename = stream.readUTF();
                    if (!filename.matches("[A-Za-z0-9_.-]+\\.png")) throw new IOException("Invalid railway material name");
                    ResourceLocation texture = new ResourceLocation("industrialtech", base + filename);
                    boolean glass = stream.readBoolean();
                    int vertices = stream.readInt();
                    if (vertices <= 0 || vertices > 400000 || vertices % 3 != 0) {
                        throw new IOException("Invalid railway triangle count");
                    }
                    materials[j] = new Batch(texture, glass, compile(stream, vertices));
                }
                parts[i] = new Part(kind, x, y, z, bogie, radius, materials);
            }
            return new ImportedRailMesh(parts);
        } catch (IOException error) {
            throw new IllegalStateException("Cannot load railway artwork " + mesh, error);
        }
    }

    private static int compile(DataInputStream stream, int vertices) throws IOException {
        // Read the complete batch before starting OpenGL compilation.
        float[] geometry = new float[vertices * 8];
        for (int i = 0; i < geometry.length; i++) geometry[i] = stream.readFloat();
        int list = GL11.glGenLists(1);
        GL11.glNewList(list, GL11.GL_COMPILE);
        GL11.glBegin(GL11.GL_TRIANGLES);
        for (int i = 0; i < geometry.length; i += 8) {
            GL11.glNormal3f(geometry[i + 3], geometry[i + 4], geometry[i + 5]);
            GL11.glTexCoord2f(geometry[i + 6], geometry[i + 7]);
            GL11.glVertex3f(geometry[i], geometry[i + 1], geometry[i + 2]);
        }
        GL11.glEnd();
        GL11.glEndList();
        return list;
    }

    static final class Part {
        static final int BODY = 0, BOGIE = 1, WHEEL = 2, ROD = 3, PISTON = 4, LIGHT = 5;
        static final int THROTTLE = 6, BRAKE = 7, PUMP = 8, DOOR = 9, REVERSER = 10, SLIDE_DOOR = 11;
        final int kind;
        final float x, y, z, bogie, radius;
        final boolean hasGlass;
        private final Batch[] batches;

        private Part(int kind, float x, float y, float z, float bogie, float radius, Batch[] batches) {
            this.kind = kind;
            this.x = x;
            this.y = y;
            this.z = z;
            this.bogie = bogie;
            this.radius = radius;
            this.batches = batches;
            boolean transparent = false;
            for (Batch batch : batches) transparent |= batch.glass;
            hasGlass = transparent;
        }

        void draw(boolean glass, String livery) {
            for (Batch batch : batches) {
                if (batch.glass == glass) {
                    Minecraft.getMinecraft().getTextureManager().bindTexture(batch.texture(livery));
                    GL11.glCallList(batch.list);
                }
            }
        }
    }

    private static final class Batch {
        final ResourceLocation texture;
        final boolean glass;
        final int list;
        private final Map<String, ResourceLocation> paint = new HashMap<>();

        private Batch(ResourceLocation texture, boolean glass, int list) {
            this.texture = texture;
            this.glass = glass;
            this.list = list;
        }

        ResourceLocation texture(String livery) {
            if (livery.isEmpty()) return texture;
            return paint.computeIfAbsent(livery, variant -> {
                String path = texture.getResourcePath();
                int split = path.lastIndexOf('/') + 1;
                ResourceLocation replacement = new ResourceLocation(texture.getResourceDomain(),
                        path.substring(0, split) + variant + '/' + path.substring(split));
                try {
                    Minecraft.getMinecraft().getResourceManager().getResource(replacement).getInputStream().close();
                    return replacement;
                } catch (IOException absent) {
                    return texture;
                }
            });
        }
    }
}
