package dev.industrialtechnology.builder;

import java.io.IOException;
import java.util.ArrayList;
import java.util.Collections;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Random;
import net.minecraft.block.Block;
import net.minecraft.entity.player.EntityPlayerMP;
import net.minecraft.init.Blocks;
import net.minecraft.item.Item;
import net.minecraft.item.ItemStack;
import net.minecraft.nbt.CompressedStreamTools;
import net.minecraft.nbt.NBTTagCompound;
import net.minecraft.nbt.NBTTagList;
import net.minecraft.world.World;

final class BuilderPattern {
    private static final String TAG = "Pattern";
    // 1.7.10 sends item NBT with a signed-short compressed length. Leave room for other tags.
    private static final int MAX_COMPRESSED_BYTES = 24 * 1024;
    final List<Cell> cells = new ArrayList<Cell>();

    static final class State {
        final Block block;
        final int metadata;
        final ItemStack material;

        State(Block block, int metadata, ItemStack material) {
            this.block = block;
            this.metadata = metadata;
            this.material = material;
        }
    }

    static final class Cell {
        final int x, y, z;
        final State state;

        Cell(int x, int y, int z, State state) {
            this.x = x;
            this.y = y;
            this.z = z;
            this.state = state;
        }

        BuildPos at(BuildPos origin) {
            return new BuildPos(origin.x + x, origin.y + y, origin.z + z);
        }
    }

    static final class Mix {
        private final List<Cell> order;
        private final Random random;
        private final Map<BuildPos, Block> placed = new HashMap<BuildPos, Block>();
        private int index;

        Mix(BuilderPattern pattern, Random random) {
            order = new ArrayList<Cell>(pattern.cells);
            this.random = random;
            Collections.shuffle(order, random);
        }

        State choose(BuildPos pos) {
            Block alongX = repeated(pos, 1, 0, 0);
            Block alongY = repeated(pos, 0, 1, 0);
            Block alongZ = repeated(pos, 0, 0, 1);
            // Keep each cycle's material counts while preferring a different block after a pair.
            for (int slot = index; slot < order.size(); slot++) {
                State candidate = order.get(slot).state;
                if (candidate.block != alongX && candidate.block != alongY && candidate.block != alongZ) {
                    Collections.swap(order, index, slot);
                    return candidate;
                }
            }
            return order.get(index).state;
        }

        private Block repeated(BuildPos pos, int x, int y, int z) {
            Block block = placed.get(new BuildPos(pos.x - x, pos.y - y, pos.z - z));
            return block != null && block == placed.get(new BuildPos(pos.x - 2 * x, pos.y - 2 * y, pos.z - 2 * z))
                ? block : null;
        }

        void placed(BuildPos pos, State state) {
            placed.put(pos, state.block);
            if (++index == order.size()) {
                index = 0;
                Collections.shuffle(order, random);
            }
        }
    }

    static String summary(ItemStack tool) {
        NBTTagCompound pattern = saved(tool);
        if (pattern == null) return "No pattern copied";
        return pattern.getInteger("Width") + " x " + pattern.getInteger("Height") + " x "
            + pattern.getInteger("Length") + " (" + pattern.getInteger("Blocks") + " blocks)";
    }

    static void capture(EntityPlayerMP player, ItemStack tool, BuildPos first, BuildPos second) {
        BuildShape bounds = new BuildShape(BuildMode.BOX, false, first, second);
        if (bounds.candidates > BuildShape.MAX_BLOCKS) {
            throw new IllegalArgumentException("Select at most 4,096 cells, including any gaps.");
        }
        World world = player.worldObj;
        for (int chunkX = bounds.minX >> 4; chunkX <= bounds.maxX >> 4; chunkX++) {
            for (int chunkZ = bounds.minZ >> 4; chunkZ <= bounds.maxZ >> 4; chunkZ++) {
                if (!world.getChunkProvider().chunkExists(chunkX, chunkZ)) {
                    throw new IllegalArgumentException("The whole selection must be in loaded chunks.");
                }
            }
        }

        NBTTagList palette = new NBTTagList();
        Map<String, Integer> ids = new HashMap<String, Integer>();
        int[] layout = new int[bounds.candidates];
        int blocks = 0;
        while (bounds.hasNext()) {
            int index = bounds.visited();
            BuildPos pos = bounds.next();
            Block block = world.getBlock(pos.x, pos.y, pos.z);
            if (block.isAir(world, pos.x, pos.y, pos.z)) continue;
            int metadata = world.getBlockMetadata(pos.x, pos.y, pos.z);
            ItemStack material = null;
            if (block.getMaterial().isSolid() && !block.hasTileEntity(metadata)
                    && world.getTileEntity(pos.x, pos.y, pos.z) == null) {
                // Forge's 1.7.10 pick-block hook can call client-only vanilla methods.
                Item item = Item.getItemFromBlock(block);
                if (item != null) {
                    material = new ItemStack(item, 1, block.getDamageValue(world, pos.x, pos.y, pos.z));
                }
            }
            if (!supported(block, metadata, material)) {
                throw new IllegalArgumentException("Can't copy " + block.getLocalizedName()
                    + " at " + pos.x + ", " + pos.y + ", " + pos.z + ". Select ordinary building blocks.");
            }
            String blockName = Block.blockRegistry.getNameForObject(block);
            String itemName = Item.itemRegistry.getNameForObject(material.getItem());
            int damage = material.getItemDamage();
            String key = blockName + '/' + metadata + '/' + itemName + '/' + damage;
            Integer id = ids.get(key);
            if (id == null) {
                NBTTagCompound state = new NBTTagCompound();
                state.setString("Block", blockName);
                state.setInteger("Meta", metadata);
                state.setString("Item", itemName);
                state.setInteger("Damage", damage);
                palette.appendTag(state);
                id = palette.tagCount();
                ids.put(key, id);
            }
            layout[index] = id;
            blocks++;
        }
        if (blocks == 0) throw new IllegalArgumentException("The selection is empty.");

        NBTTagCompound pattern = new NBTTagCompound();
        pattern.setInteger("Width", bounds.nx);
        pattern.setInteger("Height", bounds.ny);
        pattern.setInteger("Length", bounds.nz);
        pattern.setInteger("X", bounds.minX - first.x);
        pattern.setInteger("Y", bounds.minY - first.y);
        pattern.setInteger("Z", bounds.minZ - first.z);
        pattern.setInteger("Blocks", blocks);
        pattern.setTag("Palette", palette);
        pattern.setIntArray("Layout", layout);
        try {
            if (CompressedStreamTools.compress(pattern).length > MAX_COMPRESSED_BYTES) {
                throw new IllegalArgumentException("This pattern has too many different block variants. Select a smaller area.");
            }
        } catch (IOException e) {
            throw new IllegalArgumentException("The pattern could not be saved.", e);
        }
        BuilderData.tag(tool).setTag(TAG, pattern);
    }

    static BuilderPattern read(ItemStack tool) {
        NBTTagCompound pattern = saved(tool);
        if (pattern == null) throw new IllegalArgumentException("Right-click two source corners to copy blocks first.");
        int width = pattern.getInteger("Width");
        int height = pattern.getInteger("Height");
        int length = pattern.getInteger("Length");
        int x = pattern.getInteger("X");
        int y = pattern.getInteger("Y");
        int z = pattern.getInteger("Z");
        if (!validAxis(width, x) || !validAxis(height, y) || !validAxis(length, z)
                || width * height * length > BuildShape.MAX_BLOCKS) throw invalid();
        int[] layout = pattern.getIntArray("Layout");
        NBTTagList palette = pattern.getTagList("Palette", 10);
        if (layout.length != width * height * length || palette.tagCount() > layout.length) throw invalid();
        State[] states = new State[palette.tagCount() + 1];
        for (int i = 1; i < states.length; i++) {
            NBTTagCompound state = palette.getCompoundTagAt(i - 1);
            Block block = (Block) Block.blockRegistry.getObject(state.getString("Block"));
            Item item = (Item) Item.itemRegistry.getObject(state.getString("Item"));
            int metadata = state.getInteger("Meta");
            ItemStack material = item == null ? null : new ItemStack(item, 1, state.getInteger("Damage"));
            if (!supported(block, metadata, material)) {
                throw new IllegalArgumentException("This pattern contains an unavailable block. Copy a fresh selection.");
            }
            states[i] = new State(block, metadata, material);
        }

        BuilderPattern result = new BuilderPattern();
        for (int i = 0; i < layout.length; i++) {
            int state = layout[i];
            if (state == 0) continue;
            if (state < 0 || state >= states.length) throw invalid();
            result.cells.add(new Cell(x + i % width, y + i / (width * length), z + i / width % length, states[state]));
        }
        if (result.cells.isEmpty()) throw invalid();
        return result;
    }

    private static NBTTagCompound saved(ItemStack tool) {
        NBTTagCompound tag = tool.getTagCompound();
        return tag != null && tag.hasKey(TAG, 10) ? tag.getCompoundTag(TAG) : null;
    }

    private static boolean supported(Block block, int metadata, ItemStack material) {
        return block != null && block != Blocks.air && block.getMaterial().isSolid()
            && metadata >= 0 && metadata <= 15 && !block.hasTileEntity(metadata)
            && BuilderData.ordinary(material) && Block.getBlockFromItem(material.getItem()) == block
            && material.getItemDamage() >= 0 && material.getItemDamage() < Short.MAX_VALUE;
    }

    private static boolean validAxis(int length, int offset) {
        return length >= 1 && length <= BuildShape.MAX_SIDE && (offset == 0 || offset == 1 - length);
    }

    private static IllegalArgumentException invalid() {
        return new IllegalArgumentException("The saved pattern is invalid. Copy a fresh selection.");
    }
}
