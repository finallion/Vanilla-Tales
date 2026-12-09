package com.lion.tombcurses.curse;

import com.lion.tombcurses.config.TombCursesConfig;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.BlockParticleOption;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.network.chat.Component;
import net.minecraft.network.protocol.game.ClientboundSetSubtitleTextPacket;
import net.minecraft.network.protocol.game.ClientboundSetTitleTextPacket;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.Difficulty;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.monster.zombie.Zombie;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Blocks;
import org.jetbrains.annotations.Nullable;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.WeakHashMap;

public final class CurseManager {
    private static final int TICK_INTERVAL = 20;
    private static final double RETARGET_DISTANCE = 32.0;
    private static final int RELOCATE_MIN = 16;
    private static final int RELOCATE_MAX = 24;
    private static final double IDLE_DISTANCE = 6.0;
    private static final int INITIAL_MIN = 8;
    private static final int INITIAL_MAX = 16;
    private static final Map<ServerLevel, List<UUID>> STALE_MUMMIES = new WeakHashMap<>();
    private static final Map<ServerLevel, Map<UUID, Float>> CONVERTED_MUMMIES = new WeakHashMap<>();

    private CurseManager() {}

    public static boolean curse(ServerPlayer player, ServerLevel world, long templeKey) {
        if (world.getDifficulty() == Difficulty.PEACEFUL) {
            return false;
        }

        if (world != world.getServer().overworld()) {
            return false;
        }

        CurseState state = CurseState.get(world);

        if (state.isLifted(templeKey) || state.peek(player.getUUID()) != null) {
            return false;
        }

        BlockPos spot = MummySpots.near(world, player, INITIAL_MIN, INITIAL_MAX, true);

        if (spot == null) {
            return false;
        }

        CurseRecord record = new CurseRecord();
        record.temple = templeKey;
        record.mummyName = MummyNames.forTemple(templeKey);
        record.lastMoveTick = world.getGameTime();
        state.put(player.getUUID(), record);

        if (!spawnMummy(world, state, record, spot)) {
            state.remove(player.getUUID());
            return false;
        }

        // Vanilla draws a subtitle only while a title is set, so the title stays empty.
        player.connection.send(new ClientboundSetSubtitleTextPacket(Component.translatableWithFallback(
                "tomb_curses.curse.title",
                "A curse settles on you."
        )));
        player.connection.send(new ClientboundSetTitleTextPacket(Component.empty()));
        player.sendOverlayMessage(Component.translatableWithFallback(
                "tomb_curses.curse.subtitle",
                "%s rises",
                record.mummyName
        ));
        CurseAdvancements.grant(player, "cursed");
        return true;
    }

    public static boolean lift(ServerLevel overworld, UUID player) {
        CurseRecord record = CurseState.get(overworld).remove(player);

        if (record == null) {
            return false;
        }

        crumbleLoaded(overworld, record.mummy);
        return true;
    }

    public static void tick(ServerLevel world) {
        crumbleStale(world);
        restatConverted(world);

        if (world.dimension() != Level.OVERWORLD || world.getGameTime() % TICK_INTERVAL != 0) {
            return;
        }

        if (world.getDifficulty() == Difficulty.PEACEFUL) {
            return;
        }

        CurseState state = CurseState.get(world);
        for (Map.Entry<UUID, CurseRecord> entry : state.entries()) {
            ServerPlayer player = world.getServer().getPlayerList().getPlayer(entry.getKey());

            if (player == null || player.level() != world || player.isCreative() || player.isSpectator()) {
                continue;
            }

            stalk(world, state, player, entry.getValue());
        }
    }

    public static void onEntityLoad(Entity entity, ServerLevel world) {
        if (!isMummy(entity)) {
            return;
        }

        if (world.dimension() != Level.OVERWORLD) {
            STALE_MUMMIES.computeIfAbsent(world, key -> new ArrayList<>()).add(entity.getUUID());
            return;
        }

        if (CurseState.get(world.getServer().overworld()).playerOfMummy(entity.getUUID()) == null) {
            STALE_MUMMIES.computeIfAbsent(world, key -> new ArrayList<>()).add(entity.getUUID());
        }
    }

    public static void onConversion(Entity previous, Entity converted) {
        if (!isMummy(previous) || !(converted instanceof Zombie successor)) {
            return;
        }

        if (!(previous.level() instanceof ServerLevel world)) {
            return;
        }

        CurseState state = CurseState.get(world.getServer().overworld());
        UUID playerId = state.playerOfMummy(previous.getUUID());
        CurseRecord record = playerId == null ? null : state.peek(playerId);

        if (record == null) {
            return;
        }

        successor.setCustomName(previous.getCustomName());
        successor.addTag(MummyFactory.MUMMY_TAG);
        MummyFactory.copyEffects((LivingEntity) previous, successor);
        record.mummy = successor.getUUID();
        state.setDirty();
        // Reapply the stats on the next tick, after the conversion ends.
        CONVERTED_MUMMIES.computeIfAbsent(world, w -> new HashMap<>())
                .put(successor.getUUID(), ((LivingEntity) previous).getHealth());
    }

    public static void onDeath(LivingEntity entity) {
        if (!(entity.level() instanceof ServerLevel world)) {
            return;
        }

        ServerLevel overworld = world.getServer().overworld();

        if (entity instanceof ServerPlayer player) {
            onPlayerDeath(overworld, player);
        } else if (isMummy(entity)) {
            onMummyDeath(overworld, (Mob) entity);
        }
    }

    private static boolean isMummy(@Nullable Entity entity) {
        return entity instanceof Mob && entity.entityTags().contains(MummyFactory.MUMMY_TAG);
    }

    private static void restatConverted(ServerLevel world) {
        Map<UUID, Float> converted = CONVERTED_MUMMIES.remove(world);

        if (converted == null) {
            return;
        }

        converted.forEach((id, health) -> {
            if (world.getEntity(id) instanceof Mob mummy && mummy.isAlive()) {
                MummyFactory.applyStats(mummy);
                mummy.setHealth(Math.min(health, mummy.getMaxHealth()));
            }
        });
    }

    private static void crumbleStale(ServerLevel world) {
        List<UUID> ids = STALE_MUMMIES.remove(world);

        if (ids == null) {
            return;
        }

        for (UUID id : ids) {
            if (world.getEntity(id) instanceof Mob mummy) {
                crumble(mummy);
            }
        }
    }

    private static void onPlayerDeath(ServerLevel overworld, ServerPlayer player) {
        if (!TombCursesConfig.get().endsOnPlayerDeath) {
            return;
        }

        lift(overworld, player.getUUID());
    }

    private static void onMummyDeath(ServerLevel overworld, Mob mummy) {
        CurseState state = CurseState.get(overworld);
        UUID playerId = state.playerOfMummy(mummy.getUUID());

        if (playerId == null) {
            return;
        }

        CurseRecord lifted = state.remove(playerId);

        if (lifted != null) {
            state.markLifted(lifted.temple);
        }

        ServerPlayer player = overworld.getServer().getPlayerList().getPlayer(playerId);

        if (player == null) {
            return;
        }

        player.connection.send(new ClientboundSetSubtitleTextPacket(Component.translatableWithFallback(
                "tomb_curses.lifted.title",
                "The curse is lifted."
        )));
        player.connection.send(new ClientboundSetTitleTextPacket(Component.empty()));
        CurseAdvancements.grant(player, "curse_lifted");
    }

    private static void stalk(ServerLevel world, CurseState state, ServerPlayer player, CurseRecord record) {
        TombCursesConfig config = TombCursesConfig.get();
        Mob mummy = loadedMummy(world, record);
        long relocateTicks = config.relocateSeconds * 20L;
        boolean stuck = mummy != null && trackIdle(world, state, player, mummy, record, relocateTicks);
        double stalkSquared = (double) config.stalkDistance * config.stalkDistance;

        if (mummy != null && !stuck && mummy.distanceToSqr(player) <= stalkSquared) {
            retarget(mummy, player);
            return;
        }

        if (!stuck && world.getGameTime() - record.lastMoveTick < relocateTicks) {
            return;
        }

        BlockPos spot = MummySpots.near(world, player, RELOCATE_MIN, RELOCATE_MAX, false);

        if (spot == null) {
            return;
        }

        UUID previous = record.mummy;
        float health = mummy != null ? mummy.getHealth() : -1.0f;

        if (!spawnMummy(world, state, record, spot)) {
            record.mummy = previous;
            return;
        }

        if (mummy != null && world.getEntity(record.mummy) instanceof Mob risen) {
            risen.removeAllEffects();
            MummyFactory.copyEffects(mummy, risen);

            if (health > 0.0f) {
                risen.setHealth(Math.min(health, risen.getMaxHealth()));
            }
        }

        crumbleLoaded(world, previous);
        record.lastMoveTick = world.getGameTime();
        record.idleSince = 0;
        state.setDirty();
    }

    private static boolean trackIdle(
            ServerLevel world,
            CurseState state,
            ServerPlayer player,
            Mob mummy,
            CurseRecord record,
            long relocateTicks
    ) {
        boolean idle = mummy.distanceToSqr(player) > IDLE_DISTANCE * IDLE_DISTANCE
                && mummy.getNavigation().isDone();

        if (!idle) {
            if (record.idleSince != 0) {
                record.idleSince = 0;
                state.setDirty();
            }

            return false;
        }

        if (record.idleSince == 0) {
            record.idleSince = world.getGameTime();
            state.setDirty();
            return false;
        }

        return world.getGameTime() - record.idleSince >= relocateTicks;
    }

    private static void announceArrival(ServerLevel world, Entity mummy) {
        sandBurst(world, mummy, 40);
        world.playSound(
                null,
                mummy.getX(),
                mummy.getY(),
                mummy.getZ(),
                SoundEvents.HUSK_AMBIENT,
                SoundSource.HOSTILE,
                1.5f,
                0.6f
        );
    }

    private static void retarget(Mob mummy, ServerPlayer player) {
        LivingEntity target = mummy.getTarget();

        if (target == null || (target != player && mummy.distanceToSqr(player) <= RETARGET_DISTANCE * RETARGET_DISTANCE)) {
            mummy.setTarget(player);
        }
    }

    @Nullable
    private static Mob loadedMummy(ServerLevel world, CurseRecord record) {
        if (record.mummy == null) {
            return null;
        }

        Entity entity = world.getEntity(record.mummy);
        return entity instanceof Mob mummy && mummy.isAlive() ? mummy : null;
    }

    private static boolean spawnMummy(ServerLevel world, CurseState state, CurseRecord record, BlockPos spot) {
        Mob mummy = MummyFactory.create(world, spot, record.mummyName);

        if (mummy == null) {
            return false;
        }

        UUID previous = record.mummy;
        // The entity load hook runs inside addFreshEntity and needs the owner already stored.
        record.mummy = mummy.getUUID();

        if (!world.addFreshEntity(mummy)) {
            record.mummy = previous;
            return false;
        }

        state.setDirty();
        announceArrival(world, mummy);
        return true;
    }

    private static void crumbleLoaded(ServerLevel world, @Nullable UUID mummyId) {
        if (mummyId == null) {
            return;
        }

        if (world.getEntity(mummyId) instanceof Mob mummy) {
            crumble(mummy);
        }
    }

    private static void crumble(Mob mummy) {
        if (mummy.level() instanceof ServerLevel world) {
            sandBurst(world, mummy, 30);
        }

        mummy.discard();
    }

    private static void sandBurst(ServerLevel world, Entity at, int count) {
        world.sendParticles(
                new BlockParticleOption(ParticleTypes.BLOCK, Blocks.SAND.defaultBlockState()),
                at.getX(),
                at.getY() + 1.0,
                at.getZ(),
                count,
                0.4,
                0.6,
                0.4,
                0.05
        );
    }
}
