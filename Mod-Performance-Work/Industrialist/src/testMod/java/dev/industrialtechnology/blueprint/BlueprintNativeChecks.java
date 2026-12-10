package dev.industrialtechnology.blueprint;

import com.mojang.authlib.GameProfile;
import dev.industrialtechnology.builder.BuildPos;
import java.util.*;
import net.minecraft.init.Blocks;
import net.minecraft.init.Items;
import net.minecraft.item.ItemStack;
import net.minecraft.tileentity.TileEntityChest;
import net.minecraft.world.WorldServer;
import net.minecraftforge.common.MinecraftForge;
import net.minecraftforge.common.util.FakePlayer;
import cpw.mods.fml.common.eventhandler.SubscribeEvent;
import net.minecraftforge.event.world.BlockEvent;

public final class BlueprintNativeChecks {
    private static final UUID OWNER = UUID.fromString("d7938e24-632f-4fd9-b964-c28190fb2af5");
    private static final UUID FRIEND = UUID.fromString("ae87d5fc-fc2a-4d46-a2d8-b7032f0e40cd");
    private final WorldServer world;
    final FakePlayer player;
    final ItemStack stick = new ItemStack(ItemBlueprintStick.item);

    public BlueprintNativeChecks(WorldServer world) {
        this.world = world;
        player = new FakePlayer(world, new GameProfile(OWNER, "BlueprintQA"));
        player.inventory.mainInventory[0] = stick;
    }

    public void basic() {
        try {
            world.setBlock(76, 81, 140, Blocks.stone, 0, 2);
            world.setBlock(77, 81, 140, Blocks.log, 5, 2);
            world.setBlock(78, 81, 140, Blocks.chest, 2, 2);
            TileEntityChest sourceChest = (TileEntityChest) world.getTileEntity(78, 81, 140);
            sourceChest.setInventorySlotContents(0, new ItemStack(Items.diamond, 8));
            Blueprint copied = BlueprintGeometry.capture(world, new BuildPos(76,81,140), new BuildPos(78,81,140), "Test Workshop");
            BlueprintLibrary.add(OWNER, copied);
            Blueprint stored = BlueprintLibrary.read(OWNER, copied.id);
            check(stored.cells() == 3 && stored.materials().size() == 3 && stored.problems().isEmpty(), "save/read or materials");

            BuildPos placed = new BuildPos(87,81,140);
            player.inventory.mainInventory[1] = new ItemStack(Blocks.stone);
            player.inventory.mainInventory[2] = new ItemStack(Blocks.log,1,1);
            try {
                BlueprintPlacement.place(player, stick, stored, placed, 1);
                check(false, "missing chest began build");
            } catch (IllegalArgumentException expected) {
                check(world.isAirBlock(87,81,140) && player.inventory.mainInventory[1].stackSize == 1,
                    "a partial build spent materials");
            }
            player.inventory.mainInventory[3] = new ItemStack(Blocks.chest);
            CancelProtectedPlacement cancel = new CancelProtectedPlacement();
            MinecraftForge.EVENT_BUS.register(cancel);
            try {
                BlueprintPlacement.place(player, stick, stored, placed, 1);
                check(false, "protected placement succeeded");
            } catch (IllegalArgumentException expected) {
                check(world.isAirBlock(87,81,140) && world.isAirBlock(88,81,140)
                    && new BlueprintMaterials(player, stick).carried(stored.state(2).material) == 1, "protected rollback failed");
            } finally {
                MinecraftForge.EVENT_BUS.unregister(cancel);
            }
            BlueprintPlacement.place(player, stick, stored, placed, 1);
            TileEntityChest chest = (TileEntityChest) world.getTileEntity(89,81,140);
            check(chest != null && chest.getStackInSlot(0) == null && sourceChest.getStackInSlot(0).stackSize == 8,
                "copied chest contained items or changed source");
            check(world.getBlockMetadata(88,81,140) == 5
                && world.getBlockMetadata(89,81,140) == world.getBlockMetadata(78,81,140),
                "log/chest orientation changed");
            for (Blueprint.Material material : stored.materials().keySet()) {
                check(new BlueprintMaterials(player, stick).carried(material) == 0, "Survival materials were not consumed");
            }

            Blueprint unknown = new Blueprint(UUID.randomUUID(), "Missing mod",1,1,1, Collections.singletonList(
                new Blueprint.State("removedmod:machine",0,Blueprint.State.PLAIN,-1,
                    new Blueprint.Material("removedmod:machine",0))), new int[]{0,0});
            Blueprint portable = Blueprint.load(unknown.save());
            check(portable.problems().contains("Missing block removedmod:machine")
                && BlueprintService.rendering(portable, 8).getBoolean("Unavailable"), "missing mod block was lost");
            player.capabilities.isCreativeMode = true;
            BlueprintPlacement.place(player, stick, stored, new BuildPos(94,81,140), 1);
            check(world.getBlock(94,81,140) == Blocks.stone && world.getTileEntity(96,81,140) instanceof TileEntityChest,
                "creative build with no items failed");
            player.capabilities.isCreativeMode = false;
        } catch (Exception e) {
            throw new IllegalStateException(e);
        }
    }

    public static void checkRestart(WorldServer world) {
        try {
            Blueprint blueprint = BlueprintLibrary.list(OWNER).stream()
                .filter(saved -> saved.name.equals("Test Workshop")).findFirst().get();
            check(blueprint.cells() == 3, "library lost its blueprint");
            BlueprintNativeChecks checks = new BlueprintNativeChecks(world);
            checks.player.capabilities.isCreativeMode = true;
            for (int x = 8; x <= 10; x++) world.getChunkFromChunkCoords(x, 8);
            BlueprintPlacement.place(checks.player, checks.stick, blueprint, new BuildPos(145,81,140), 1);
            check(world.getTileEntity(147,81,140) instanceof TileEntityChest, "saved blueprint failed to place");
        } catch (Exception e) {
            throw new IllegalStateException(e);
        }
    }

    public static void seedGallery(WorldServer world, UUID owner) {
        try {
            String[] names = {"Antenna", "Boiler", "Platform"};
            for (int i = 0; i < names.length; i++) {
                BuildPos first = new BuildPos(36+i,65,42);
                BlueprintLibrary.add(owner, BlueprintGeometry.capture(world,first,
                    new BuildPos(37+i,66,42),names[i]));
            }
        } catch (Exception e) {
            throw new IllegalStateException(e);
        }
    }

    public static void checkGalleryPyramid(UUID owner, boolean present) {
        try {
            Blueprint pyramid = BlueprintLibrary.list(owner).stream()
                .filter(saved -> saved.name.equals("Step Pyramid")).findFirst().orElse(null);
            check((pyramid != null) == present, "the pyramid entry was not saved or deleted");
            if (pyramid != null) {
                check(pyramid.width == 5 && pyramid.depth == 5 && pyramid.height == 3 && pyramid.cells() == 33,
                    "footprint, height, or adjacent-space selection was wrong");
                check(BlueprintLibrary.list(owner).size() == 6, "another blueprint changed");
            } else {
                check(BlueprintLibrary.list(owner).size() == 5, "deletion removed another blueprint");
            }
        } catch (Exception e) {
            throw new IllegalStateException(e);
        }
    }

    public static void sharing() {
        try {
            Blueprint original = BlueprintLibrary.list(OWNER).stream()
                .filter(saved -> saved.name.equals("Test Workshop")).findFirst().get();
            BlueprintSharing.send(OWNER, "WorkshopBuilder", FRIEND, original);
            BlueprintSharing.Offer offer = BlueprintSharing.list(FRIEND).get(0);
            check(offer.name.equals(original.name) && offer.sender.equals("WorkshopBuilder")
                && BlueprintLibrary.list(FRIEND).isEmpty(), "a share was saved before approval");
            try {
                BlueprintSharing.accept(OWNER, offer.id);
                check(false, "another account accepted the offer");
            } catch (IllegalArgumentException expected) {}
            Blueprint copy = BlueprintSharing.accept(FRIEND, offer.id);
            check(!copy.id.equals(original.id) && Arrays.equals(copy.layout, original.layout)
                && BlueprintSharing.list(FRIEND).isEmpty() && BlueprintLibrary.contains(OWNER, original.id),
                "accept did not save an independent copy");
            BlueprintLibrary.delete(FRIEND, copy.id);
            check(BlueprintLibrary.contains(OWNER, original.id), "recipient deletion affected sender");
            BlueprintSharing.send(OWNER, "WorkshopBuilder", FRIEND, original);
            BlueprintSharing.decline(FRIEND, BlueprintSharing.list(FRIEND).get(0).id);
            check(BlueprintSharing.list(FRIEND).isEmpty() && BlueprintLibrary.list(FRIEND).isEmpty(),
                "decline created a copy");
            BlueprintSharing.send(OWNER, "WorkshopBuilder", FRIEND, original);
        } catch (Exception e) {
            throw new IllegalStateException(e);
        }
    }

    public static void sharingRestart() {
        try {
            BlueprintSharing.Offer pending = BlueprintSharing.list(FRIEND).get(0);
            Blueprint copy = BlueprintSharing.accept(FRIEND, pending.id);
            check(copy.cells() == 3 && BlueprintSharing.count(FRIEND) == 0 && BlueprintLibrary.contains(FRIEND, copy.id),
                "the pending offer or accepted copy did not survive restart");
        } catch (Exception e) {
            throw new IllegalStateException(e);
        }
    }

    public void rotation() {
        try {
            BuildPos source = new BuildPos(144,86,91);
            world.setBlock(144,86,92,Blocks.stone,0,2);
            world.setBlock(145,86,91,Blocks.log,5,2);
            world.setBlock(147,86,92,Blocks.stone_brick_stairs,4,2);
            Blueprint original = BlueprintGeometry.capture(world,source,new BuildPos(147,86,92),"Turn Test");
            Blueprint right = BlueprintRotation.turn(original, 1), left = BlueprintRotation.turn(original, -1);
            check(right.width == 2 && right.depth == 4 && right.materials().equals(original.materials())
                && BlueprintRotation.turn(original,4) == original, "rotation changed count or bounding dimensions");
            check(Blueprint.load(left.save()).cells() == original.cells(), "rotated layout did not serialize");
            player.capabilities.isCreativeMode = true;
            BlueprintPlacement.place(player,stick,right,new BuildPos(158,86,98),1);
            BlueprintPlacement.place(player,stick,left,new BuildPos(163,86,98),1);
            check(world.getBlock(158,86,98) == Blocks.stone
                && world.getBlock(159,86,99) == Blocks.log && world.getBlockMetadata(159,86,99) == 9
                && world.getBlock(158,86,101) == Blocks.stone_brick_stairs && world.getBlockMetadata(158,86,101) == 6,
                "right turn did not rotate the layout, log axis and stair facing");
            check(world.getBlock(164,86,101) == Blocks.stone
                && world.getBlock(163,86,100) == Blocks.log && world.getBlockMetadata(163,86,100) == 9
                && world.getBlock(164,86,98) == Blocks.stone_brick_stairs && world.getBlockMetadata(164,86,98) == 7,
                "left turn did not rotate the layout, log axis and stair facing");
            check(world.getBlockMetadata(145,86,91) == 5 && world.getBlockMetadata(147,86,92) == 4,
                "the source layout was edited");
        } catch (Exception e) {
            throw new IllegalStateException(e);
        } finally {
            player.capabilities.isCreativeMode = false;
        }
    }

    public static void seedGalleryOffer(UUID recipient) {
        try {
            Blueprint source = BlueprintLibrary.list(recipient).stream()
                .filter(saved -> saved.name.equals("Workshop")).findFirst().get();
            Blueprint gift = new Blueprint(UUID.randomUUID(), "Friend's Workshop", source.width, source.height,
                source.depth, source.palette, source.layout);
            BlueprintLibrary.add(FRIEND, gift);
            BlueprintSharing.send(FRIEND, "RailFriend", recipient, gift);
        } catch (Exception e) {
            throw new IllegalStateException(e);
        }
    }

    public static void checkGalleryOfferAccepted(UUID recipient) {
        try {
            Blueprint gift = BlueprintLibrary.list(recipient).stream()
                .filter(saved -> saved.name.equals("Friend's Workshop")).findFirst().get();
            check(gift.cells() == 3 && BlueprintSharing.count(recipient) == 0
                && !BlueprintLibrary.contains(FRIEND, gift.id), "the inbox did not save a separate blueprint");
        } catch (Exception e) {
            throw new IllegalStateException(e);
        }
    }

    static void check(boolean condition, String message) {
        if (!condition) throw new AssertionError(message);
    }

    public static final class CancelProtectedPlacement {
        @SubscribeEvent public void place(BlockEvent.PlaceEvent event) {
            if (event.x == 88 && event.y == 81 && event.z == 140) event.setCanceled(true);
        }
    }
}
