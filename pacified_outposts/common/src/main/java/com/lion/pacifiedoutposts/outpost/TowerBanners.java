package com.lion.pacifiedoutposts.outpost;

import com.lion.pacifiedoutposts.mixin.ListPoolElementAccessor;
import com.lion.pacifiedoutposts.mixin.SinglePoolElementAccessor;
import org.jetbrains.annotations.Nullable;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.function.Function;
import net.minecraft.core.BlockPos;
import net.minecraft.core.component.DataComponents;
import net.minecraft.core.registries.Registries;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.raid.Raid;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.BannerBlock;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.WallBannerBlock;
import net.minecraft.world.level.block.entity.BannerBlockEntity;
import net.minecraft.world.level.block.entity.BannerPatternLayers;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.levelgen.structure.BoundingBox;
import net.minecraft.world.level.levelgen.structure.PoolElementStructurePiece;
import net.minecraft.world.level.levelgen.structure.pools.ListPoolElement;
import net.minecraft.world.level.levelgen.structure.pools.SinglePoolElement;
import net.minecraft.world.level.levelgen.structure.pools.StructurePoolElement;
import net.minecraft.world.level.levelgen.structure.templatesystem.StructurePlaceSettings;
import net.minecraft.world.level.levelgen.structure.templatesystem.StructureTemplate;

public final class TowerBanners {
    private static final int FALLBACK_TOP_FLOOR_HEIGHT = 6;

    private TowerBanners() {}

    public record Status(boolean ominousInTower, @Nullable BlockPos playerBanner) {
        public boolean claimable() {
            return !ominousInTower && playerBanner != null;
        }
    }

    /// A list element places all its templates in order, so a later template wins at a shared spot.
    public static List<StructureTemplate.StructureBlockInfo> illagerSpots(ServerLevel world, Outpost outpost) {
        if (!(outpost.towerPiece() instanceof PoolElementStructurePiece pool)) {
            return List.of();
        }

        StructurePlaceSettings placement = new StructurePlaceSettings().setRotation(pool.getRotation());
        Map<BlockPos, StructureTemplate.StructureBlockInfo> spots = new LinkedHashMap<>();
        for (SinglePoolElement single : singleElements(pool.getElement())) {
            StructureTemplate template = ((SinglePoolElementAccessor) single).pacifiedoutposts$getLocation()
                    .map(world.getStructureTemplateManager()::getOrCreate, Function.identity());
            for (Block banner : List.of(Blocks.WALL_BANNER.white(), Blocks.BANNER.white())) {
                for (StructureTemplate.StructureBlockInfo info : template.filterBlocks(pool.getPosition(), placement, banner)) {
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

    public static int topFloorY(BoundingBox tower, List<StructureTemplate.StructureBlockInfo> spots) {
        if (spots.isEmpty()) {
            return tower.maxY() - FALLBACK_TOP_FLOOR_HEIGHT + 1;
        }

        int lowest = Integer.MAX_VALUE;
        for (StructureTemplate.StructureBlockInfo spot : spots) {
            lowest = Math.min(lowest, spot.pos().getY());
        }
        return lowest;
    }

    public static int illagerBannersHanging(ServerLevel world, Outpost outpost) {
        BannerPatternLayers ominous = ominousPatterns(world);
        int hanging = 0;
        for (StructureTemplate.StructureBlockInfo spot : illagerSpots(world, outpost)) {
            BlockPos pos = spot.pos();

            if (world.getChunkSource().getChunkNow(pos.getX() >> 4, pos.getZ() >> 4) == null) {
                continue;
            }

            if (isBanner(world, pos) && isOminous(world, pos, ominous)) {
                hanging++;
            }
        }
        return hanging;
    }

    public static Status inspect(ServerLevel world, Outpost outpost) {
        BoundingBox tower = outpost.tower();

        if (tower == null) {
            return new Status(false, null);
        }

        BannerPatternLayers ominous = ominousPatterns(world);
        int topFloorY = topFloorY(tower, illagerSpots(world, outpost));
        boolean ominousInTower = false;
        BlockPos playerBanner = null;
        BlockPos.MutableBlockPos pos = new BlockPos.MutableBlockPos();
        for (int x = tower.minX(); x <= tower.maxX(); x++) {
            for (int z = tower.minZ(); z <= tower.maxZ(); z++) {
                if (world.getChunkSource().getChunkNow(x >> 4, z >> 4) == null) {
                    continue;
                }

                for (int y = tower.minY(); y <= tower.maxY(); y++) {
                    pos.set(x, y, z);

                    if (!isBanner(world, pos)) {
                        continue;
                    }

                    if (isOminous(world, pos, ominous)) {
                        ominousInTower = true;
                    } else if (playerBanner == null && y >= topFloorY) {
                        playerBanner = pos.immutable();
                    }
                }
            }
        }
        return new Status(ominousInTower, playerBanner);
    }

    public static void rehang(ServerLevel world, Outpost outpost) {
        ItemStack ominous = Raid.getOminousBannerInstance(world.registryAccess().lookupOrThrow(Registries.BANNER_PATTERN));
        for (StructureTemplate.StructureBlockInfo spot : illagerSpots(world, outpost)) {
            BlockPos pos = spot.pos();

            if (world.getChunkSource().getChunkNow(pos.getX() >> 4, pos.getZ() >> 4) == null
                    || !world.getBlockState(pos).isAir()
                    || !spot.state().canSurvive(world, pos)) {
                continue;
            }

            world.setBlock(pos, spot.state(), Block.UPDATE_CLIENTS | Block.UPDATE_KNOWN_SHAPE);

            if (world.getBlockEntity(pos) instanceof BannerBlockEntity banner) {
                banner.applyComponentsFromItemStack(ominous);
                banner.setChanged();
                world.sendBlockUpdated(pos, spot.state(), spot.state(), Block.UPDATE_CLIENTS);
            }
        }
    }

    private static BannerPatternLayers ominousPatterns(ServerLevel world) {
        ItemStack banner = Raid.getOminousBannerInstance(world.registryAccess().lookupOrThrow(Registries.BANNER_PATTERN));
        return banner.get(DataComponents.BANNER_PATTERNS);
    }

    private static boolean isBanner(ServerLevel world, BlockPos pos) {
        BlockState state = world.getBlockState(pos);
        return state.getBlock() instanceof BannerBlock || state.getBlock() instanceof WallBannerBlock;
    }

    private static boolean isOminous(ServerLevel world, BlockPos pos, BannerPatternLayers ominous) {
        BlockEntity entity = world.getBlockEntity(pos);
        return entity instanceof BannerBlockEntity banner
                && ominous.equals(banner.getPatterns());
    }
}
