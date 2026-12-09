package com.lion.pacifiedoutposts.outpost;

import com.lion.pacifiedoutposts.advancement.Advancements;
import com.lion.pacifiedoutposts.config.PacifiedOutpostsConfig;
import com.lion.pacifiedoutposts.state.OutpostRecord;
import com.lion.pacifiedoutposts.state.OutpostState;
import net.minecraft.entity.LivingEntity;
import net.minecraft.entity.mob.EvokerEntity;
import net.minecraft.entity.mob.PillagerEntity;
import net.minecraft.entity.mob.RavagerEntity;
import net.minecraft.entity.mob.VindicatorEntity;
import net.minecraft.entity.player.PlayerEntity;
import net.minecraft.entity.raid.RaiderEntity;
import net.minecraft.predicate.entity.EntityPredicates;
import net.minecraft.server.network.ServerPlayerEntity;
import net.minecraft.server.world.ServerWorld;
import net.minecraft.text.Text;
import net.minecraft.util.math.Box;
import net.minecraft.util.math.BlockBox;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.ChunkPos;
import net.minecraft.util.math.Vec3d;
import net.minecraft.world.Difficulty;
import org.jetbrains.annotations.Nullable;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

public final class OutpostManager {
    private static final int TICK_INTERVAL = 20;
    private static final int PLAYER_RANGE = 64;
    private static final double DEFENDER_RANGE = 112;
    private static final String DEFENDER_TAG = "pacified_outposts.defender";

    private OutpostManager() {}

    public static void tick(ServerWorld world) {
        PacifiedOutpostsConfig config = PacifiedOutpostsConfig.get();

        if (!config.enabled || world.getTime() % TICK_INTERVAL != 0) {
            return;
        }

        if (world.getDifficulty() == Difficulty.PEACEFUL) {
            stopContests(OutpostState.get(world));
            return;
        }

        Map<Long, Outpost> nearby = new LinkedHashMap<>();
        for (ServerPlayerEntity player : world.getPlayers()) {
            for (Outpost outpost : OutpostFinder.outpostsNear(world, player.getBlockPos(), PLAYER_RANGE)) {
                nearby.putIfAbsent(outpost.key(), outpost);
            }
        }

        if (nearby.isEmpty()) {
            return;
        }

        OutpostState state = OutpostState.get(world);
        List<Outpost> bannerCandidates = new ArrayList<>();
        for (Outpost outpost : nearby.values()) {
            if (!isLoaded(world, outpost.box())) {
                continue;
            }

            OutpostRecord record = state.peek(outpost.key());

            if (record != null && record.pacified) {
                if (config.canBeRetaken) {
                    checkRetake(world, state, outpost, record);
                }
            } else if (record != null && record.contested) {
                tickContest(world, state, outpost, record);

                if (record.contested) {
                    bannerCandidates.add(outpost);
                }
            } else if (outpost.tower() != null) {
                bannerCandidates.add(outpost);
            }
        }

        if (bannerCandidates.isEmpty()) {
            return;
        }

        Outpost scanned = bannerCandidates.get((int) ((world.getTime() / TICK_INTERVAL) % bannerCandidates.size()));
        OutpostRecord record = state.peek(scanned.key());
        TowerBanners.Status status = TowerBanners.inspect(world, scanned);

        if (record != null && record.contested) {
            if (!status.claimable()) {
                endContest(state, record);
            }
        } else if (status.claimable()) {
            startContest(world, state, scanned, state.record(scanned.key()), status.playerBanner());
        }
    }

    public static void pacify(
            ServerWorld world,
            OutpostState state,
            Outpost outpost,
            OutpostRecord record,
            @Nullable ServerPlayerEntity claimer
    ) {
        record.pacified = true;
        record.contested = false;
        record.contestedBy = null;
        record.claimedBy = claimer != null ? claimer.getUuid() : null;
        record.box = outpost.box();
        record.retakeSince = OutpostRecord.NONE;
        state.spawnFreeBoxesChanged();

        Text message = claimer != null
                ? Text.translatableWithFallback(
                        "pacified_outposts.claimed",
                        "%s claimed the outpost.",
                        claimer.getDisplayName()
                )
                : Text.translatableWithFallback("pacified_outposts.claimed_anonymous", "The outpost was claimed.");
        announce(world, outpost.box(), message);

        if (PacifiedOutpostsConfig.get().fireworks && outpost.tower() != null) {
            FireworkLauncher.launchAbove(world, outpost.tower());
        }

        if (claimer != null) {
            Advancements.grant(claimer, "outpost_claimed");
        }
    }

    public static int raidersIn(ServerWorld world, BlockBox box) {
        return raidersInside(world, box).size();
    }

    public static int defendersOf(ServerWorld world, Outpost outpost) {
        return livingDefenders(world, outpost).size();
    }

    private static List<RaiderEntity> raidersInside(ServerWorld world, BlockBox box) {
        return world.getEntitiesByClass(RaiderEntity.class, Box.from(box), OutpostManager::isOutpostRaider);
    }

    private static boolean isOutpostRaider(RaiderEntity raider) {
        boolean outpostType = raider instanceof PillagerEntity
                || raider instanceof VindicatorEntity
                || raider instanceof EvokerEntity
                || raider instanceof RavagerEntity;
        return outpostType && raider.isAlive();
    }

    private static void startContest(
            ServerWorld world,
            OutpostState state,
            Outpost outpost,
            OutpostRecord record,
            BlockPos banner
    ) {
        ServerPlayerEntity contester = playerNearestTo(world, banner);
        List<RaiderEntity> defenders = enlistDefenders(world, outpost);

        if (defenders.isEmpty()) {
            pacify(world, state, outpost, record, contester);
            return;
        }

        record.contested = true;
        record.contestedBy = contester != null ? contester.getUuid() : null;
        record.box = outpost.box();
        state.spawnFreeBoxesChanged();
        announce(
                world,
                outpost.box(),
                Text.translatableWithFallback(
                        "pacified_outposts.contested",
                        "The illagers rally to defend the outpost!"
                )
        );
        for (RaiderEntity defender : defenders) {
            targetContester(world, outpost, record, defender);
        }
    }

    private static void tickContest(ServerWorld world, OutpostState state, Outpost outpost, OutpostRecord record) {
        List<RaiderEntity> defenders = enlistDefenders(world, outpost);

        if (defenders.isEmpty()) {
            TowerBanners.Status status = TowerBanners.inspect(world, outpost);

            if (status.claimable()) {
                pacify(world, state, outpost, record, contestWinner(world, record, status.playerBanner()));
            } else {
                endContest(state, record);
            }

            return;
        }

        for (RaiderEntity defender : defenders) {
            if (needsTarget(defender)) {
                targetContester(world, outpost, record, defender);
            }
        }
    }

    private static List<RaiderEntity> enlistDefenders(ServerWorld world, Outpost outpost) {
        for (RaiderEntity raider : raidersInside(world, outpost.box())) {
            raider.addCommandTag(DEFENDER_TAG);
            raider.setPersistent();
        }

        return livingDefenders(world, outpost);
    }

    /// Returns every tagged defender that is alive and inside the vanilla raid range.
    private static List<RaiderEntity> livingDefenders(ServerWorld world, Outpost outpost) {
        BlockPos center = outpost.box().getCenter();
        return world.getEntitiesByClass(
                RaiderEntity.class,
                Box.of(Vec3d.ofCenter(center), DEFENDER_RANGE * 2, DEFENDER_RANGE * 2, DEFENDER_RANGE * 2),
                raider -> raider.isAlive()
                        && raider.getCommandTags().contains(DEFENDER_TAG)
                        && center.getSquaredDistance(raider.getBlockPos()) < DEFENDER_RANGE * DEFENDER_RANGE
        );
    }

    private static boolean needsTarget(RaiderEntity defender) {
        LivingEntity target = defender.getTarget();
        return target == null || !target.isAlive() || !EntityPredicates.EXCEPT_CREATIVE_OR_SPECTATOR.test(target);
    }

    /// Mirrors Raid.tick, which stops every raid on Peaceful.
    private static void stopContests(OutpostState state) {
        for (OutpostRecord record : state.records()) {
            if (record.contested) {
                endContest(state, record);
            }
        }
    }

    private static void endContest(OutpostState state, OutpostRecord record) {
        record.contested = false;
        record.contestedBy = null;
        record.box = null;
        state.spawnFreeBoxesChanged();
    }

    private static void targetContester(ServerWorld world, Outpost outpost, OutpostRecord record, RaiderEntity raider) {
        PlayerEntity target = findOpponent(world, outpost, record, raider);

        if (target != null) {
            raider.setTarget(target);
        }
    }

    @Nullable
    private static PlayerEntity findOpponent(
            ServerWorld world,
            Outpost outpost,
            OutpostRecord record,
            RaiderEntity raider
    ) {
        ServerPlayerEntity contester = fightingContester(world, record);

        if (contester != null) {
            return contester;
        }

        PlayerEntity nearest = null;
        double nearestDistance = Double.MAX_VALUE;
        for (ServerPlayerEntity player : world.getPlayers()) {
            if (!player.isAlive()
                    || !EntityPredicates.EXCEPT_CREATIVE_OR_SPECTATOR.test(player)
                    || !outpost.box().contains(player.getBlockPos())) {
                continue;
            }

            double distance = player.squaredDistanceTo(raider);

            if (distance < nearestDistance) {
                nearestDistance = distance;
                nearest = player;
            }
        }
        return nearest;
    }

    @Nullable
    private static ServerPlayerEntity contestWinner(ServerWorld world, OutpostRecord record, BlockPos banner) {
        ServerPlayerEntity contester = fightingContester(world, record);
        return contester != null ? contester : playerNearestTo(world, banner);
    }

    @Nullable
    private static ServerPlayerEntity fightingContester(ServerWorld world, OutpostRecord record) {
        PlayerEntity contester = record.contestedBy != null ? world.getPlayerByUuid(record.contestedBy) : null;

        if (contester instanceof ServerPlayerEntity serverPlayer
                && serverPlayer.isAlive()
                && EntityPredicates.EXCEPT_CREATIVE_OR_SPECTATOR.test(serverPlayer)) {
            return serverPlayer;
        }

        return null;
    }

    @Nullable
    private static ServerPlayerEntity playerNearestTo(ServerWorld world, BlockPos banner) {
        PlayerEntity nearest = world.getClosestPlayer(banner.getX(), banner.getY(), banner.getZ(), PLAYER_RANGE * 2, true);
        return nearest instanceof ServerPlayerEntity serverPlayer ? serverPlayer : null;
    }

    private static void checkRetake(ServerWorld world, OutpostState state, Outpost outpost, OutpostRecord record) {
        boolean leaderPresent = !world.getEntitiesByClass(
                RaiderEntity.class,
                Box.from(outpost.box()),
                raider -> raider.isAlive() && raider.isPatrolLeader() && !raider.hasActiveRaid()
        ).isEmpty();

        if (!leaderPresent) {
            if (record.retakeSince != OutpostRecord.NONE) {
                record.retakeSince = OutpostRecord.NONE;
                state.markDirty();
            }

            return;
        }

        long now = world.getTime();

        if (record.retakeSince == OutpostRecord.NONE) {
            record.retakeSince = now;
            state.markDirty();
            return;
        }

        if (now - record.retakeSince >= PacifiedOutpostsConfig.get().retakeSeconds * 20L) {
            retake(world, state, outpost, record);
        }
    }

    private static void retake(ServerWorld world, OutpostState state, Outpost outpost, OutpostRecord record) {
        record.pacified = false;
        record.claimedBy = null;
        record.box = null;
        record.retakeSince = OutpostRecord.NONE;
        state.spawnFreeBoxesChanged();
        announce(
                world,
                outpost.box(),
                Text.translatableWithFallback("pacified_outposts.retaken", "The illagers have retaken the outpost.")
        );
        TowerBanners.rehang(world, outpost);
    }

    private static void announce(ServerWorld world, BlockBox box, Text message) {
        Vec3d center = Vec3d.ofCenter(box.getCenter());
        for (ServerPlayerEntity player : world.getPlayers()) {
            if (player.squaredDistanceTo(center) <= PLAYER_RANGE * PLAYER_RANGE) {
                player.sendMessage(message, false);
            }
        }
    }

    private static boolean isLoaded(ServerWorld world, BlockBox box) {
        for (int x = box.getMinX() >> 4; x <= box.getMaxX() >> 4; x++) {
            for (int z = box.getMinZ() >> 4; z <= box.getMaxZ() >> 4; z++) {
                if (world.getChunkManager().getWorldChunk(x, z) == null
                        || !world.isChunkLoaded(ChunkPos.toLong(x, z))) {
                    return false;
                }
            }
        }
        return true;
    }
}
