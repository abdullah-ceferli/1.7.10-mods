package dev.industrialtechnology.test;

import com.mojang.authlib.GameProfile;
import dev.industrialtechnology.railway.EntityRollingStock;
import dev.industrialtechnology.railway.RailCoupling;
import dev.industrialtechnology.railway.RailwayRegistry;
import dev.industrialtechnology.railway.StockType;
import dev.industrialtechnology.railway.TileTrack;
import dev.industrialtechnology.railway.TrackWorld;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;
import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.init.Items;
import net.minecraft.inventory.Container;
import net.minecraft.inventory.InventoryCrafting;
import net.minecraft.item.ItemStack;
import net.minecraft.item.crafting.CraftingManager;
import net.minecraft.nbt.NBTTagCompound;
import net.minecraft.util.DamageSource;
import net.minecraft.util.IChatComponent;
import net.minecraft.world.WorldServer;
import net.minecraftforge.common.util.FakePlayer;

final class RailPickupChecks {
    private RailPickupChecks() {}

    static void verify(WorldServer world) {
        InventoryCrafting grid = new InventoryCrafting(new Container() {
            @Override public boolean canInteractWith(EntityPlayer player) { return true; }
        }, 2, 2);
        grid.setInventorySlotContents(1, new ItemStack(RailwayRegistry.coupler));
        grid.setInventorySlotContents(2, new ItemStack(Items.stick));
        ItemStack tool = CraftingManager.getInstance().findMatchingRecipe(grid, world);
        require(tool != null && tool.getItem() == RailwayRegistry.pickupTool, "pickup recipe is missing");

        List<String> reasons = new ArrayList<>();
        FakePlayer player = new FakePlayer(world, new GameProfile(UUID.randomUUID(), "RailPickupQA")) {
            @Override public void addChatMessage(IChatComponent message) {
                reasons.add(message.getUnformattedText());
            }
        };
        player.inventory.setInventorySlotContents(0, tool);
        DamageSource click = DamageSource.causePlayerDamage(player);
        TileTrack track = (TileTrack) world.getTileEntity(96, 70, 32);
        UUID owner = player.getUniqueID();
        EntityRollingStock engine = new EntityRollingStock(world, StockType.INDUSTRIAL,
                new TrackWorld.Cursor(track.id, 0, 8, 1), owner);
        EntityRollingStock freight = behind(engine, StockType.FREIGHT, owner);
        EntityRollingStock coach = behind(freight, StockType.PASSENGER, owner);
        try {
            require(world.spawnEntityInWorld(engine) && world.spawnEntityInWorld(freight)
                    && world.spawnEntityInWorld(coach), "could not place the pickup fixture");
            require(RailCoupling.connect(engine, freight, player).startsWith("Coupled"), "front coupling failed");
            require(RailCoupling.connect(freight, coach, player).startsWith("Coupled"), "rear coupling failed");
            engine.energy = 320005;
            freight.cargo.insert(21, new ItemStack(Items.iron_ingot, 19), 19, false);

            freight.speed = .1;
            require(!freight.attackEntityFrom(click, 1), "picked up a moving vehicle");
            freight.speed = 0;
            coach.owner = UUID.randomUUID();
            require(!freight.attackEntityFrom(click, 1), "detached a different owner's coach");
            require(engine.rear.equals(freight.getUniqueID()) && coach.front.equals(freight.getUniqueID()),
                    "failed pickup detached part of the train");
            coach.owner = owner;
            for (int i = 1; i < player.inventory.mainInventory.length; i++) {
                player.inventory.setInventorySlotContents(i, new ItemStack(Items.stick));
            }
            require(!freight.attackEntityFrom(click, 1) && !freight.isDead && freight.cargo.count(21) == 19,
                    "a full inventory lost the wagon");
            require(reasons.size() == 3 && reasons.get(0).contains("Stop")
                    && reasons.get(1).contains("permission") && reasons.get(2).contains("inventory slot"),
                    "pickup did not explain each blocked action");
            player.inventory.setInventorySlotContents(1, null);
            require(freight.attackEntityFrom(click, 1) && freight.isDead, "single click did not pack the wagon");
            require(engine.rear == null && coach.front == null && engine.brake == 1 && coach.brake == 1,
                    "the two remaining vehicles did not safely detach");
            ItemStack packed = player.inventory.getStackInSlot(1);
            require(packed != null && packed.getItem() == RailwayRegistry.fleetItem(freight.model().id),
                    "wrong wagon item");
            NBTTagCompound saved = packed.getTagCompound();
            require(!saved.hasKey("Rail") && !saved.hasKey("Front") && !saved.hasKey("Rear"),
                    "the item retained old track or links");
            EntityRollingStock restored = new EntityRollingStock(world);
            restored.restoreItem(packed);
            require(restored.cargo.count(21) == 19 && owner.equals(restored.owner), "pickup lost cargo or owner");
            player.inventory.setInventorySlotContents(2, null);
            require(engine.attackEntityFrom(click, 1) && engine.isDead, "one click did not collect the locomotive");
            require(player.inventory.getStackInSlot(2).getTagCompound().getInteger("RF") == 320005,
                    "pickup lost locomotive RF");
        } finally {
            engine.setDead();
            freight.setDead();
            coach.setDead();
        }
    }

    private static EntityRollingStock behind(EntityRollingStock head, StockType type, UUID owner) {
        TrackWorld.Cursor cursor = head.rail.copy();
        require(cursor.move(head.worldObj, -(head.length() + type.length) / 2 - .8), "too little connected track");
        return new EntityRollingStock(head.worldObj, type, cursor, owner);
    }

    private static void require(boolean condition, String detail) {
        if (!condition) throw new AssertionError(detail);
    }
}
