package com.lion.pacifiedoutposts.outpost;

import com.lion.pacifiedoutposts.advancement.Advancements;
import com.lion.pacifiedoutposts.config.PacifiedOutpostsConfig;
import com.lion.pacifiedoutposts.state.OutpostRecord;
import com.lion.pacifiedoutposts.state.OutpostState;
import org.jetbrains.annotations.Nullable;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.Difficulty;
import net.minecraft.world.entity.EntitySelector;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.monster.Ravager;
import net.minecraft.world.entity.monster.illager.Evoker;
import net.minecraft.world.entity.monster.illager.Pillager;
import net.minecraft.world.entity.monster.illager.Vindicator;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.entity.raid.Raider;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.levelgen.structure.BoundingBox;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;

public final class OutpostManager {
    private static final int TICK_INTERVAL = 20;
    private static final int PLAYER_RANGE = 64;
    private static final double DEFENDER_RANGE = 112;
    private static final String DEFENDER_TAG = "pacified_outposts.defender";

    private OutpostManager() {}

    public static void tick(ServerLevel world) {
        PacifiedOutpostsConfig config = PacifiedOutpostsConfig.get();

        if (!config.enabled || world.getGameTime() % TICK_INTERVAL != 0) {
            return;
        }

        if (world.getDifficulty() == Difficulty.PEACEFUL) {
            stopContests(OutpostState.get(world));
            return;
        }

        Map<Long, Outpost> nearby = new LinkedHashMap<>();
        for (ServerPlayer player : world.players()) {
            for (Outpost outpost : OutpostFinder.outpostsNear(world, player.blockPosition(), PLAYER_RANGE)) {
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

        Outpost scanned = bannerCandidates.get((int) ((world.getGameTime() / TICK_INTERVAL) % bannerCandidates.size()));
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
            ServerLevel world,
            OutpostState state,
            Outpost outpost,
            OutpostRecord record,
            @Nullable ServerPlayer claimer
    ) {
        record.pacified = true;
        record.contested = false;
        record.contestedBy = null;
        record.claimedBy = claimer != null ? claimer.getUUID() : null;
        record.box = outpost.box();
        record.retakeSince = OutpostRecord.NONE;
        state.spawnFreeBoxesChanged();

        Component message = claimer != null
                ? Component.translatableWithFallback(
                        "pacified_outposts.claimed",
                        "%s claimed the outpost.",
                        claimer.getDisplayName()
                )
                : Component.translatableWithFallback("pacified_outposts.claimed_anonymous", "The outpost was claimed.");
        announce(world, outpost.box(), message);

        if (PacifiedOutpostsConfig.get().fireworks && outpost.tower() != null) {
            FireworkLauncher.launchAbove(world, outpost.tower());
        }

        if (claimer != null) {
            Advancements.grant(claimer, "outpost_claimed");
        }
    }

    public static int raidersIn(ServerLevel world, BoundingBox box) {
        return raidersInside(world, box).size();
    }

    public static int defendersOf(ServerLevel world, Outpost outpost) {
        return livingDefenders(world, outpost).size();
    }

    private static List<Raider> raidersInside(ServerLevel world, BoundingBox box) {
        return world.getEntitiesOfClass(Raider.class, AABB.of(box), OutpostManager::isOutpostRaider);
    }

    private static boolean isOutpostRaider(Raider raider) {
        boolean outpostType = raider instanceof Pillager
                || raider instanceof Vindicator
                || raider instanceof Evoker
                || raider instanceof Ravager;
        return outpostType && raider.isAlive();
    }

    private static void startContest(
            ServerLevel world,
            OutpostState state,
            Outpost outpost,
            OutpostRecord record,
            BlockPos banner
    ) {
        ServerPlayer contester = playerNearestTo(world, banner);
        List<Raider> defenders = enlistDefenders(world, outpost);

        if (defenders.isEmpty()) {
            pacify(world, state, outpost, record, contester);
            return;
        }

        record.contested = true;
        record.contestedBy = contester != null ? contester.getUUID() : null;
        record.box = outpost.box();
        state.spawnFreeBoxesChanged();
        announce(
                world,
                outpost.box(),
                Component.translatableWithFallback(
                        "pacified_outposts.contested",
                        "The illagers rally to defend the outpost!"
                )
        );
        for (Raider defender : defenders) {
            targetContester(world, outpost, record, defender);
        }
    }

    private static void tickContest(ServerLevel world, OutpostState state, Outpost outpost, OutpostRecord record) {
        List<Raider> defenders = enlistDefenders(world, outpost);

        if (defenders.isEmpty()) {
            TowerBanners.Status status = TowerBanners.inspect(world, outpost);

            if (status.claimable()) {
                pacify(world, state, outpost, record, contestWinner(world, record, status.playerBanner()));
            } else {
                endContest(state, record);
            }

            return;
        }

        for (Raider defender : defenders) {
            if (needsTarget(defender)) {
                targetContester(world, outpost, record, defender);
            }
        }
    }

    private static List<Raider> enlistDefenders(ServerLevel world, Outpost outpost) {
        for (Raider raider : raidersInside(world, outpost.box())) {
            raider.addTag(DEFENDER_TAG);
            raider.setPersistenceRequired();
        }

        return livingDefenders(world, outpost);
    }

    /// Returns every tagged defender that is alive and inside the vanilla raid range.
    private static List<Raider> livingDefenders(ServerLevel world, Outpost outpost) {
        BlockPos center = outpost.box().getCenter();
        return world.getEntitiesOfClass(
                Raider.class,
                AABB.ofSize(Vec3.atCenterOf(center), DEFENDER_RANGE * 2, DEFENDER_RANGE * 2, DEFENDER_RANGE * 2),
                raider -> raider.isAlive()
                        && raider.entityTags().contains(DEFENDER_TAG)
                        && center.distSqr(raider.blockPosition()) < DEFENDER_RANGE * DEFENDER_RANGE
        );
    }

    private static boolean needsTarget(Raider defender) {
        LivingEntity target = defender.getTarget();
        return target == null || !target.isAlive() || !EntitySelector.NO_CREATIVE_OR_SPECTATOR.test(target);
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

    private static void targetContester(ServerLevel world, Outpost outpost, OutpostRecord record, Raider raider) {
        Player target = findOpponent(world, outpost, record, raider);

        if (target != null) {
            raider.setTarget(target);
        }
    }

    @Nullable
    private static Player findOpponent(ServerLevel world, Outpost outpost, OutpostRecord record, Raider raider) {
        ServerPlayer contester = fightingContester(world, record);

        if (contester != null) {
            return contester;
        }

        Player nearest = null;
        double nearestDistance = Double.MAX_VALUE;
        for (ServerPlayer player : world.players()) {
            if (!player.isAlive()
                    || !EntitySelector.NO_CREATIVE_OR_SPECTATOR.test(player)
                    || !outpost.box().isInside(player.blockPosition())) {
                continue;
            }

            double distance = player.distanceToSqr(raider);

            if (distance < nearestDistance) {
                nearestDistance = distance;
                nearest = player;
            }
        }
        return nearest;
    }

    @Nullable
    private static ServerPlayer contestWinner(ServerLevel world, OutpostRecord record, BlockPos banner) {
        ServerPlayer contester = fightingContester(world, record);
        return contester != null ? contester : playerNearestTo(world, banner);
    }

    @Nullable
    private static ServerPlayer fightingContester(ServerLevel world, OutpostRecord record) {
        Player contester = record.contestedBy != null ? world.getPlayerByUUID(record.contestedBy) : null;

        if (contester instanceof ServerPlayer serverPlayer
                && serverPlayer.isAlive()
                && EntitySelector.NO_CREATIVE_OR_SPECTATOR.test(serverPlayer)) {
            return serverPlayer;
        }

        return null;
    }

    @Nullable
    private static ServerPlayer playerNearestTo(ServerLevel world, BlockPos banner) {
        Player nearest = world.getNearestPlayer(banner.getX(), banner.getY(), banner.getZ(), PLAYER_RANGE * 2, true);
        return nearest instanceof ServerPlayer serverPlayer ? serverPlayer : null;
    }

    private static void checkRetake(ServerLevel world, OutpostState state, Outpost outpost, OutpostRecord record) {
        boolean leaderPresent = !world.getEntitiesOfClass(
                Raider.class,
                AABB.of(outpost.box()),
                raider -> raider.isAlive() && raider.isPatrolLeader() && !raider.hasActiveRaid()
        ).isEmpty();

        if (!leaderPresent) {
            if (record.retakeSince != OutpostRecord.NONE) {
                record.retakeSince = OutpostRecord.NONE;
                state.setDirty();
            }

            return;
        }

        long now = world.getGameTime();

        if (record.retakeSince == OutpostRecord.NONE) {
            record.retakeSince = now;
            state.setDirty();
            return;
        }

        if (now - record.retakeSince >= PacifiedOutpostsConfig.get().retakeSeconds * 20L) {
            retake(world, state, outpost, record);
        }
    }

    private static void retake(ServerLevel world, OutpostState state, Outpost outpost, OutpostRecord record) {
        record.pacified = false;
        record.claimedBy = null;
        record.box = null;
        record.retakeSince = OutpostRecord.NONE;
        state.spawnFreeBoxesChanged();
        announce(
                world,
                outpost.box(),
                Component.translatableWithFallback(
                        "pacified_outposts.retaken",
                        "The illagers have retaken the outpost."
                )
        );
        TowerBanners.rehang(world, outpost);
    }

    private static void announce(ServerLevel world, BoundingBox box, Component message) {
        Vec3 center = Vec3.atCenterOf(box.getCenter());
        for (ServerPlayer player : world.players()) {
            if (player.distanceToSqr(center) <= PLAYER_RANGE * PLAYER_RANGE) {
                player.sendSystemMessage(message);
            }
        }
    }

    private static boolean isLoaded(ServerLevel world, BoundingBox box) {
        for (int x = box.minX() >> 4; x <= box.maxX() >> 4; x++) {
            for (int z = box.minZ() >> 4; z <= box.maxZ() >> 4; z++) {
                if (world.getChunkSource().getChunkNow(x, z) == null
                        || !world.areEntitiesLoaded(ChunkPos.pack(x, z))) {
                    return false;
                }
            }
        }
        return true;
    }
}
