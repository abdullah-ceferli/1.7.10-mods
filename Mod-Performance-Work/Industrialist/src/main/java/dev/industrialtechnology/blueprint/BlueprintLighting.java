package dev.industrialtechnology.blueprint;

import dev.industrialtechnology.builder.BuildPos;
import java.util.HashMap;
import java.util.IdentityHashMap;
import java.util.Iterator;
import java.util.Map;
import net.minecraft.world.World;
import net.minecraftforge.common.util.BlockSnapshot;

/** Defers native spotlight callbacks while the lamp is part of an uncommitted blueprint. */
public final class BlueprintLighting {
    static final String SPOTLIGHT_BEAM = "hbm:tile.spotlight_beam";

    private static final ThreadLocal<Map<Object, Map<BuildPos, BlueprintLighting>>> STAGED = new ThreadLocal<>();
    private final World world;

    BlueprintLighting(World world) {
        this.world = world;
    }

    public static boolean isStaged(Object world, int x, int y, int z) {
        Map<Object, Map<BuildPos, BlueprintLighting>> worlds = STAGED.get();
        if (worlds == null) return false;
        Map<BuildPos, BlueprintLighting> lights = worlds.get(world);
        return lights != null && lights.containsKey(new BuildPos(x, y, z));
    }

    void stage(BuildPos pos) {
        Map<Object, Map<BuildPos, BlueprintLighting>> worlds = STAGED.get();
        if (worlds == null) {
            worlds = new IdentityHashMap<>();
            STAGED.set(worlds);
        }
        BlueprintLighting previous = worlds.computeIfAbsent(world, key -> new HashMap<>()).putIfAbsent(pos, this);
        if (previous != null && previous != this) {
            throw new IllegalArgumentException("Another blueprint is placing a spotlight at this position.");
        }
    }

    void publish(BlockSnapshot snapshot) {
        if (release(snapshot)) world.getBlock(snapshot.x, snapshot.y, snapshot.z)
                .onBlockAdded(world, snapshot.x, snapshot.y, snapshot.z);
    }

    boolean release(BlockSnapshot snapshot) {
        Map<Object, Map<BuildPos, BlueprintLighting>> worlds = STAGED.get();
        if (worlds == null) return false;
        Map<BuildPos, BlueprintLighting> lights = worlds.get(world);
        if (lights == null) return false;
        boolean removed = lights.remove(new BuildPos(snapshot.x, snapshot.y, snapshot.z), this);
        removeEmpty(worlds, lights);
        return removed;
    }

    void clear() {
        Map<Object, Map<BuildPos, BlueprintLighting>> worlds = STAGED.get();
        if (worlds == null) return;
        Map<BuildPos, BlueprintLighting> lights = worlds.get(world);
        if (lights == null) return;
        Iterator<BlueprintLighting> owners = lights.values().iterator();
        while (owners.hasNext()) {
            if (owners.next() == this) owners.remove();
        }
        removeEmpty(worlds, lights);
    }

    private void removeEmpty(Map<Object, Map<BuildPos, BlueprintLighting>> worlds,
                             Map<BuildPos, BlueprintLighting> lights) {
        if (lights.isEmpty()) worlds.remove(world);
        if (worlds.isEmpty()) STAGED.remove();
    }
}
