package com.lion.newtenants.story;

import com.lion.newtenants.site.Site;
import com.lion.newtenants.site.SiteRecord;
import com.lion.newtenants.tenant.Interior;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.decoration.HangingEntity;
import net.minecraft.world.entity.npc.villager.Villager;
import net.minecraft.world.entity.npc.villager.VillagerProfession;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.level.levelgen.structure.BoundingBox;
import net.minecraft.world.phys.AABB;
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

    static void place(Site site, SiteRecord record, List<BoundingBox> rooms) {
        place(site, record, rooms, List.of());
    }

    /// Spare rooms take a job block only when all other rooms are full.
    static void place(Site site, SiteRecord record, List<BoundingBox> rooms, List<BoundingBox> spare) {
        ServerLevel world = site.world();
        BlockPos beds = bedCenter(record);
        Map<BoundingBox, List<Inhabited.WallSpot>> spots = new HashMap<>();
        Map<BoundingBox, Integer> counts = new HashMap<>();
        List<BlockPos> placed = new ArrayList<>();
        for (UUID uuid : record.tenants) {
            if (!(world.getEntity(uuid) instanceof Villager villager)) {
                continue;
            }

            BlockState job = workstation(villager.getVillagerData().profession().value()).orElse(null);

            if (job == null) {
                continue;
            }

            BlockPos from = beds != null ? beds : villager.blockPosition();
            for (List<BoundingBox> tier : List.of(rooms, spare)) {
                List<BoundingBox> order = tier.stream()
                        .filter(room -> counts.getOrDefault(room, 0) < MAX_PER_ROOM)
                        .filter(room -> Interior.isLoaded(world, room.inflatedBy(1)))
                        .sorted(Comparator.comparingInt((BoundingBox room) -> counts.getOrDefault(room, 0))
                                .thenComparing(room -> Inhabited.hasBed(record, room))
                                .thenComparingDouble(room -> room.getCenter().distSqr(from)))
                        .toList();
                BoundingBox used = placeIn(site, record, order, job, spots, placed);

                if (used != null) {
                    counts.merge(used, 1, Integer::sum);
                    break;
                }
            }
        }
    }

    @Nullable
    private static BoundingBox placeIn(
            Site site,
            SiteRecord record,
            List<BoundingBox> order,
            BlockState job,
            Map<BoundingBox, List<Inhabited.WallSpot>> spots,
            List<BlockPos> placed
    ) {
        ServerLevel world = site.world();
        for (BoundingBox room : order) {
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

    private static boolean isFree(ServerLevel world, BlockPos pos) {
        return world.isEmptyBlock(pos)
                && world.getEntitiesOfClass(HangingEntity.class, new AABB(pos), entity -> true).isEmpty();
    }

    static Optional<BlockState> workstation(VillagerProfession profession) {
        return BuiltInRegistries.POINT_OF_INTEREST_TYPE.listElements()
                .filter(profession.heldJobSite())
                .map(entry -> entry.value().matchingStates())
                .filter(states -> !states.isEmpty())
                .map(states -> states.iterator().next().getBlock().defaultBlockState())
                .findFirst();
    }

    private static BlockState facingAway(BlockState state, Direction wall) {
        return state.hasProperty(BlockStateProperties.HORIZONTAL_FACING)
                ? state.setValue(BlockStateProperties.HORIZONTAL_FACING, wall.getOpposite())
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
