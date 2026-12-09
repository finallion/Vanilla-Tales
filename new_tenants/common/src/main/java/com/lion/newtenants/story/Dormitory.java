package com.lion.newtenants.story;

import com.lion.newtenants.site.Site;
import com.lion.newtenants.site.SiteRecord;
import com.lion.newtenants.tenant.Doorways;
import com.lion.newtenants.tenant.Interior;
import net.minecraft.block.BedBlock;
import net.minecraft.block.Block;
import net.minecraft.block.BlockState;
import net.minecraft.block.enums.BedPart;
import net.minecraft.entity.passive.VillagerEntity;
import net.minecraft.server.world.ServerWorld;
import net.minecraft.structure.StructurePiece;
import net.minecraft.structure.StructurePieceType;
import net.minecraft.util.math.BlockBox;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.Box;
import net.minecraft.util.math.Direction;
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

        List<StructurePiece> pieces = site.start().getChildren();
        List<Room> rooms = new ArrayList<>();
        for (int index = 0; index < pieces.size(); index++) {
            StructurePiece piece = pieces.get(index);
            BlockBox box = piece.getBoundingBox();

            if (excluded.test(piece) || !Interior.isLoaded(site.world(), box.expand(1))) {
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
            if (site.world().getEntity(uuid) instanceof VillagerEntity) {
                count++;
            }
        }
        return count;
    }

    private static List<Slot> slots(Site site, BlockBox box, boolean groundFloor) {
        List<Slot> slots = new ArrayList<>();
        int top = groundFloor ? box.getMinY() + 1 : box.getMaxY();
        for (int y = groundFloor ? box.getMinY() + 1 : box.getMinY(); y <= top; y++) {
            for (int x = box.getMinX(); x <= box.getMaxX(); x++) {
                for (int z = box.getMinZ(); z <= box.getMaxZ(); z++) {
                    BlockPos head = new BlockPos(x, y, z);

                    if (!Interior.isLoaded(site.world(), head) || !isAirOnFloor(site.world(), head)
                            || Doorways.isNearPassage(site.world(), head)) {
                        continue;
                    }

                    for (Direction facing : Direction.Type.HORIZONTAL) {
                        Slot slot = new Slot(head, facing);

                        if (box.contains(slot.foot()) && isFree(site, slot)) {
                            slots.add(slot);
                        }
                    }
                }
            }
        }
        return slots;
    }

    private static boolean isFree(Site site, Slot slot) {
        ServerWorld world = site.world();
        BlockPos head = slot.head();
        BlockPos foot = slot.foot();
        BlockPos wall = head.offset(slot.facing());

        if (!Interior.isLoaded(world, foot) || !Interior.isLoaded(world, wall) || !isAirOnFloor(world, foot)) {
            return false;
        }

        if (!isWall(world, wall, slot.facing()) || !isWall(world, wall.up(), slot.facing())
                || Doorways.isNearPassage(world, foot)) {
            return false;
        }

        return Interior.isInside(world, site.bounds(), head)
                && Interior.isInside(world, site.bounds(), foot)
                && Interior.isWalkable(world, foot.offset(slot.facing().getOpposite()))
                && world.getOtherEntities(null, new Box(head)).isEmpty()
                && world.getOtherEntities(null, new Box(foot)).isEmpty();
    }

    private static boolean isAirOnFloor(ServerWorld world, BlockPos pos) {
        BlockPos below = pos.down();
        return world.getBlockState(pos).isAir()
                && world.getBlockState(below).isSideSolidFullSquare(world, below, Direction.UP);
    }

    private static boolean isWall(ServerWorld world, BlockPos wall, Direction facing) {
        return world.getBlockState(wall).isSideSolidFullSquare(world, wall, facing.getOpposite());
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

    private static void place(ServerWorld world, SiteRecord record, Block bed, Slot slot) {
        if (!world.getBlockState(slot.head()).isAir() || !world.getBlockState(slot.foot()).isAir()) {
            return;
        }

        BlockState foot = bed.getDefaultState()
                .with(BedBlock.FACING, slot.facing())
                .with(BedBlock.PART, BedPart.FOOT);
        record.changes.set(world, slot.foot(), foot);
        record.changes.set(world, slot.head(), foot.with(BedBlock.PART, BedPart.HEAD));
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
            return head.offset(facing.getOpposite());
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
