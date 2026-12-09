package com.lion.occupiedvillages.village;

import com.lion.occupiedvillages.advancement.Advancements;
import com.lion.occupiedvillages.mixin.LockableContainerBlockEntityAccessor;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.Iterator;
import java.util.List;
import java.util.Set;
import java.util.UUID;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.Containers;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.monster.Vex;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.entity.ChestBlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.entity.EntityTypeTest;
import net.minecraft.world.phys.AABB;

/// Undoes an occupation once every garrison member is gone. Captives free themselves lazily,
/// on their own next tick or interaction, once their village record reads liberated.
public final class VillageLiberator {
    private VillageLiberator() {}

    public static void liberate(ServerLevel world, VillageRecord record) {
        removeRaiderSummons(world, record);
        discardGarrison(world, record);
        record.status = VillageStatus.LIBERATED;
        restorePendingDoors(world, record);
        grantHeroOfTheVillage(world, record);
        FireworkFactory.celebrateLiberation(world, record.bellPos, world.getRandom(), 5);
        spawnSpoilsChests(world, record);
    }

    private static void discardGarrison(ServerLevel world, VillageRecord record) {
        for (VillageRecord.GarrisonMember member : record.garrison) {
            Entity entity = world.getEntity(member.uuid);

            if (entity != null) {
                entity.discard();
            }
        }
        record.garrison.clear();
    }

    /// A vex outlives the evoker that summoned it and would otherwise kill the freed captives.
    private static void removeRaiderSummons(ServerLevel world, VillageRecord record) {
        Set<UUID> garrisonIds = new HashSet<>();
        for (VillageRecord.GarrisonMember member : record.garrison) {
            garrisonIds.add(member.uuid);
        }

        AABB perimeter = new AABB(
                record.perimeterMin.getX(),
                record.perimeterMin.getY(),
                record.perimeterMin.getZ(),
                record.perimeterMax.getX() + 1,
                record.perimeterMax.getY() + 1,
                record.perimeterMax.getZ() + 1
        );
        List<? extends Vex> summons = world.getEntities(
                EntityTypeTest.forClass(Vex.class),
                vex -> vex.isAlive() && isGarrisonSummon(vex, garrisonIds, perimeter)
        );
        for (Vex vex : summons) {
            vex.discard();
        }
    }

    /// A vex without a living owner counts only inside the perimeter.
    private static boolean isGarrisonSummon(Vex vex, Set<UUID> garrisonIds, AABB perimeter) {
        LivingEntity owner = vex.getOwner();

        if (owner != null && owner.isAlive()) {
            return garrisonIds.contains(owner.getUUID());
        }

        return perimeter.contains(vex.position());
    }

    public static boolean restorePendingDoors(ServerLevel world, VillageRecord record) {
        boolean changed = false;
        Iterator<VillageRecord.DoorRecord> it = record.replacedDoors.iterator();
        while (it.hasNext()) {
            VillageRecord.DoorRecord door = it.next();
            BlockPos lowerPos = BlockPos.of(door.lowerPos);
            BlockPos upperPos = lowerPos.above();

            if (world.getChunkSource().getChunkNow(lowerPos.getX() >> 4, lowerPos.getZ() >> 4) == null) {
                continue;
            }

            // Both halves restore together, or neither does: a lone half breaks on the next update.
            if (canRestoreDoor(world.getBlockState(lowerPos)) && canRestoreDoor(world.getBlockState(upperPos))) {
                world.setBlock(lowerPos, door.lower, Block.UPDATE_ALL);
                world.setBlock(upperPos, door.upper, Block.UPDATE_ALL);
            }

            it.remove();
            changed = true;
        }
        return changed;
    }

    private static boolean canRestoreDoor(BlockState state) {
        return state.is(Blocks.IRON_BARS) || state.isAir() || state.canBeReplaced();
    }

    private static void grantHeroOfTheVillage(ServerLevel world, VillageRecord record) {
        for (UUID uuid : record.contributors) {
            ServerPlayer player = world.getServer().getPlayerList().getPlayer(uuid);

            if (player != null && player.level() == world) {
                player.addEffect(new MobEffectInstance(MobEffects.HERO_OF_THE_VILLAGE, 48000, 0));
                Advancements.grant(player, "liberator");
            }
        }
    }

    private static void spawnSpoilsChests(ServerLevel world, VillageRecord record) {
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

            world.setBlock(spot, Blocks.CHEST.defaultBlockState(), Block.UPDATE_ALL);

            if (world.getBlockEntity(spot) instanceof ChestBlockEntity chest) {
                ((LockableContainerBlockEntityAccessor) chest).occupiedVillages$setCustomName(
                    Component.translatableWithFallback("occupied_villages.chest.spoils", "Spoils"));
                for (int slot = 0; slot < chest.getContainerSize() && !remaining.isEmpty(); slot++) {
                    chest.setItem(slot, remaining.remove(0));
                }
                chest.setChanged();
            }

            radius++;
        }
        for (ItemStack stack : remaining) {
            Containers.dropItemStack(world, record.bellPos.getX() + 0.5, record.bellPos.getY() + 1, record.bellPos.getZ() + 0.5, stack);
        }
        record.stash.clear();
    }

    private static BlockPos findFreeSpot(ServerLevel world, BlockPos center, int radius) {
        for (int dx = -radius; dx <= radius; dx++) {
            for (int dz = -radius; dz <= radius; dz++) {
                if (Math.max(Math.abs(dx), Math.abs(dz)) != radius) {
                    continue;
                }

                int x = center.getX() + dx;
                int z = center.getZ() + dz;

                if (world.getChunkSource().getChunkNow(x >> 4, z >> 4) == null) {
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
    private static BlockPos groundSpotBelow(ServerLevel world, int x, int startY, int z) {
        int bottom = Math.max(world.getMinY(), startY - 8);
        for (int y = startY; y >= bottom; y--) {
            BlockPos pos = new BlockPos(x, y, z);
            BlockPos below = pos.below();

            if (isFreeDryAir(world, pos) && isFreeDryAir(world, pos.above())
                && world.getBlockState(below).isRedstoneConductor(world, below) && world.getFluidState(below).isEmpty()) {
                return pos;
            }
        }
        return null;
    }

    private static boolean isFreeDryAir(ServerLevel world, BlockPos pos) {
        BlockState state = world.getBlockState(pos);
        return (state.isAir() || state.canBeReplaced()) && world.getFluidState(pos).isEmpty();
    }
}
