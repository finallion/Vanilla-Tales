package com.lion.newtenants.story;

import com.lion.newtenants.site.Site;
import com.lion.newtenants.site.SiteRecord;
import com.lion.newtenants.tenant.Doorways;
import com.lion.newtenants.tenant.Interior;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.npc.villager.Villager;
import net.minecraft.world.level.block.BedBlock;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.BedPart;
import net.minecraft.world.level.levelgen.structure.BoundingBox;
import net.minecraft.world.level.levelgen.structure.StructurePiece;
import net.minecraft.world.level.levelgen.structure.pieces.StructurePieceType;
import net.minecraft.world.phys.AABB;
import org.jetbrains.annotations.Nullable;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Set;
import java.util.UUID;
import java.util.function.Predicate;

final class Dormitory {
    private Dormitory() {}

    static void furnish(
            Site site,
            SiteRecord record,
            Block bed,
            @Nullable StructurePieceType fitting,
            Set<StructurePieceType> excluded
    ) {
        furnish(site, record, (piece, number) -> bed, fitting, piece -> excluded.contains(piece.getType()), false);
    }

    static void furnish(
            Site site,
            SiteRecord record,
            BedColor color,
            @Nullable StructurePieceType fitting,
            Predicate<StructurePiece> excluded,
            boolean groundFloor
    ) {
        int wanted = countVillagers(site, record);

        if (wanted <= 0) {
            return;
        }

        List<StructurePiece> pieces = site.start().getPieces();
        List<Room> rooms = new ArrayList<>();
        for (int index = 0; index < pieces.size(); index++) {
            StructurePiece piece = pieces.get(index);
            BoundingBox box = piece.getBoundingBox();

            if (excluded.test(piece) || !Interior.isLoaded(site.world(), box.inflatedBy(1))) {
                continue;
            }

            List<Slot> slots = slots(site, box, groundFloor);
            int capacity = choose(slots, List.of(), Integer.MAX_VALUE).size();

            if (capacity > 0) {
                rooms.add(new Room(index, piece.getType(), slots, capacity));
            }
        }
        rooms.sort(Comparator.comparingInt(Room::capacity).reversed());

        Room fittingRoom = rooms.stream()
                .filter(room -> room.type() == fitting && room.capacity() >= wanted)
                .findFirst()
                .orElse(null);
        List<Room> order = fittingRoom != null ? List.of(fittingRoom) : rooms;
        List<Slot> chosen = new ArrayList<>();
        for (Room room : order) {
            if (chosen.size() >= wanted) {
                break;
            }

            List<Slot> picked = choose(room.slots(), chosen, wanted - chosen.size());
            for (int number = 0; number < picked.size(); number++) {
                place(site.world(), record, color.bed(room.index(), number), picked.get(number));
            }
            chosen.addAll(picked);
        }
    }

    private static int countVillagers(Site site, SiteRecord record) {
        int count = 0;
        for (UUID uuid : record.tenants) {
            if (site.world().getEntity(uuid) instanceof Villager) {
                count++;
            }
        }
        return count;
    }

    private static List<Slot> slots(Site site, BoundingBox box, boolean groundFloor) {
        List<Slot> slots = new ArrayList<>();
        int top = groundFloor ? box.minY() + 1 : box.maxY();
        for (int y = groundFloor ? box.minY() + 1 : box.minY(); y <= top; y++) {
            for (int x = box.minX(); x <= box.maxX(); x++) {
                for (int z = box.minZ(); z <= box.maxZ(); z++) {
                    BlockPos head = new BlockPos(x, y, z);

                    if (!Interior.isLoaded(site.world(), head) || !isAirOnFloor(site.world(), head)
                            || Doorways.isNearPassage(site.world(), head)) {
                        continue;
                    }

                    for (Direction facing : Direction.Plane.HORIZONTAL) {
                        Slot slot = new Slot(head, facing);

                        if (box.isInside(slot.foot()) && isFree(site, slot)) {
                            slots.add(slot);
                        }
                    }
                }
            }
        }
        return slots;
    }

    private static boolean isFree(Site site, Slot slot) {
        ServerLevel world = site.world();
        BlockPos head = slot.head();
        BlockPos foot = slot.foot();
        BlockPos wall = head.relative(slot.facing());

        if (!Interior.isLoaded(world, foot) || !Interior.isLoaded(world, wall) || !isAirOnFloor(world, foot)) {
            return false;
        }

        if (!isWall(world, wall, slot.facing()) || !isWall(world, wall.above(), slot.facing())
                || Doorways.isNearPassage(world, foot)) {
            return false;
        }

        return Interior.isInside(world, site.bounds(), head)
                && Interior.isInside(world, site.bounds(), foot)
                && Interior.isWalkable(world, foot.relative(slot.facing().getOpposite()))
                && world.getEntities(null, new AABB(head)).isEmpty()
                && world.getEntities(null, new AABB(foot)).isEmpty();
    }

    private static boolean isAirOnFloor(ServerLevel world, BlockPos pos) {
        BlockPos below = pos.below();
        return world.getBlockState(pos).isAir()
                && world.getBlockState(below).isFaceSturdy(world, below, Direction.UP);
    }

    private static boolean isWall(ServerLevel world, BlockPos wall, Direction facing) {
        return world.getBlockState(wall).isFaceSturdy(world, wall, facing.getOpposite());
    }

    private static List<Slot> choose(List<Slot> slots, List<Slot> taken, int limit) {
        List<Slot> picked = new ArrayList<>();
        for (Slot slot : slots) {
            if (picked.size() >= limit) {
                break;
            }

            if (isApart(slot, taken) && isApart(slot, picked)) {
                picked.add(slot);
            }
        }
        return picked;
    }

    private static boolean isApart(Slot slot, List<Slot> others) {
        return others.stream().noneMatch(other -> other.touches(slot));
    }

    private static void place(ServerLevel world, SiteRecord record, Block bed, Slot slot) {
        if (!world.getBlockState(slot.head()).isAir() || !world.getBlockState(slot.foot()).isAir()) {
            return;
        }

        BlockState foot = bed.defaultBlockState()
                .setValue(BedBlock.FACING, slot.facing())
                .setValue(BedBlock.PART, BedPart.FOOT);
        record.changes.set(world, slot.foot(), foot);
        record.changes.set(world, slot.head(), foot.setValue(BedBlock.PART, BedPart.HEAD));
        record.beds.add(slot.head());
    }

    @FunctionalInterface
    interface BedColor {
        Block bed(int piece, int number);
    }

    private record Room(int index, StructurePieceType type, List<Slot> slots, int capacity) {}

    /// The facing points from the foot to the head, as Vanilla stores it.
    private record Slot(BlockPos head, Direction facing) {
        BlockPos foot() {
            return head.relative(facing.getOpposite());
        }

        boolean touches(Slot other) {
            return isNear(head, other.head) || isNear(head, other.foot()) || isNear(foot(), other.head)
                    || isNear(foot(), other.foot());
        }

        private static boolean isNear(BlockPos a, BlockPos b) {
            return a.getY() == b.getY() && Math.abs(a.getX() - b.getX()) <= 1 && Math.abs(a.getZ() - b.getZ()) <= 1;
        }
    }
}
