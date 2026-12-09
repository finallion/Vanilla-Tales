package com.lion.newtenants.story;

import com.lion.newtenants.site.Site;
import com.lion.newtenants.site.SiteRecord;
import com.lion.newtenants.tenant.Interior;
import net.minecraft.block.BlockState;
import net.minecraft.entity.decoration.AbstractDecorationEntity;
import net.minecraft.entity.passive.VillagerEntity;
import net.minecraft.registry.Registries;
import net.minecraft.server.world.ServerWorld;
import net.minecraft.state.property.Properties;
import net.minecraft.util.math.BlockBox;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.Box;
import net.minecraft.util.math.Direction;
import net.minecraft.village.VillagerProfession;
import org.jetbrains.annotations.Nullable;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;

final class JobBlocks {
    private static final int MAX_PER_ROOM = 2;

    private JobBlocks() {}

    static void place(Site site, SiteRecord record, List<BlockBox> rooms) {
        place(site, record, rooms, List.of());
    }

    /// Spare rooms take a job block only when all other rooms are full.
    static void place(Site site, SiteRecord record, List<BlockBox> rooms, List<BlockBox> spare) {
        ServerWorld world = site.world();
        BlockPos beds = bedCenter(record);
        Map<BlockBox, List<Inhabited.WallSpot>> spots = new HashMap<>();
        Map<BlockBox, Integer> counts = new HashMap<>();
        List<BlockPos> placed = new ArrayList<>();
        for (UUID uuid : record.tenants) {
            if (!(world.getEntity(uuid) instanceof VillagerEntity villager)) {
                continue;
            }

            BlockState job = workstation(villager.getVillagerData().profession().value()).orElse(null);

            if (job == null) {
                continue;
            }

            BlockPos from = beds != null ? beds : villager.getBlockPos();
            for (List<BlockBox> tier : List.of(rooms, spare)) {
                List<BlockBox> order = tier.stream()
                        .filter(room -> counts.getOrDefault(room, 0) < MAX_PER_ROOM)
                        .filter(room -> Interior.isLoaded(world, room.expand(1)))
                        .sorted(Comparator.comparingInt((BlockBox room) -> counts.getOrDefault(room, 0))
                                .thenComparing(room -> Inhabited.hasBed(record, room))
                                .thenComparingDouble(room -> room.getCenter().getSquaredDistance(from)))
                        .toList();
                BlockBox used = placeIn(site, record, order, job, spots, placed);

                if (used != null) {
                    counts.merge(used, 1, Integer::sum);
                    break;
                }
            }
        }
    }

    @Nullable
    private static BlockBox placeIn(
            Site site,
            SiteRecord record,
            List<BlockBox> order,
            BlockState job,
            Map<BlockBox, List<Inhabited.WallSpot>> spots,
            List<BlockPos> placed
    ) {
        ServerWorld world = site.world();
        for (BlockBox room : order) {
            Inhabited.WallSpot spot = spots.computeIfAbsent(room, box -> Inhabited.wallSpots(site, record, box))
                    .stream()
                    .filter(candidate -> isApart(candidate.pos(), placed) && isFree(world, candidate.pos()))
                    .findFirst()
                    .orElse(null);

            if (spot != null && Inhabited.setNearBeds(world, record, spot.pos(), facingAway(job, spot.wall()))) {
                placed.add(spot.pos());
                return room;
            }
        }
        return null;
    }

    private static boolean isFree(ServerWorld world, BlockPos pos) {
        return world.isAir(pos)
                && world.getEntitiesByClass(AbstractDecorationEntity.class, new Box(pos), entity -> true).isEmpty();
    }

    static Optional<BlockState> workstation(VillagerProfession profession) {
        return Registries.POINT_OF_INTEREST_TYPE.streamEntries()
                .filter(profession.heldWorkstation())
                .map(entry -> entry.value().blockStates())
                .filter(states -> !states.isEmpty())
                .map(states -> states.iterator().next().getBlock().getDefaultState())
                .findFirst();
    }

    private static BlockState facingAway(BlockState state, Direction wall) {
        return state.contains(Properties.HORIZONTAL_FACING)
                ? state.with(Properties.HORIZONTAL_FACING, wall.getOpposite())
                : state;
    }

    @Nullable
    private static BlockPos bedCenter(SiteRecord record) {
        if (record.beds.isEmpty()) {
            return null;
        }

        int x = 0;
        int y = 0;
        int z = 0;
        for (BlockPos head : record.beds) {
            x += head.getX();
            y += head.getY();
            z += head.getZ();
        }
        int count = record.beds.size();
        return new BlockPos(x / count, y / count, z / count);
    }

    private static boolean isApart(BlockPos pos, List<BlockPos> others) {
        return others.stream().noneMatch(other -> other.getY() == pos.getY()
                && Math.abs(other.getX() - pos.getX()) <= 1 && Math.abs(other.getZ() - pos.getZ()) <= 1);
    }
}
