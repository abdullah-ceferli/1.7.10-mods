package dev.industrialtechnology.railway;

import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.IdentityHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import net.minecraft.tileentity.TileEntity;
import net.minecraft.world.World;
import net.minecraftforge.common.util.ForgeDirection;

public final class RailPower {
    public static final int REACH = 5;
    private static final Map<World, Map<UUID, List<TileRailFeeder>>> feeders = new IdentityHashMap<>();

    static void invalidate(World world) {
        feeders.remove(world);
    }

    static void clear() {
        feeders.clear();
    }

    public static void charge(EntityRollingStock train) {
        if (train.worldObj.isRemote || !train.stock.electric() || train.handCar()
                || train.rail == null || train.energy >= train.capacity()) return;
        TileTrack segment = TrackWorld.get(train.worldObj, train.rail.track);
        if (segment == null) return;
        Map<UUID, List<TileRailFeeder>> cache = feeders.computeIfAbsent(train.worldObj, key -> new HashMap<>());
        for (TileRailFeeder feeder : cache.computeIfAbsent(segment.id, key -> findFeeders(segment))) {
            feeder.charge(train);
            if (train.energy >= train.capacity()) break;
        }
    }

    private static List<TileRailFeeder> findFeeders(TileTrack segment) {
        World world = segment.getWorldObj();
        Set<UUID> visited = new HashSet<>();
        Set<TileRailFeeder> found = new HashSet<>();
        List<TileRailFeeder> result = new ArrayList<>();
        ArrayDeque<TileTrack> frontier = new ArrayDeque<>();
        frontier.add(segment);
        visited.add(segment.id);
        for (int depth = 0; depth <= REACH && !frontier.isEmpty(); depth++) {
            for (int count = frontier.size(); count > 0; count--) {
                TileTrack track = frontier.remove();
                for (ForgeDirection direction : ForgeDirection.VALID_DIRECTIONS) {
                    int x = track.xCoord + direction.offsetX;
                    int y = track.yCoord + direction.offsetY;
                    int z = track.zCoord + direction.offsetZ;
                    if (y < 0 || y >= world.getHeight() || !world.getChunkProvider().chunkExists(x >> 4, z >> 4)) continue;
                    TileEntity tile = world.getTileEntity(x, y, z);
                    if (tile instanceof TileRailFeeder && !tile.isInvalid() && found.add((TileRailFeeder) tile)) {
                        result.add((TileRailFeeder) tile);
                    }
                }
                if (depth < REACH) {
                    for (TileTrack neighbor : TrackWorld.joined(track)) {
                        if (visited.add(neighbor.id)) frontier.add(neighbor);
                    }
                }
            }
        }
        return result;
    }

    private RailPower() {}
}
