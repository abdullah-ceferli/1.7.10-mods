package dev.industrialtechnology.blueprint;

import cpw.mods.fml.common.Loader;
import dev.industrialtechnology.builder.BuildPos;
import java.util.*;
import net.minecraft.block.Block;
import net.minecraft.init.Blocks;
import net.minecraft.item.Item;
import net.minecraft.item.ItemStack;
import net.minecraft.nbt.NBTTagCompound;
import net.minecraft.nbt.NBTTagList;

public final class Blueprint {
    public static final int MAX_AXIS = 96;
    static final int MAX_VOLUME = 262144;
    public static final int MAX_BLOCKS = 8192;
    public static final int MAX_NAME = 48;
    final UUID id;
    final String name;
    public final int width, height, depth;
    final List<State> palette;
    final int[] layout;

    Blueprint(UUID id, String name, int width, int height, int depth, List<State> palette, int[] layout) {
        this.id = id;
        this.name = name;
        this.width = width;
        this.height = height;
        this.depth = depth;
        this.palette = palette;
        this.layout = layout;
    }

    static String validName(String name) {
        String plain = name.replaceAll("[\\p{Cntrl}§]", "").trim();
        if (plain.isEmpty() || plain.length() > MAX_NAME) throw new IllegalArgumentException("Enter a building name up to 48 characters.");
        return plain;
    }

    public static final class Material {
        public final String item;
        public final int damage;

        Material(String item, int damage) { this.item = item; this.damage = damage; }

        public ItemStack stack() {
            Item value = (Item) Item.itemRegistry.getObject(item);
            return value == null ? null : new ItemStack(value, 1, damage);
        }

        @Override public int hashCode() { return item.hashCode() * 31 + damage; }
        @Override public boolean equals(Object other) {
            if (!(other instanceof Material)) return false;
            Material material = (Material) other;
            return damage == material.damage && item.equals(material.item);
        }
    }

    static final class State {
        static final int PLAIN = 0, HBM_CORE = 1, HBM_DUMMY = 2, DECORATION = 3, UNSUPPORTED = 4;
        final String block;
        final int meta, role, facing;
        final Material material;

        State(String block, int meta, int role, int facing, Material material) {
            this.block = block;
            this.meta = meta;
            this.role = role;
            this.facing = facing;
            this.material = material;
        }

        Block block() { return resolve(block); }
        String key() {
            return block + "#" + meta + "#" + role + "#" + facing + "#" + (material == null ? ""
                : material.item + "#" + material.damage);
        }

        NBTTagCompound tag() {
            NBTTagCompound tag = new NBTTagCompound();
            tag.setString("Block", block);
            tag.setInteger("Meta", meta);
            tag.setInteger("Role", role);
            tag.setInteger("Facing", facing);
            if (material != null) {
                tag.setString("Item", material.item);
                tag.setInteger("Damage", material.damage);
            }
            return tag;
        }

        static State read(NBTTagCompound tag) {
            String block = tag.getString("Block");
            String item = tag.getString("Item");
            int meta = tag.getInteger("Meta"), role = tag.getInteger("Role"), facing = tag.getInteger("Facing");
            int damage = tag.getInteger("Damage");
            if (!registryName(block) || !item.isEmpty() && !registryName(item) || meta < 0 || meta > 15
                    || role < PLAIN || role > UNSUPPORTED || facing < -1 || facing > 5 || damage < 0 || damage > 32767) {
                throw new IllegalArgumentException("Invalid blueprint block palette.");
            }
            if ((role == PLAIN || role == HBM_CORE) && item.isEmpty()) throw new IllegalArgumentException("Invalid material.");
            return new State(block, meta, role, facing, item.isEmpty() ? null : new Material(item, damage));
        }
    }

    static boolean registryName(String name) { return name.length() <= 180 && name.matches("[A-Za-z0-9_.-]+:[^#:\\p{Cntrl}]+"); }

    public static Block resolve(String name) {
        Block block = (Block) Block.blockRegistry.getObject(name);
        return block == Blocks.air ? null : block;
    }

    int cells() { return layout.length / 2; }
    State state(int cell) { return palette.get(layout[2 * cell + 1]); }

    BuildPos position(int cell, BuildPos origin) {
        int index = layout[2 * cell];
        return new BuildPos(origin.x + index % width, origin.y + index / (width * depth), origin.z + index / width % depth);
    }

    Map<Material, Integer> materials() {
        Map<Material, Integer> materials = new LinkedHashMap<>();
        for (int i = 0; i < cells(); i++) {
            Material material = state(i).material;
            if (material != null) materials.merge(material, 1, Integer::sum);
        }
        return materials;
    }

    Set<String> problems() {
        Set<String> problems = new LinkedHashSet<>();
        for (State state : palette) {
            if (state.block() == null) problems.add("Missing block " + state.block);
            else if (state.role == State.UNSUPPORTED) problems.add("Unsupported block " + state.block);
            else if (state.material != null && state.material.stack() == null) problems.add("Missing item " + state.material.item);
        }
        return problems;
    }

    NBTTagCompound header() {
        NBTTagCompound tag = new NBTTagCompound();
        tag.setInteger("Version", 1);
        tag.setString("Id", id.toString());
        tag.setString("Name", name);
        tag.setInteger("W", width);
        tag.setInteger("H", height);
        tag.setInteger("D", depth);
        return tag;
    }

    NBTTagCompound save() {
        NBTTagCompound tag = header();
        NBTTagList list = new NBTTagList();
        for (State state : palette) list.appendTag(state.tag());
        tag.setTag("States", list);
        tag.setIntArray("Cells", layout);
        return tag;
    }

    static Blueprint load(NBTTagCompound tag) {
        if (tag.getInteger("Version") != 1) throw new IllegalArgumentException("Unsupported blueprint file version.");
        int width = tag.getInteger("W"), height = tag.getInteger("H"), depth = tag.getInteger("D");
        if (!validSize(width) || !validSize(height) || !validSize(depth)
                || width * height * depth > MAX_VOLUME) throw new IllegalArgumentException("Invalid blueprint dimensions.");
        int[] cells = tag.getIntArray("Cells");
        NBTTagList states = tag.getTagList("States", 10);
        if (cells.length < 2 || cells.length > MAX_BLOCKS * 2 || cells.length % 2 != 0
                || states.tagCount() < 1 || states.tagCount() > cells.length / 2) throw new IllegalArgumentException("Invalid blueprint size.");
        List<State> palette = new ArrayList<>();
        boolean hbm = Loader.isModLoaded("hbm");
        boolean hasBeams = false;
        for (int i = 0; i < states.tagCount(); i++) {
            State state = State.read(states.getCompoundTagAt(i));
            hasBeams |= BlueprintLighting.SPOTLIGHT_BEAM.equals(state.block);
            if (hbm && state.block.startsWith("hbm:")) {
                Block block = state.block();
                if (BlueprintHbm.isSpotlight(block)) state = BlueprintHbm.captureSpotlight(block, state.meta);
            }
            palette.add(state);
        }
        int previous = -1;
        for (int i = 0; i < cells.length; i += 2) {
            if (cells[i] <= previous || cells[i] >= width * height * depth || cells[i + 1] < 0 || cells[i + 1] >= palette.size()) {
                throw new IllegalArgumentException("Invalid blueprint coordinates.");
            }
            previous = cells[i];
        }
        UUID id = UUID.fromString(tag.getString("Id"));
        String name = validName(tag.getString("Name"));
        if (hasBeams) return withoutSavedBeams(id, name, width, height, depth, palette, cells);
        return new Blueprint(id, name, width, height, depth, palette, cells);
    }

    private static Blueprint withoutSavedBeams(UUID id, String name, int width, int height, int depth,
                                               List<State> palette, int[] cells) {
        List<State> kept = new ArrayList<>();
        int[] remap = new int[palette.size()];
        Arrays.fill(remap, -1);
        int[] keptCells = new int[cells.length];
        int end = 0;
        for (int i = 0; i < cells.length; i += 2) {
            int old = cells[i + 1];
            State state = palette.get(old);
            if (BlueprintLighting.SPOTLIGHT_BEAM.equals(state.block)) continue;
            if (remap[old] == -1) {
                remap[old] = kept.size();
                kept.add(state);
            }
            keptCells[end++] = cells[i];
            keptCells[end++] = remap[old];
        }
        if (end == 0) throw new IllegalArgumentException("This blueprint contains only temporary spotlight beams.");
        return new Blueprint(id, name, width, height, depth, kept, Arrays.copyOf(keptCells, end));
    }

    private static boolean validSize(int size) { return size > 0 && size <= MAX_AXIS; }

    public static boolean fits(int width, int height, int depth) {
        return validSize(width) && validSize(height) && validSize(depth) && width * height * depth <= MAX_VOLUME;
    }
}
