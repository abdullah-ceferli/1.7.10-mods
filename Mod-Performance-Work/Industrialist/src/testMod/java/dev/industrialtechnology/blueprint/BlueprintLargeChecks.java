package dev.industrialtechnology.blueprint;

import cpw.mods.fml.common.Loader;
import dev.industrialtechnology.builder.BuildPos;
import dev.industrialtechnology.core.IndustrialTechnology;
import java.util.function.Consumer;
import net.minecraft.init.Blocks;
import net.minecraft.item.ItemStack;
import net.minecraft.world.ChunkCoordIntPair;
import net.minecraft.world.WorldServer;
import net.minecraftforge.common.ForgeChunkManager;

public final class BlueprintLargeChecks {
    private static final BuildPos SOURCE = new BuildPos(210, 73, 110);
    private static final BuildPos SMALL = new BuildPos(315, 77, 110);
    private static final BuildPos ABORTED = new BuildPos(315, 79, 110);
    private static final BuildPos LARGE = new BuildPos(385, 78, 110);
    private final WorldServer world;
    private final BlueprintNativeChecks fixture;
    private final Blueprint small, large;
    private final Blueprint.Material stone;
    private final Consumer<String> report;
    private final long captureMicroseconds;
    private final ForgeChunkManager.Ticket loadedDestination;
    private BlueprintPlacement build;
    private int stage, ticks;
    private long peak;
    private boolean usingME;

    public BlueprintLargeChecks(WorldServer world, Consumer<String> report) {
        this.world = world;
        this.report = report;
        this.fixture = new BlueprintNativeChecks(world);
        loadedDestination = ForgeChunkManager.requestTicket(IndustrialTechnology.instance, world, ForgeChunkManager.Type.NORMAL);
        BlueprintNativeChecks.check(loadedDestination != null, "no chunk ticket for the unattended fixture");
        for (int cx = LARGE.x >> 4; cx <= (LARGE.x + 59) >> 4; cx++) {
            for (int cz = LARGE.z >> 4; cz <= (LARGE.z + 24) >> 4; cz++) {
                ForgeChunkManager.forceChunk(loadedDestination, new ChunkCoordIntPair(cx, cz));
            }
        }
        for (int x = 210; x < 270; x++) {
            for (int z = 110; z < 135; z++) {
                world.setBlock(x, 73, z, Blocks.stone, 0, 2);
                world.setBlock(x, 74, z, Blocks.stone, 0, 2);
            }
        }
        small = BlueprintGeometry.capture(world, SOURCE, new BuildPos(249, 73, 134), "1,000-block floor");
        long started = System.nanoTime();
        large = BlueprintGeometry.capture(world, SOURCE, new BuildPos(269, 74, 134), "3,000-block platform");
        captureMicroseconds = (System.nanoTime() - started) / 1000;
        BlueprintNativeChecks.check(small.cells() == 1000 && large.cells() == 3000
            && Blueprint.load(large.save()).cells() == 3000
            && BlueprintService.rendering(large, 4096).getIntArray("Points").length == 6000, "large blueprint lost blocks");
        stone = small.state(0).material;
        supplyCarried(999);
        start(small, SMALL);
    }

    public void tick() {
        if (build == null) return;
        long started = System.nanoTime();
        build.tick();
        peak = Math.max(peak, System.nanoTime() - started);
        ticks++;
        BlueprintNativeChecks.check(!world.captureBlockSnapshots && !world.restoringBlockSnapshots, "snapshot mode leaked across ticks");
        if (stage == 2 && !world.isAirBlock(ABORTED.x, ABORTED.y, ABORTED.z)) {
            build.stop();
            BlueprintNativeChecks.check(build.failure() != null && count(small, ABORTED) == 0 && carried() == 1000,
                "interrupted paste left blocks or lost materials");
            usingME = Loader.isModLoaded("appliedenergistics2");
            fixture.player.capabilities.isCreativeMode = !usingME;
            supplyCarried(1000);
            if (usingME) BlueprintMEChecks.supplyLarge(world, fixture, 2000);
            stage++;
            start(large, LARGE);
            return;
        }
        if (!build.done()) return;
        if (stage == 0) {
            BlueprintNativeChecks.check(build.failure() != null && count(small, SMALL) == 0 && carried() == 999,
                "a 1,000-block Survival paste started with only 999 blocks");
            supplyCarried(1000);
            stage++;
            start(small, SMALL);
        } else if (stage == 1) {
            checkComplete(small, SMALL);
            BlueprintNativeChecks.check(carried() == 0, "1,000-block Survival paste consumed the wrong number");
            supplyCarried(1000);
            stage++;
            start(small, ABORTED);
        } else if (stage == 3) {
            checkComplete(large, LARGE);
            if (usingME) {
                BlueprintNativeChecks.check(carried() == 0
                    && new BlueprintMaterials(fixture.player, fixture.stick).inME(stone, 1) == 0,
                    "3,000-block Survival paste did not debit both material sources");
            } else {
                BlueprintNativeChecks.check(carried() == 1000, "large Creative build spent materials");
            }
            report.accept("INFO: 3,000-block capture took " + captureMicroseconds + " us");
            ForgeChunkManager.releaseTicket(loadedDestination);
            build = null;
        } else {
            throw new AssertionError("Interrupted-paste fixture never placed its first block");
        }
    }

    public void verifyFinished() {
        BlueprintNativeChecks.check(finished(), "large builds did not finish across actual server ticks, stage " + stage);
    }

    public boolean finished() { return stage == 3 && build == null; }

    private void checkComplete(Blueprint blueprint, BuildPos target) {
        BlueprintNativeChecks.check(build.failure() == null, "large paste failed: " + build.failure());
        BlueprintNativeChecks.check(ticks >= (blueprint.cells() * 4 + BlueprintPlacement.MAX_WORK_PER_TICK - 1)
            / BlueprintPlacement.MAX_WORK_PER_TICK && count(blueprint, target) == blueprint.cells(),
            "paste exceeded its per-tick operation budget or missed blocks");
        report.accept("INFO: " + blueprint.cells() + "-block placement took " + ticks
            + " server ticks; longest blueprint slice " + peak / 1000 + " us");
    }

    private int count(Blueprint blueprint, BuildPos target) {
        int actual = 0;
        for (int i = 0; i < blueprint.cells(); i++) {
            BuildPos pos = blueprint.position(i, target);
            if (world.getBlock(pos.x, pos.y, pos.z) == Blocks.stone) actual++;
        }
        return actual;
    }

    private int carried() { return new BlueprintMaterials(fixture.player, fixture.stick).carried(stone); }

    private void supplyCarried(int amount) {
        for (int i = 1; i < fixture.player.inventory.mainInventory.length; i++) {
            int count = Math.min(amount, 64);
            fixture.player.inventory.mainInventory[i] = count > 0 ? new ItemStack(Blocks.stone, count) : null;
            amount -= count;
        }
    }

    private void start(Blueprint blueprint, BuildPos target) {
        build = new BlueprintPlacement(fixture.player, fixture.stick, blueprint, target, 1);
        ticks = 0;
        peak = 0;
    }
}
