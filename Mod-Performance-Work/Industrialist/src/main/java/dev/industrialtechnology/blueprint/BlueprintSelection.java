package dev.industrialtechnology.blueprint;

import dev.industrialtechnology.builder.BuildPos;
import net.minecraft.nbt.NBTTagCompound;
import net.minecraftforge.common.util.ForgeDirection;

public final class BlueprintSelection {
    public static final int FIRST = 0, SECOND = 1, TOP = 2, READY = 3;
    private final boolean baseAndTop;
    private BuildPos first, second, top;

    BlueprintSelection(boolean baseAndTop) { this.baseAndTop = baseAndTop; }

    public BuildPos first() { return first; }

    public int stage() {
        if (first == null) return FIRST;
        if (second == null || !baseAndTop) return SECOND;
        return top == null ? TOP : READY;
    }

    boolean choose(BuildPos point, boolean adjust) {
        switch (stage()) {
            case FIRST: first = point; return false;
            case SECOND: second = point; return !baseAndTop;
            case TOP: top = point; return false;
            default:
                if (!adjust) return true;
                top = point;
                return false;
        }
    }

    public BuildPos opposite(BuildPos cursor) {
        if (first == null) return cursor;
        if (!baseAndTop) return cursor == null ? second : cursor;
        BuildPos baseEnd = second == null ? cursor : second;
        if (baseEnd == null) return first;
        int y = top != null ? top.y : second != null && cursor != null ? cursor.y : first.y;
        return new BuildPos(baseEnd.x, y, baseEnd.z);
    }

    public String instruction() {
        switch (stage()) {
            case FIRST: return baseAndTop ? "Pick a bottom corner" : "Pick the first corner";
            case SECOND: return baseAndTop ? "Pick the opposite base corner" : "Pick the opposite corner";
            case TOP: return "Pick a block at the top height";
            default: return "Right-click to save  |  Sneak-click to adjust height";
        }
    }

    public static BuildPos point(int x, int y, int z, int side, boolean adjacent) {
        ForgeDirection offset = adjacent ? ForgeDirection.getOrientation(side) : ForgeDirection.UNKNOWN;
        return new BuildPos(x + offset.offsetX, y + offset.offsetY, z + offset.offsetZ);
    }

    NBTTagCompound write() {
        NBTTagCompound tag = new NBTTagCompound();
        tag.setBoolean("BaseAndTop", baseAndTop);
        writePoint(tag, "First", first);
        writePoint(tag, "Second", second);
        writePoint(tag, "Top", top);
        return tag;
    }

    public static BlueprintSelection read(NBTTagCompound tag) {
        BlueprintSelection area = new BlueprintSelection(tag.getBoolean("BaseAndTop"));
        area.first = readPoint(tag, "First");
        area.second = readPoint(tag, "Second");
        area.top = readPoint(tag, "Top");
        return area;
    }

    private static void writePoint(NBTTagCompound tag, String key, BuildPos pos) {
        if (pos != null) tag.setIntArray(key, new int[] { pos.x, pos.y, pos.z });
    }

    private static BuildPos readPoint(NBTTagCompound tag, String key) {
        int[] pos = tag.getIntArray(key);
        return pos.length == 3 ? new BuildPos(pos[0], pos[1], pos[2]) : null;
    }
}
