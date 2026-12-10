package dev.industrialtechnology.blueprint;

import dev.industrialtechnology.core.IndustrialTechnology;
import java.io.*;
import java.nio.file.*;
import java.util.*;
import net.minecraft.nbt.CompressedStreamTools;
import net.minecraft.nbt.NBTSizeTracker;
import net.minecraft.nbt.NBTTagCompound;

final class BlueprintLibrary {
    private static final int MAX_FILES = 48;
    private static final int MAX_FILE_BYTES = 524288;
    private static Path directory;

    static void configure(File config) {
        directory = config.toPath().resolve("industrialtech-blueprints");
    }

    static List<Blueprint> list(UUID owner) throws IOException {
        Path folder = directory.resolve(owner.toString());
        List<Blueprint> results = new ArrayList<>();
        if (!Files.isDirectory(folder)) return results;
        try (DirectoryStream<Path> files = Files.newDirectoryStream(folder, "*.nbt")) {
            for (Path path : files) {
                if (results.size() >= MAX_FILES) break;
                try {
                    String file = path.getFileName().toString();
                    results.add(read(owner, UUID.fromString(file.substring(0, file.length() - 4))));
                } catch (IOException | IllegalArgumentException e) {
                    IndustrialTechnology.log.warn("Unreadable blueprint {}", path.getFileName());
                }
            }
        }
        results.sort(Comparator.comparing(blueprint -> blueprint.name, String.CASE_INSENSITIVE_ORDER));
        return results;
    }

    static Blueprint read(UUID owner, UUID id) throws IOException {
        Path file = file(owner, id);
        Blueprint blueprint = Blueprint.load(readFile(file));
        if (!id.equals(blueprint.id)) throw new IOException("Blueprint file name does not match its ID.");
        return blueprint;
    }

    static boolean delete(UUID owner, UUID id) throws IOException {
        return Files.deleteIfExists(file(owner, id));
    }

    static void add(UUID owner, Blueprint blueprint) throws IOException {
        Path target = file(owner, blueprint.id);
        Files.createDirectories(target.getParent());
        try (DirectoryStream<Path> files = Files.newDirectoryStream(target.getParent(), "*.nbt")) {
            int count = 0;
            for (Path path : files) if (++count >= MAX_FILES) throw new IllegalArgumentException("Your library holds up to 48 blueprints.");
        }
        writeFile(target, blueprint.save());
    }

    static boolean contains(UUID owner, UUID id) { return Files.isRegularFile(file(owner, id)); }

    static NBTTagCompound readFile(Path file) throws IOException {
        if (Files.size(file) > MAX_FILE_BYTES) throw new IOException("Blueprint file is too large.");
        return CompressedStreamTools.func_152457_a(Files.readAllBytes(file), new NBTSizeTracker(2097152));
    }

    static void writeFile(Path target, NBTTagCompound data) throws IOException {
        Files.createDirectories(target.getParent());
        Path pending = Files.createTempFile(target.getParent(), "blueprint-", ".tmp");
        try {
            byte[] compressed = CompressedStreamTools.compress(data);
            if (compressed.length > MAX_FILE_BYTES) throw new IOException("Blueprint file is too large.");
            Files.write(pending, compressed);
            try {
                Files.move(pending, target, StandardCopyOption.ATOMIC_MOVE);
            } catch (AtomicMoveNotSupportedException e) {
                Files.move(pending, target);
            }
        } finally {
            Files.deleteIfExists(pending);
        }
    }

    private static Path file(UUID owner, UUID id) {
        return folder(owner).resolve(id + ".nbt");
    }

    static Path folder(UUID owner) { return directory.resolve(owner.toString()); }

    private BlueprintLibrary() {}
}
