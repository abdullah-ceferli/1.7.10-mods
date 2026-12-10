package dev.industrialtechnology.builder;

import com.mojang.authlib.GameProfile;
import cpw.mods.fml.common.eventhandler.Event;
import cpw.mods.fml.common.eventhandler.SubscribeEvent;
import cpw.mods.fml.common.registry.GameRegistry;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.List;
import java.util.Random;
import java.util.UUID;
import net.minecraft.block.Block;
import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.init.Blocks;
import net.minecraft.init.Items;
import net.minecraft.inventory.Container;
import net.minecraft.inventory.InventoryCrafting;
import net.minecraft.item.ItemStack;
import net.minecraft.item.crafting.CraftingManager;
import net.minecraft.nbt.NBTTagCompound;
import net.minecraft.network.NetHandlerPlayServer;
import net.minecraft.network.NetworkManager;
import net.minecraft.network.Packet;
import net.minecraft.server.MinecraftServer;
import net.minecraft.util.IChatComponent;
import net.minecraft.world.WorldServer;
import net.minecraft.world.WorldSettings;
import net.minecraftforge.common.MinecraftForge;
import net.minecraftforge.common.util.FakePlayer;
import net.minecraftforge.event.entity.player.PlayerInteractEvent;
import net.minecraftforge.event.world.BlockEvent;

public final class PatternNativeChecks {
    private final BuilderNativeChecks checks;
    private final WorldServer world;
    private final FakePlayer player;
    private ItemStack tool = new ItemStack(BuilderRegistry.patternStick);

    static void run(BuilderNativeChecks checks, WorldServer world) {
        new PatternNativeChecks(checks, world).run();
    }

    private PatternNativeChecks(BuilderNativeChecks checks, WorldServer world) {
        this.checks = checks;
        this.world = world;
        player = new FakePlayer(world, new GameProfile(UUID.fromString("39bf03a9-0c22-46e6-9662-45dce47043dc"), "PatternQA")) {
            @Override public void sendPlayerAbilities() {}
            @Override public void addChatMessage(IChatComponent message) {}
        };
        player.playerNetServerHandler = new NetHandlerPlayServer(MinecraftServer.getServer(), new NetworkManager(false), player) {
            @Override public void sendPacket(Packet packet) {}
        };
        player.theItemInWorldManager.setGameType(WorldSettings.GameType.SURVIVAL);
        player.inventory.currentItem = 0;
        player.inventory.mainInventory[0] = tool;
    }

    private void run() {
        checks.test("The Yellow Builder's Stick crafts in Survival with gold, redstone and a stick", () -> {
            InventoryCrafting grid = new InventoryCrafting(new Container() {
                @Override public boolean canInteractWith(EntityPlayer player) { return true; }
            }, 3, 3);
            grid.setInventorySlotContents(1, new ItemStack(Items.gold_ingot));
            grid.setInventorySlotContents(4, new ItemStack(Items.redstone));
            grid.setInventorySlotContents(7, new ItemStack(Items.stick));
            ItemStack result = CraftingManager.getInstance().findMatchingRecipe(grid, world);
            checks.check(result != null && result.getItem() == BuilderRegistry.patternStick, "Missing recipe");
        });
        checks.test("Two right-clicks save a mixed line, including its gap and the first-click anchor, through item NBT", () -> {
            support(104);
            world.setBlock(68, 70, 104, Blocks.log, 5, 2);
            world.setBlock(69, 70, 104, Blocks.gravel, 0, 2);
            world.setBlock(71, 70, 104, Blocks.wool, 10, 2);
            world.setBlock(72, 70, 104, Blocks.stone, 0, 2);
            click(72, 70, 104, false);
            checks.check(BuilderData.anchor(player, tool).equals(new BuildPos(72, 70, 104)), "Missing first corner");
            click(68, 70, 104, false);
            NBTTagCompound serialized = new NBTTagCompound();
            tool.writeToNBT(serialized);
            tool = ItemStack.loadItemStackFromNBT(serialized);
            player.inventory.mainInventory[0] = tool;
            BuilderPattern pattern = BuilderPattern.read(tool);
            checks.check(pattern.cells.size() == 4 && pattern.cells.get(0).x == -4 && pattern.cells.get(3).x == 0,
                "Wrong anchor or block count after NBT reload");
            checks.check(BuilderData.anchor(player, tool) == null, "Completed selection stayed open");
        });
        checks.test("Survival paste keeps block order, log axis and wool variant, spends exact inventory and leaves the source intact", () -> {
            supplyLine();
            support(108);
            paste(72, 69, 108);
            block(68, 70, 108, Blocks.log, 5);
            block(69, 70, 108, Blocks.gravel, 0);
            block(70, 70, 108, Blocks.air, 0);
            block(71, 70, 108, Blocks.wool, 10);
            block(72, 70, 108, Blocks.stone, 0);
            block(68, 70, 104, Blocks.log, 5);
            block(71, 70, 104, Blocks.wool, 10);
            for (int slot = 1; slot <= 4; slot++) checks.check(player.inventory.mainInventory[slot] == null, "Wrong survival cost");
            checks.check(player.inventory.mainInventory[5].stackSize == 3, "Wrong wool variant spent");
        });
        checks.test("Repeating the paste skips occupied cells and refunds a canceled Forge placement", () -> {
            supplyLine();
            support(112);
            world.setBlock(71, 70, 112, Blocks.brick_block, 0, 2);
            Guard guard = new Guard();
            MinecraftForge.EVENT_BUS.register(guard);
            try { paste(72, 69, 112); } finally { MinecraftForge.EVENT_BUS.unregister(guard); }
            block(68, 70, 112, Blocks.log, 5);
            block(69, 70, 112, Blocks.air, 0);
            block(71, 70, 112, Blocks.brick_block, 0);
            block(72, 70, 112, Blocks.stone, 0);
            checks.check(guard.placementCanceled && count(Blocks.gravel, 0) == 1 && count(Blocks.wool, 10) == 1,
                "Blocked paste spent materials or bypassed Forge");
        });
        checks.test("Insufficient Survival stock stops the paste at the first missing material", () -> {
            supplyLine();
            player.inventory.mainInventory[2] = null;
            support(116);
            paste(72, 69, 116);
            block(68, 70, 116, Blocks.log, 5);
            for (int x = 69; x <= 72; x++) block(x, 70, 116, Blocks.air, 0);
            checks.check(count(Blocks.wool, 10) == 1 && count(Blocks.stone, 0) == 1, "Spent materials after a missing block");
        });
        checks.test("Protection can stop the paste at interaction time and chests cannot enter a pattern", () -> {
            support(118);
            Guard guard = new Guard();
            MinecraftForge.EVENT_BUS.register(guard);
            try { paste(72, 69, 118); } finally { MinecraftForge.EVENT_BUS.unregister(guard); }
            block(68, 70, 118, Blocks.air, 0);
            checks.check(guard.interactionDenied && count(Blocks.stone, 0) == 1, "An interaction denied item use");
            world.setBlock(72, 70, 105, Blocks.chest, 0, 2);
            click(72, 70, 104, false);
            click(72, 70, 105, false);
            checks.check(BuilderPattern.read(tool).cells.size() == 4, "Rejected copy replaced the last saved pattern");
            player.setSneaking(true);
            player.theItemInWorldManager.tryUseItem(player, world, tool);
            player.setSneaking(false);
            checks.check(BuilderData.anchor(player, tool) == null && BuilderPattern.read(tool).cells.size() == 4,
                "Sneak-right-click air did not clear the selection and retain the copy");
        });
        checks.test("Copied floors and walls preserve both axes and negative offsets in Creative", () -> {
            player.theItemInWorldManager.setGameType(WorldSettings.GameType.CREATIVE);
            for (int i = 1; i < player.inventory.mainInventory.length; i++) player.inventory.mainInventory[i] = null;
            world.setBlock(74, 70, 104, Blocks.brick_block, 0, 2);
            world.setBlock(75, 70, 105, Blocks.glass, 0, 2);
            click(75, 70, 105, false);
            click(74, 70, 104, false);
            world.setBlock(76, 69, 108, Blocks.cobblestone, 0, 2);
            paste(76, 69, 108);
            block(75, 70, 107, Blocks.brick_block, 0);
            block(76, 70, 108, Blocks.glass, 0);
            block(76, 70, 107, Blocks.air, 0);
            world.setBlock(76, 70, 104, Blocks.stone, 0, 2);
            world.setBlock(77, 71, 104, Blocks.wool, 4, 2);
            click(77, 71, 104, false);
            click(76, 70, 104, false);
            world.setBlock(78, 70, 108, Blocks.cobblestone, 0, 2);
            paste(78, 70, 108);
            block(77, 70, 108, Blocks.stone, 0);
            block(78, 71, 108, Blocks.wool, 4);
            checks.check(count(Blocks.wool, 4) == 0, "Creative created inventory blocks");
        });
        Block andesite = GameRegistry.findBlock("chisel", "andesite");
        if (andesite != null) {
            checks.test("A Survival copy keeps Chisel polished andesite, stone and gravel at their original offsets", () -> {
                player.theItemInWorldManager.setGameType(WorldSettings.GameType.SURVIVAL);
                support(120);
                support(124);
                world.setBlock(68, 70, 120, andesite, 1, 2);
                world.setBlock(69, 70, 120, Blocks.stone, 0, 2);
                world.setBlock(70, 70, 120, Blocks.gravel, 0, 2);
                click(68, 70, 120, false);
                click(70, 70, 120, false);
                player.inventory.mainInventory[1] = new ItemStack(andesite, 1, 1);
                player.inventory.mainInventory[2] = new ItemStack(Blocks.stone);
                player.inventory.mainInventory[3] = new ItemStack(Blocks.gravel);
                paste(68, 69, 124);
                block(68, 70, 124, andesite, 1);
                block(69, 70, 124, Blocks.stone, 0);
                block(70, 70, 124, Blocks.gravel, 0);
                for (int i = 1; i <= 3; i++) checks.check(player.inventory.mainInventory[i] == null, "Wrong Survival cost");
            });
        }
        Block accent = andesite == null ? Blocks.wool : andesite;
        int accentMeta = andesite == null ? 4 : 1;
        checks.test("Random Fill expands a three-block sample into a mixed Survival roof and charges the exact successful placements", () -> {
            player.theItemInWorldManager.setGameType(WorldSettings.GameType.SURVIVAL);
            support(94);
            world.setBlock(68, 70, 94, Blocks.stone, 0, 2);
            world.setBlock(69, 70, 94, Blocks.gravel, 0, 2);
            world.setBlock(70, 70, 94, accent, accentMeta, 2);
            click(68, 70, 94, false);
            click(70, 70, 94, false);
            sneakAir();
            checks.check(BuilderData.randomFill(tool), "Air use did not enable Random Fill");
            player.inventory.mainInventory[1] = new ItemStack(Blocks.stone, 5, 0);
            player.inventory.mainInventory[2] = new ItemStack(Blocks.gravel, 5, 0);
            player.inventory.mainInventory[3] = new ItemStack(accent, 5, accentMeta);
            for (int z = 96; z <= 99; z++) support(z);
            world.setBlock(71, 70, 99, Blocks.brick_block, 0, 2);
            click(68, 69, 96, true);
            checks.check(!BuilderService.active(player) && world.isAirBlock(68, 70, 96), "Placed blocks before the second corner");
            world.rand.setSeed(0);
            click(71, 69, 99, true);
            BuilderService.step();
            checks.check(!BuilderService.active(player) && BuilderData.anchor(player, tool) == null, "Fill did not complete");
            List<Block> sample = Arrays.asList(Blocks.stone, Blocks.gravel, accent);
            List<Block> shuffled = new ArrayList<Block>(sample);
            Collections.shuffle(shuffled, new Random(0));
            checks.check(!shuffled.equals(sample), "Test seed must reorder the sample");
            for (int i = 0; i < 3; i++) block(68 + i, 70, 96, shuffled.get(i), shuffled.get(i) == accent ? accentMeta : 0);
            int[] totals = new int[3];
            for (int z = 96; z <= 99; z++) {
                for (int x = 68; x <= 71; x++) {
                    if (x == 71 && z == 99) continue;
                    int item = sample.indexOf(world.getBlock(x, 70, z));
                    checks.check(item >= 0, "Unexpected block in the filled roof");
                    totals[item]++;
                }
            }
            block(71, 70, 99, Blocks.brick_block, 0);
            for (int i = 0; i < 3; i++) {
                checks.check(totals[i] == 5 && player.inventory.mainInventory[i + 1] == null, "Wrong roof mix or Survival cost");
            }
        });
        checks.test("Random Fill cancels a destination selection and switches back to exact paste with the original sample", () -> {
            support(100);
            click(68, 69, 100, true);
            sneakAir();
            checks.check(BuilderData.randomFill(tool) && BuilderData.anchor(player, tool) == null,
                "Cancel switched mode or kept the selection");
            sneakAir();
            checks.check(!BuilderData.randomFill(tool), "Idle air use did not restore Copy/Paste");
            player.inventory.mainInventory[1] = new ItemStack(Blocks.stone);
            player.inventory.mainInventory[2] = new ItemStack(Blocks.gravel);
            player.inventory.mainInventory[3] = new ItemStack(accent, 1, accentMeta);
            paste(68, 69, 100);
            block(68, 70, 100, Blocks.stone, 0);
            block(69, 70, 100, Blocks.gravel, 0);
            block(70, 70, 100, accent, accentMeta);
        });
        checks.test("A stone-heavy shuffled row keeps stone pairs and breaks up longer streaks without changing material counts", () -> {
            support(88);
            world.setBlock(68, 70, 88, Blocks.stone, 0, 2);
            world.setBlock(69, 70, 88, Blocks.stone, 0, 2);
            world.setBlock(70, 70, 88, Blocks.gravel, 0, 2);
            world.setBlock(71, 70, 88, accent, accentMeta, 2);
            click(68, 70, 88, false);
            click(71, 70, 88, false);
            sneakAir();
            for (int x = 68; x <= 79; x++) world.setBlock(x, 69, 90, Blocks.cobblestone, 0, 2);
            player.inventory.mainInventory[1] = new ItemStack(Blocks.stone, 6, 0);
            player.inventory.mainInventory[2] = new ItemStack(Blocks.gravel, 3, 0);
            player.inventory.mainInventory[3] = new ItemStack(accent, 3, accentMeta);
            click(68, 69, 90, true);
            // For this sample a plain shuffle with seed 18 would put three stone in a row.
            world.rand.setSeed(18);
            click(79, 69, 90, true);
            BuilderService.step();
            boolean pair = false;
            int stone = 0, consecutive = 0;
            for (int x = 68; x <= 79; x++) {
                Block placed = world.getBlock(x, 70, 90);
                checks.check(placed == Blocks.stone || placed == Blocks.gravel || placed == accent,
                    "Missing block in randomized row");
                if (placed == Blocks.stone) {
                    stone++;
                    consecutive++;
                    pair |= consecutive == 2;
                    checks.check(consecutive <= 2, "Three stone together despite alternatives in the sample");
                } else {
                    consecutive = 0;
                }
            }
            checks.check(pair && stone == 6, "Stone pairs or proportions were lost");
            for (int i = 1; i <= 3; i++) checks.check(player.inventory.mainInventory[i] == null, "Wrong Survival cost");
        });
    }

    private void sneakAir() {
        player.setSneaking(true);
        player.theItemInWorldManager.tryUseItem(player, world, tool);
        player.setSneaking(false);
    }

    private void click(int x, int y, int z, boolean sneak) {
        player.setSneaking(sneak);
        player.setPosition(x + .5, y + 2, z - 2.5);
        player.theItemInWorldManager.activateBlockOrUseItem(player, world, tool, x, y, z, 1, .5F, 1, .5F);
        player.setSneaking(false);
    }

    private void paste(int x, int supportY, int z) {
        click(x, supportY, z, true);
        BuilderService.step();
        checks.check(!BuilderService.active(player), "Small paste did not finish");
    }

    private void block(int x, int y, int z, Block expected, int meta) {
        checks.check(world.getBlock(x, y, z) == expected && world.getBlockMetadata(x, y, z) == meta,
            "Wrong block at " + x + ", " + y + ", " + z + ": " + world.getBlock(x, y, z));
    }

    private void support(int z) {
        for (int x = 68; x <= 72; x++) world.setBlock(x, 69, z, Blocks.cobblestone, 0, 2);
    }

    private void supplyLine() {
        player.inventory.mainInventory[1] = new ItemStack(Blocks.log, 1, 1);
        player.inventory.mainInventory[2] = new ItemStack(Blocks.gravel);
        player.inventory.mainInventory[3] = new ItemStack(Blocks.wool, 1, 10);
        player.inventory.mainInventory[4] = new ItemStack(Blocks.stone);
        player.inventory.mainInventory[5] = new ItemStack(Blocks.wool, 3, 4);
    }

    private int count(Block block, int damage) {
        int count = 0;
        for (ItemStack item : player.inventory.mainInventory) {
            if (item != null && Block.getBlockFromItem(item.getItem()) == block && item.getItemDamage() == damage) count += item.stackSize;
        }
        return count;
    }

    public static final class Guard {
        boolean placementCanceled, interactionDenied;

        @SubscribeEvent public void onPlace(BlockEvent.PlaceEvent event) {
            if (event.x == 69 && event.y == 70 && event.z == 112) {
                placementCanceled = true;
                event.setCanceled(true);
            }
        }

        @SubscribeEvent public void onClick(PlayerInteractEvent event) {
            if (event.x == 72 && event.y == 69 && event.z == 118) {
                interactionDenied = true;
                event.useItem = Event.Result.DENY;
            }
        }
    }
}
