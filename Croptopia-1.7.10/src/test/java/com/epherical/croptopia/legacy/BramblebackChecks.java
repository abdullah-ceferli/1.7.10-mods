package com.epherical.croptopia.legacy;

import java.util.ArrayList;
import java.util.List;
import net.minecraft.entity.Entity;
import net.minecraft.entity.EntityList;
import net.minecraft.entity.EnumCreatureType;
import net.minecraft.entity.SharedMonsterAttributes;
import net.minecraft.entity.item.EntityItem;
import net.minecraft.entity.passive.EntityCow;
import net.minecraft.init.Blocks;
import net.minecraft.item.ItemStack;
import net.minecraft.server.MinecraftServer;
import net.minecraft.util.AxisAlignedBB;
import net.minecraft.util.DamageSource;
import net.minecraft.world.EnumDifficulty;
import net.minecraft.world.WorldServer;
import net.minecraft.world.biome.BiomeGenBase;

final class BramblebackChecks {
    private static final String ENTITY_ID = "croptopia.brambleback";
    private static final String SAVED_NAME = "Brambleback Save Check";

    static List<String> initial(WorldServer world) {
        List<String> results = new ArrayList<String>();
        Entity entity = EntityList.createEntityByName(ENTITY_ID, world);
        Checks.check(entity instanceof EntityBrambleback, "Brambleback summon ID is missing");
        verifySpawnLists();
        EnumDifficulty difficulty = world.difficultySetting;
        world.difficultySetting = EnumDifficulty.NORMAL;
        try {
            EntityBrambleback beast = (EntityBrambleback) entity;
            world.setBlock(52, 79, 38, Blocks.grass);
            beast.setPosition(52.5D, 80.0D, 38.5D);
            Checks.check(!beast.getCanSpawnHere(), "Brambleback accepts natural spawning");
            summonForReload(world);
            results.add("Brambleback spawns through vanilla /summon and is absent from all biome spawn lists");
            EntityCow target = new EntityCow(world);
            beast.setPosition(50.0D, 80.0D, 28.0D);
            target.setPosition(52.0D, 80.0D, 28.0D);
            target.getEntityAttribute(SharedMonsterAttributes.maxHealth).setBaseValue(30.0D);
            target.setHealth(30.0F);
            Checks.check(beast.getMaxHealth() == 100.0F && beast.getHealth() == 100.0F, "Brambleback health");
            Checks.check(beast.attackEntityAsMob(target) && target.getHealth() == 18.0F && target.motionX > 0.8D,
                    "Brambleback melee damage or knockback");
            results.add("Native melee deals 12 damage and pushes its target, and the mob starts at 100 health");
            verifyDrop(world, false, 25);
            verifyDrop(world, true, 20);
            results.add("Native death drops 2–3 Raw Ravager Meat or Cooked Ravager Meat when burning");
        } finally {
            world.difficultySetting = difficulty;
        }
        return results;
    }

    private static void verifySpawnLists() {
        for (BiomeGenBase biome : BiomeGenBase.getBiomeGenArray()) {
            if (biome == null) continue;
            for (EnumCreatureType type : EnumCreatureType.values()) {
                for (Object value : biome.getSpawnableList(type)) {
                    BiomeGenBase.SpawnListEntry entry = (BiomeGenBase.SpawnListEntry) value;
                    Checks.check(entry.entityClass != EntityBrambleback.class,
                            "Brambleback is still in the " + type + " spawn list for " + biome.biomeName);
                }
            }
        }
    }

    private static void summonForReload(WorldServer world) {
        MinecraftServer server = MinecraftServer.getServer();
        Checks.check(server.getCommandManager().executeCommand(server, "summon " + ENTITY_ID + " 52 80 38") == 1,
                "Vanilla summon rejected the Brambleback command");
        List<?> entities = world.getEntitiesWithinAABB(EntityBrambleback.class, fixture());
        Checks.check(entities.size() == 1, "Vanilla summon did not create one Brambleback");
        EntityBrambleback saved = (EntityBrambleback) entities.get(0);
        saved.setCustomNameTag(SAVED_NAME);
        saved.setHealth(77.0F);
    }

    private static void verifyDrop(WorldServer world, boolean burning, int z) {
        EntityBrambleback beast = new EntityBrambleback(world);
        beast.setPosition(52.5D, 80.0D, z + 0.5D);
        Checks.check(world.spawnEntityInWorld(beast), "Could not spawn the loot fixture");
        if (burning) beast.setFire(5);
        Checks.check(beast.attackEntityFrom(DamageSource.generic, 200.0F), "Brambleback resisted lethal damage");
        ItemStack expected = Port.CONTENT.stack(burning ? "cooked_ravager_meat" : "raw_ravager_meat");
        int count = 0;
        for (Object nearby : world.getEntitiesWithinAABB(EntityItem.class,
                AxisAlignedBB.getBoundingBox(51, 79, z - 1, 54, 83, z + 2))) {
            ItemStack stack = ((EntityItem) nearby).getEntityItem();
            if (stack.isItemEqual(expected)) count += stack.stackSize;
        }
        Checks.check(count >= 2 && count <= 3, "Wrong Brambleback loot count for burning=" + burning + ": " + count);
    }

    static String reload(WorldServer world) {
        verifySpawnLists();
        world.getChunkFromBlockCoords(48, 32);
        for (Object nearby : world.getEntitiesWithinAABB(EntityBrambleback.class, fixture())) {
            EntityBrambleback beast = (EntityBrambleback) nearby;
            if (SAVED_NAME.equals(beast.getCustomNameTag())) {
                Checks.check(beast.getHealth() == 77.0F && ENTITY_ID.equals(EntityList.getEntityString(beast)),
                        "Saved Brambleback lost its identity or health");
                return "A fresh server reload preserves the Brambleback's identity, custom name and health";
            }
        }
        throw new AssertionError("Saved Brambleback was lost");
    }

    private static AxisAlignedBB fixture() {
        return AxisAlignedBB.getBoundingBox(42, 75, 26, 70, 95, 54);
    }
}
