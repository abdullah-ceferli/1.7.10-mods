package dev.industrialtechnology.blueprint;

import cpw.mods.fml.common.network.ByteBufUtils;
import cpw.mods.fml.common.network.simpleimpl.*;
import cpw.mods.fml.relauncher.Side;
import dev.industrialtechnology.core.IndustrialTechnology;
import dev.industrialtechnology.core.ServerWork;
import io.netty.buffer.ByteBuf;
import java.io.IOException;
import java.util.Arrays;
import net.minecraft.entity.player.EntityPlayerMP;
import net.minecraft.nbt.CompressedStreamTools;
import net.minecraft.nbt.NBTSizeTracker;
import net.minecraft.nbt.NBTTagCompound;

public final class BlueprintPackets {
    public static final int ADD = 0, DETAIL = 1, PREVIEW = 2, LIBRARY = 3, DELETE = 4, ADD_BASE_TOP = 5;
    public static final int RECIPIENTS = 6, SEND_COPY = 7, INBOX = 8, ACCEPT = 9, DECLINE = 10, ROTATE = 11;
    public static final int FREE_PREVIEW = 12, FREE_BUILD = 13, CANCEL_PREVIEW = 14;
    public static final int FREE_RANGE = 16;
    public static final int PART_BYTES = 24000, MAX_PARTS = 32;
    private static int revision;

    public static void register(SimpleNetworkWrapper channel) {
        channel.registerMessage(CommandHandler.class, Command.class, 15, Side.SERVER);
        channel.registerMessage(ViewHandler.class, View.class, 16, Side.CLIENT);
    }

    public static final class Command implements IMessage {
        public int action;
        public String text;
        public Command() {}
        public Command(int action, String text) { this.action = action; this.text = text; }
        @Override public void toBytes(ByteBuf buffer) {
            buffer.writeByte(action);
            ByteBufUtils.writeUTF8String(buffer, text);
        }
        @Override public void fromBytes(ByteBuf buffer) {
            action = buffer.readUnsignedByte();
            text = ByteBufUtils.readUTF8String(buffer);
        }
    }

    public static final class CommandHandler implements IMessageHandler<Command, IMessage> {
        @Override public IMessage onMessage(Command packet, MessageContext context) {
            EntityPlayerMP player = context.getServerHandler().playerEntity;
            int limit = packet.action == SEND_COPY ? 73 : Blueprint.MAX_NAME;
            if (packet.text.length() <= limit && packet.action <= CANCEL_PREVIEW) {
                ServerWork.enqueue(() -> BlueprintService.command(player, packet.action, packet.text));
            }
            return null;
        }
    }

    public static final class View implements IMessage {
        public int revision, part, parts;
        public byte[] data;
        public View() {}
        View(int revision, int part, int parts, byte[] data) {
            this.revision = revision; this.part = part; this.parts = parts; this.data = data;
        }
        @Override public void toBytes(ByteBuf buffer) {
            buffer.writeInt(revision).writeByte(part).writeByte(parts).writeShort(data.length).writeBytes(data);
        }
        @Override public void fromBytes(ByteBuf buffer) {
            revision = buffer.readInt();
            part = buffer.readUnsignedByte();
            parts = buffer.readUnsignedByte();
            int size = buffer.readUnsignedShort();
            if (parts < 1 || parts > MAX_PARTS || part >= parts || size < 1 || size > PART_BYTES || size != buffer.readableBytes()) {
                throw new IllegalArgumentException("Invalid blueprint view packet.");
            }
            data = new byte[size];
            buffer.readBytes(data);
        }
    }

    public static final class ViewHandler implements IMessageHandler<View, IMessage> {
        @Override public IMessage onMessage(View packet, MessageContext context) {
            IndustrialTechnology.proxy.acceptBlueprintView(packet);
            return null;
        }
    }

    static void send(EntityPlayerMP player, NBTTagCompound tag) throws IOException {
        byte[] data = CompressedStreamTools.compress(tag);
        int parts = (data.length + PART_BYTES - 1) / PART_BYTES;
        if (parts > MAX_PARTS) throw new IOException("Blueprint screen exceeds packet limit.");
        int id = ++revision;
        for (int i = 0; i < parts; i++) {
            IndustrialTechnology.network.sendTo(new View(id, i, parts,
                Arrays.copyOfRange(data, i * PART_BYTES, Math.min(data.length, (i + 1) * PART_BYTES))), player);
        }
    }

    public static NBTTagCompound decode(byte[] bytes) throws IOException {
        return CompressedStreamTools.func_152457_a(bytes, new NBTSizeTracker(4194304));
    }

    private BlueprintPackets() {}
}
