package com.lion.occupiedvillages.village;

import com.lion.occupiedvillages.advancement.Advancements;
import com.lion.occupiedvillages.mixin.LockableContainerBlockEntityAccessor;
import net.minecraft.block.Block;
import net.minecraft.block.BlockState;
import net.minecraft.block.Blocks;
import net.minecraft.block.entity.ChestBlockEntity;
import net.minecraft.entity.Entity;
import net.minecraft.entity.effect.StatusEffectInstance;
import net.minecraft.entity.effect.StatusEffects;
import net.minecraft.entity.mob.MobEntity;
import net.minecraft.entity.mob.VexEntity;
import net.minecraft.item.ItemStack;
import net.minecraft.server.network.ServerPlayerEntity;
import net.minecraft.server.world.ServerWorld;
import net.minecraft.text.Text;
import net.minecraft.util.ItemScatterer;
import net.minecraft.util.TypeFilter;
import net.minecraft.util.math.Box;
import net.minecraft.util.math.BlockPos;

import java.util.ArrayList;
import java.util.HashSet;
import java.util.Iterator;
import java.util.List;
import java.util.Set;
import java.util.UUID;

/// Undoes an occupation once every garrison member is gone. Captives free themselves lazily,
/// on their own next tick or interaction, once their village record reads liberated.
public final class VillageLiberator {
    private VillageLiberator() {}

    public static void liberate(ServerWorld world, VillageRecord record) {
        removeRaiderSummons(world, record);
        discardGarrison(world, record);
        record.status = VillageStatus.LIBERATED;
        restorePendingDoors(world, record);
        grantHeroOfTheVillage(world, record);
        FireworkFactory.celebrateLiberation(world, record.bellPos, world.getRandom(), 5);
        spawnSpoilsChests(world, record);
    }

    private static void discardGarrison(ServerWorld world, VillageRecord record) {
        for (VillageRecord.GarrisonMember member : record.garrison) {
            Entity entity = world.getEntity(member.uuid);

            if (entity != null) {
                entity.discard();
            }
        }
        record.garrison.clear();
    }

    /// A vex outlives the evoker that summoned it and would otherwise kill the freed captives.
    private static void removeRaiderSummons(ServerWorld world, VillageRecord record) {
        Set<UUID> garrisonIds = new HashSet<>();
        for (VillageRecord.GarrisonMember member : record.garrison) {
            garrisonIds.add(member.uuid);
        }

        Box perimeter = new Box(
                record.perimeterMin.getX(),
                record.perimeterMin.getY(),
                record.perimeterMin.getZ(),
                record.perimeterMax.getX() + 1,
                record.perimeterMax.getY() + 1,
                record.perimeterMax.getZ() + 1
        );
        List<? extends VexEntity> summons = world.getEntitiesByType(
                TypeFilter.instanceOf(VexEntity.class),
                vex -> vex.isAlive() && isGarrisonSummon(vex, garrisonIds, perimeter)
        );
        for (VexEntity vex : summons) {
            vex.discard();
        }
    }

    /// A vex without a living owner counts only inside the perimeter.
    private static boolean isGarrisonSummon(VexEntity vex, Set<UUID> garrisonIds, Box perimeter) {
        MobEntity owner = vex.getOwner();

        if (owner != null && owner.isAlive()) {
            return garrisonIds.contains(owner.getUuid());
        }

        return perimeter.contains(vex.getEntityPos());
    }

    public static boolean restorePendingDoors(ServerWorld world, VillageRecord record) {
        boolean changed = false;
        Iterator<VillageRecord.DoorRecord> it = record.replacedDoors.iterator();
        while (it.hasNext()) {
            VillageRecord.DoorRecord door = it.next();
            BlockPos lowerPos = BlockPos.fromLong(door.lowerPos);
            BlockPos upperPos = lowerPos.up();

            if (world.getChunkManager().getWorldChunk(lowerPos.getX() >> 4, lowerPos.getZ() >> 4) == null) {
                continue;
            }

            // Both halves restore together, or neither does: a lone half breaks on the next update.
            if (canRestoreDoor(world.getBlockState(lowerPos)) && canRestoreDoor(world.getBlockState(upperPos))) {
                world.setBlockState(lowerPos, door.lower, Block.NOTIFY_ALL);
                world.setBlockState(upperPos, door.upper, Block.NOTIFY_ALL);
            }

            it.remove();
            changed = true;
        }
        return changed;
    }

    private static boolean canRestoreDoor(BlockState state) {
        return state.isOf(Blocks.IRON_BARS) || state.isAir() || state.isReplaceable();
    }

    private static void grantHeroOfTheVillage(ServerWorld world, VillageRecord record) {
        for (UUID uuid : record.contributors) {
            ServerPlayerEntity player = world.getServer().getPlayerManager().getPlayer(uuid);

            if (player != null && player.getEntityWorld() == world) {
                player.addStatusEffect(new StatusEffectInstance(StatusEffects.HERO_OF_THE_VILLAGE, 48000, 0));
                Advancements.grant(player, "liberator");
            }
        }
    }

    private static void spawnSpoilsChests(ServerWorld world, VillageRecord record) {
        List<ItemStack> remaining = new ArrayList<>(record.stash);
        remaining.addAll(SpoilsReward.build(world, record));

        if (remaining.isEmpty()) {
            return;
        }

        int radius = 1;
        while (!remaining.isEmpty() && radius <= 8) {
            BlockPos spot = findFreeSpot(world, record.bellPos, radius);

            if (spot == null) {
                radius++;
                continue;
            }

            world.setBlockState(spot, Blocks.CHEST.getDefaultState(), Block.NOTIFY_ALL);

            if (world.getBlockEntity(spot) instanceof ChestBlockEntity chest) {
                ((LockableContainerBlockEntityAccessor) chest).occupiedVillages$setCustomName(
                    Text.translatableWithFallback("occupied_villages.chest.spoils", "Spoils"));
                for (int slot = 0; slot < chest.size() && !remaining.isEmpty(); slot++) {
                    chest.setStack(slot, remaining.remove(0));
                }
                chest.markDirty();
            }

            radius++;
        }
        for (ItemStack stack : remaining) {
            ItemScatterer.spawn(world, record.bellPos.getX() + 0.5, record.bellPos.getY() + 1, record.bellPos.getZ() + 0.5, stack);
        }
        record.stash.clear();
    }

    private static BlockPos findFreeSpot(ServerWorld world, BlockPos center, int radius) {
        for (int dx = -radius; dx <= radius; dx++) {
            for (int dz = -radius; dz <= radius; dz++) {
                if (Math.max(Math.abs(dx), Math.abs(dz)) != radius) {
                    continue;
                }

                int x = center.getX() + dx;
                int z = center.getZ() + dz;

                if (world.getChunkManager().getWorldChunk(x >> 4, z >> 4) == null) {
                    continue;
                }

                BlockPos spot = groundSpotBelow(world, x, center.getY(), z);

                if (spot != null) {
                    return spot;
                }
            }
        }
        return null;
    }

    /// Walks down from the bell's own height, so a chest never lands over a slope or a pit.
    private static BlockPos groundSpotBelow(ServerWorld world, int x, int startY, int z) {
        int bottom = Math.max(world.getBottomY(), startY - 8);
        for (int y = startY; y >= bottom; y--) {
            BlockPos pos = new BlockPos(x, y, z);
            BlockPos below = pos.down();

            if (isFreeDryAir(world, pos) && isFreeDryAir(world, pos.up())
                && world.getBlockState(below).isSolidBlock(world, below) && world.getFluidState(below).isEmpty()) {
                return pos;
            }
        }
        return null;
    }

    private static boolean isFreeDryAir(ServerWorld world, BlockPos pos) {
        BlockState state = world.getBlockState(pos);
        return (state.isAir() || state.isReplaceable()) && world.getFluidState(pos).isEmpty();
    }
}
