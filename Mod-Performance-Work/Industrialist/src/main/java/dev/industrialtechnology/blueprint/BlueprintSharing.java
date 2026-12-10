package dev.industrialtechnology.blueprint;

import dev.industrialtechnology.core.IndustrialTechnology;
import java.io.IOException;
import java.nio.file.DirectoryStream;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.UUID;
import net.minecraft.nbt.NBTTagCompound;

final class BlueprintSharing {
    private static final int INBOX_CAPACITY = 12;

    static final class Offer {
        final UUID id, senderId, sourceId;
        final String sender, name;
        final long sentAt;

        Offer(UUID id, NBTTagCompound tag) {
            this.id = id;
            senderId = UUID.fromString(tag.getString("SenderId"));
            sourceId = UUID.fromString(tag.getString("SourceId"));
            sender = tag.getString("Sender");
            name = tag.getCompoundTag("Blueprint").getString("Name");
            sentAt = tag.getLong("SentAt");
        }
    }

    static int count(UUID recipient) throws IOException {
        Path folder = inbox(recipient);
        if (!Files.isDirectory(folder)) return 0;
        int count = 0;
        try (DirectoryStream<Path> entries = Files.newDirectoryStream(folder, "*.nbt")) {
            for (Path entry : entries) if (++count >= INBOX_CAPACITY) break;
        }
        return count;
    }

    static List<Offer> list(UUID recipient) throws IOException {
        List<Offer> offers = new ArrayList<>();
        Path folder = inbox(recipient);
        if (!Files.isDirectory(folder)) return offers;
        try (DirectoryStream<Path> entries = Files.newDirectoryStream(folder, "*.nbt")) {
            int read = 0;
            for (Path entry : entries) {
                if (read++ >= INBOX_CAPACITY) break;
                try {
                    String filename = entry.getFileName().toString();
                    UUID id = UUID.fromString(filename.substring(0, filename.length() - 4));
                    offers.add(new Offer(id, BlueprintLibrary.readFile(entry)));
                } catch (IOException | IllegalArgumentException e) {
                    IndustrialTechnology.log.warn("Unreadable shared blueprint {}", entry.getFileName());
                }
            }
        }
        offers.sort(Comparator.comparingLong((Offer offer) -> offer.sentAt).reversed());
        return offers;
    }

    static void send(UUID sender, String senderName, UUID recipient, Blueprint blueprint) throws IOException {
        if (sender.equals(recipient)) throw new IllegalArgumentException("Choose another player.");
        for (Offer existing : list(recipient)) {
            if (sender.equals(existing.senderId) && blueprint.id.equals(existing.sourceId)) {
                throw new IllegalArgumentException("That player already has this copy waiting in their inbox.");
            }
        }
        if (count(recipient) >= INBOX_CAPACITY) throw new IllegalArgumentException("That player's blueprint inbox is full.");

        UUID id = UUID.randomUUID();
        NBTTagCompound data = new NBTTagCompound();
        data.setString("SenderId", sender.toString());
        data.setString("Sender", senderName);
        data.setString("SourceId", blueprint.id.toString());
        data.setLong("SentAt", System.currentTimeMillis());
        NBTTagCompound snapshot = blueprint.save();
        snapshot.setString("Id", id.toString());
        data.setTag("Blueprint", snapshot);
        BlueprintLibrary.writeFile(file(recipient, id), data);
    }

    static Blueprint accept(UUID recipient, UUID id) throws IOException {
        Path path = file(recipient, id);
        if (!Files.isRegularFile(path)) throw new IllegalArgumentException("That offer is no longer in your inbox.");
        Blueprint blueprint = Blueprint.load(BlueprintLibrary.readFile(path).getCompoundTag("Blueprint"));
        if (!id.equals(blueprint.id)) throw new IOException("The blueprint offer ID does not match.");
        // Use the same saved ID on retry if the server shut down before removing the offer.
        if (!BlueprintLibrary.contains(recipient, id)) BlueprintLibrary.add(recipient, blueprint);
        Files.deleteIfExists(path);
        return blueprint;
    }

    static void decline(UUID recipient, UUID id) throws IOException {
        Files.deleteIfExists(file(recipient, id));
    }

    private static Path inbox(UUID recipient) { return BlueprintLibrary.folder(recipient).resolve("inbox"); }
    private static Path file(UUID recipient, UUID offer) { return inbox(recipient).resolve(offer + ".nbt"); }

    private BlueprintSharing() {}
}
