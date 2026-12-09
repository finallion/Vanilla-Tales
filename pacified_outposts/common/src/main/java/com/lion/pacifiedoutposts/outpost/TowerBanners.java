package com.lion.pacifiedoutposts.outpost;

import com.lion.pacifiedoutposts.mixin.ListPoolElementAccessor;
import com.lion.pacifiedoutposts.mixin.SinglePoolElementAccessor;
import net.minecraft.block.BannerBlock;
import net.minecraft.block.Block;
import net.minecraft.block.BlockState;
import net.minecraft.block.Blocks;
import net.minecraft.block.WallBannerBlock;
import net.minecraft.block.entity.BannerBlockEntity;
import net.minecraft.block.entity.BlockEntity;
import net.minecraft.item.ItemStack;
import net.minecraft.component.DataComponentTypes;
import net.minecraft.component.type.BannerPatternsComponent;
import net.minecraft.registry.RegistryKeys;
import net.minecraft.server.world.ServerWorld;
import net.minecraft.structure.PoolStructurePiece;
import net.minecraft.structure.StructurePlacementData;
import net.minecraft.structure.StructureTemplate;
import net.minecraft.structure.pool.ListPoolElement;
import net.minecraft.structure.pool.SinglePoolElement;
import net.minecraft.structure.pool.StructurePoolElement;
import net.minecraft.util.DyeColor;
import net.minecraft.util.math.BlockBox;
import net.minecraft.util.math.BlockPos;
import net.minecraft.village.raid.Raid;
import org.jetbrains.annotations.Nullable;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.function.Function;

public final class TowerBanners {
    private static final int FALLBACK_TOP_FLOOR_HEIGHT = 6;

    private TowerBanners() {}

    public record Status(boolean ominousInTower, @Nullable BlockPos playerBanner) {
        public boolean claimable() {
            return !ominousInTower && playerBanner != null;
        }
    }

    /// A list element places all its templates in order, so a later template wins at a shared spot.
    public static List<StructureTemplate.StructureBlockInfo> illagerSpots(ServerWorld world, Outpost outpost) {
        if (!(outpost.towerPiece() instanceof PoolStructurePiece pool)) {
            return List.of();
        }

        StructurePlacementData placement = new StructurePlacementData().setRotation(pool.getRotation());
        Map<BlockPos, StructureTemplate.StructureBlockInfo> spots = new LinkedHashMap<>();
        for (SinglePoolElement single : singleElements(pool.getPoolElement())) {
            StructureTemplate template = ((SinglePoolElementAccessor) single).pacifiedoutposts$getLocation()
                    .map(world.getStructureTemplateManager()::getTemplateOrBlank, Function.identity());
            for (Block banner : List.of(Blocks.WHITE_WALL_BANNER, Blocks.WHITE_BANNER)) {
                for (StructureTemplate.StructureBlockInfo info : template.getInfosForBlock(pool.getPos(), placement, banner)) {
                    spots.put(info.pos(), info);
                }
            }
        }
        return new ArrayList<>(spots.values());
    }

    private static List<SinglePoolElement> singleElements(StructurePoolElement element) {
        List<SinglePoolElement> singles = new ArrayList<>();

        if (element instanceof SinglePoolElement single) {
            singles.add(single);
        } else if (element instanceof ListPoolElement list) {
            for (StructurePoolElement nested : ((ListPoolElementAccessor) list).pacifiedoutposts$getElements()) {
                singles.addAll(singleElements(nested));
            }
        }

        return singles;
    }

    public static int topFloorY(BlockBox tower, List<StructureTemplate.StructureBlockInfo> spots) {
        if (spots.isEmpty()) {
            return tower.getMaxY() - FALLBACK_TOP_FLOOR_HEIGHT + 1;
        }

        int lowest = Integer.MAX_VALUE;
        for (StructureTemplate.StructureBlockInfo spot : spots) {
            lowest = Math.min(lowest, spot.pos().getY());
        }
        return lowest;
    }

    public static int illagerBannersHanging(ServerWorld world, Outpost outpost) {
        BannerPatternsComponent ominous = ominousPatterns(world);
        int hanging = 0;
        for (StructureTemplate.StructureBlockInfo spot : illagerSpots(world, outpost)) {
            BlockPos pos = spot.pos();

            if (world.getChunkManager().getWorldChunk(pos.getX() >> 4, pos.getZ() >> 4) == null) {
                continue;
            }

            if (isBanner(world, pos) && isOminous(world, pos, ominous)) {
                hanging++;
            }
        }
        return hanging;
    }

    public static Status inspect(ServerWorld world, Outpost outpost) {
        BlockBox tower = outpost.tower();

        if (tower == null) {
            return new Status(false, null);
        }

        BannerPatternsComponent ominous = ominousPatterns(world);
        int topFloorY = topFloorY(tower, illagerSpots(world, outpost));
        boolean ominousInTower = false;
        BlockPos playerBanner = null;
        BlockPos.Mutable pos = new BlockPos.Mutable();
        for (int x = tower.getMinX(); x <= tower.getMaxX(); x++) {
            for (int z = tower.getMinZ(); z <= tower.getMaxZ(); z++) {
                if (world.getChunkManager().getWorldChunk(x >> 4, z >> 4) == null) {
                    continue;
                }

                for (int y = tower.getMinY(); y <= tower.getMaxY(); y++) {
                    pos.set(x, y, z);

                    if (!isBanner(world, pos)) {
                        continue;
                    }

                    if (isOminous(world, pos, ominous)) {
                        ominousInTower = true;
                    } else if (playerBanner == null && y >= topFloorY) {
                        playerBanner = pos.toImmutable();
                    }
                }
            }
        }
        return new Status(ominousInTower, playerBanner);
    }

    public static void rehang(ServerWorld world, Outpost outpost) {
        ItemStack ominous = Raid.getOminousBanner(world.getRegistryManager().getWrapperOrThrow(RegistryKeys.BANNER_PATTERN));
        for (StructureTemplate.StructureBlockInfo spot : illagerSpots(world, outpost)) {
            BlockPos pos = spot.pos();

            if (world.getChunkManager().getWorldChunk(pos.getX() >> 4, pos.getZ() >> 4) == null
                    || !world.getBlockState(pos).isAir()
                    || !spot.state().canPlaceAt(world, pos)) {
                continue;
            }

            world.setBlockState(pos, spot.state(), Block.NOTIFY_LISTENERS | Block.FORCE_STATE);

            if (world.getBlockEntity(pos) instanceof BannerBlockEntity banner) {
                banner.readFrom(ominous, DyeColor.WHITE);
                banner.markDirty();
                world.updateListeners(pos, spot.state(), spot.state(), Block.NOTIFY_LISTENERS);
            }
        }
    }

    private static BannerPatternsComponent ominousPatterns(ServerWorld world) {
        ItemStack banner = Raid.getOminousBanner(world.getRegistryManager().getWrapperOrThrow(RegistryKeys.BANNER_PATTERN));
        return banner.get(DataComponentTypes.BANNER_PATTERNS);
    }

    private static boolean isBanner(ServerWorld world, BlockPos pos) {
        BlockState state = world.getBlockState(pos);
        return state.getBlock() instanceof BannerBlock || state.getBlock() instanceof WallBannerBlock;
    }

    private static boolean isOminous(ServerWorld world, BlockPos pos, BannerPatternsComponent ominous) {
        BlockEntity entity = world.getBlockEntity(pos);
        return entity instanceof BannerBlockEntity banner
                && ominous.equals(banner.getPatterns());
    }
}
