package com.lion.tombcurses.curse;

import com.lion.tombcurses.config.TombCursesConfig;
import net.minecraft.block.Blocks;
import net.minecraft.entity.Entity;
import net.minecraft.entity.LivingEntity;
import net.minecraft.entity.mob.MobEntity;
import net.minecraft.entity.mob.ZombieEntity;
import net.minecraft.network.packet.s2c.play.SubtitleS2CPacket;
import net.minecraft.network.packet.s2c.play.TitleS2CPacket;
import net.minecraft.particle.BlockStateParticleEffect;
import net.minecraft.particle.ParticleTypes;
import net.minecraft.server.network.ServerPlayerEntity;
import net.minecraft.server.world.ServerWorld;
import net.minecraft.sound.SoundCategory;
import net.minecraft.sound.SoundEvents;
import net.minecraft.text.Text;
import net.minecraft.util.math.BlockPos;
import net.minecraft.world.Difficulty;
import net.minecraft.world.World;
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
    private static final Map<ServerWorld, List<UUID>> STALE_MUMMIES = new WeakHashMap<>();
    private static final Map<ServerWorld, Map<UUID, Float>> CONVERTED_MUMMIES = new WeakHashMap<>();

    private CurseManager() {}

    public static boolean curse(ServerPlayerEntity player, ServerWorld world, long templeKey) {
        if (world.getDifficulty() == Difficulty.PEACEFUL) {
            return false;
        }

        if (world != world.getServer().getOverworld()) {
            return false;
        }

        CurseState state = CurseState.get(world);

        if (state.isLifted(templeKey) || state.peek(player.getUuid()) != null) {
            return false;
        }

        BlockPos spot = MummySpots.near(world, player, INITIAL_MIN, INITIAL_MAX, true);

        if (spot == null) {
            return false;
        }

        CurseRecord record = new CurseRecord();
        record.temple = templeKey;
        record.mummyName = MummyNames.forTemple(templeKey);
        record.lastMoveTick = world.getTime();
        state.put(player.getUuid(), record);

        if (!spawnMummy(world, state, record, spot)) {
            state.remove(player.getUuid());
            return false;
        }

        // Vanilla draws a subtitle only while a title is set, so the title stays empty.
        player.networkHandler.sendPacket(new SubtitleS2CPacket(Text.translatableWithFallback(
                "tomb_curses.curse.title",
                "A curse settles on you."
        )));
        player.networkHandler.sendPacket(new TitleS2CPacket(Text.empty()));
        player.sendMessage(Text.translatableWithFallback(
                "tomb_curses.curse.subtitle",
                "%s rises",
                record.mummyName
        ), true);
        CurseAdvancements.grant(player, "cursed");
        return true;
    }

    public static boolean lift(ServerWorld overworld, UUID player) {
        CurseRecord record = CurseState.get(overworld).remove(player);

        if (record == null) {
            return false;
        }

        crumbleLoaded(overworld, record.mummy);
        return true;
    }

    public static void tick(ServerWorld world) {
        crumbleStale(world);
        restatConverted(world);

        if (world.getRegistryKey() != World.OVERWORLD || world.getTime() % TICK_INTERVAL != 0) {
            return;
        }

        if (world.getDifficulty() == Difficulty.PEACEFUL) {
            return;
        }

        CurseState state = CurseState.get(world);
        for (Map.Entry<UUID, CurseRecord> entry : state.entries()) {
            ServerPlayerEntity player = world.getServer().getPlayerManager().getPlayer(entry.getKey());

            if (player == null || player.getServerWorld() != world || player.isCreative() || player.isSpectator()) {
                continue;
            }

            stalk(world, state, player, entry.getValue());
        }
    }

    public static void onEntityLoad(Entity entity, ServerWorld world) {
        if (!isMummy(entity)) {
            return;
        }

        if (world.getRegistryKey() != World.OVERWORLD) {
            STALE_MUMMIES.computeIfAbsent(world, key -> new ArrayList<>()).add(entity.getUuid());
            return;
        }

        if (CurseState.get(world.getServer().getOverworld()).playerOfMummy(entity.getUuid()) == null) {
            STALE_MUMMIES.computeIfAbsent(world, key -> new ArrayList<>()).add(entity.getUuid());
        }
    }

    public static void onConversion(Entity previous, Entity converted) {
        if (!isMummy(previous) || !(converted instanceof ZombieEntity successor)) {
            return;
        }

        if (!(previous.getWorld() instanceof ServerWorld world)) {
            return;
        }

        CurseState state = CurseState.get(world.getServer().getOverworld());
        UUID playerId = state.playerOfMummy(previous.getUuid());
        CurseRecord record = playerId == null ? null : state.peek(playerId);

        if (record == null) {
            return;
        }

        successor.setCustomName(previous.getCustomName());
        successor.addCommandTag(MummyFactory.MUMMY_TAG);
        MummyFactory.copyEffects((LivingEntity) previous, successor);
        record.mummy = successor.getUuid();
        state.markDirty();
        // Fabric sets zombie attributes after this event, so stats are reapplied next tick.
        CONVERTED_MUMMIES.computeIfAbsent(world, w -> new HashMap<>())
                .put(successor.getUuid(), ((LivingEntity) previous).getHealth());
    }

    public static void onDeath(LivingEntity entity) {
        if (!(entity.getWorld() instanceof ServerWorld world)) {
            return;
        }

        ServerWorld overworld = world.getServer().getOverworld();

        if (entity instanceof ServerPlayerEntity player) {
            onPlayerDeath(overworld, player);
        } else if (isMummy(entity)) {
            onMummyDeath(overworld, (MobEntity) entity);
        }
    }

    private static boolean isMummy(@Nullable Entity entity) {
        return entity instanceof MobEntity && entity.getCommandTags().contains(MummyFactory.MUMMY_TAG);
    }

    private static void restatConverted(ServerWorld world) {
        Map<UUID, Float> converted = CONVERTED_MUMMIES.remove(world);

        if (converted == null) {
            return;
        }

        converted.forEach((id, health) -> {
            if (world.getEntity(id) instanceof MobEntity mummy && mummy.isAlive()) {
                MummyFactory.applyStats(mummy);
                mummy.setHealth(Math.min(health, mummy.getMaxHealth()));
            }
        });
    }

    private static void crumbleStale(ServerWorld world) {
        List<UUID> ids = STALE_MUMMIES.remove(world);

        if (ids == null) {
            return;
        }

        for (UUID id : ids) {
            if (world.getEntity(id) instanceof MobEntity mummy) {
                crumble(mummy);
            }
        }
    }

    private static void onPlayerDeath(ServerWorld overworld, ServerPlayerEntity player) {
        if (!TombCursesConfig.get().endsOnPlayerDeath) {
            return;
        }

        lift(overworld, player.getUuid());
    }

    private static void onMummyDeath(ServerWorld overworld, MobEntity mummy) {
        CurseState state = CurseState.get(overworld);
        UUID playerId = state.playerOfMummy(mummy.getUuid());

        if (playerId == null) {
            return;
        }

        CurseRecord lifted = state.remove(playerId);

        if (lifted != null) {
            state.markLifted(lifted.temple);
        }

        ServerPlayerEntity player = overworld.getServer().getPlayerManager().getPlayer(playerId);

        if (player == null) {
            return;
        }

        player.networkHandler.sendPacket(new SubtitleS2CPacket(Text.translatableWithFallback(
                "tomb_curses.lifted.title",
                "The curse is lifted."
        )));
        player.networkHandler.sendPacket(new TitleS2CPacket(Text.empty()));
        CurseAdvancements.grant(player, "curse_lifted");
    }

    private static void stalk(ServerWorld world, CurseState state, ServerPlayerEntity player, CurseRecord record) {
        TombCursesConfig config = TombCursesConfig.get();
        MobEntity mummy = loadedMummy(world, record);
        long relocateTicks = config.relocateSeconds * 20L;
        boolean stuck = mummy != null && trackIdle(world, state, player, mummy, record, relocateTicks);
        double stalkSquared = (double) config.stalkDistance * config.stalkDistance;

        if (mummy != null && !stuck && mummy.squaredDistanceTo(player) <= stalkSquared) {
            retarget(mummy, player);
            return;
        }

        if (!stuck && world.getTime() - record.lastMoveTick < relocateTicks) {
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

        if (mummy != null && world.getEntity(record.mummy) instanceof MobEntity risen) {
            risen.clearStatusEffects();
            MummyFactory.copyEffects(mummy, risen);

            if (health > 0.0f) {
                risen.setHealth(Math.min(health, risen.getMaxHealth()));
            }
        }

        crumbleLoaded(world, previous);
        record.lastMoveTick = world.getTime();
        record.idleSince = 0;
        state.markDirty();
    }

    private static boolean trackIdle(
            ServerWorld world,
            CurseState state,
            ServerPlayerEntity player,
            MobEntity mummy,
            CurseRecord record,
            long relocateTicks
    ) {
        boolean idle = mummy.squaredDistanceTo(player) > IDLE_DISTANCE * IDLE_DISTANCE
                && mummy.getNavigation().isIdle();

        if (!idle) {
            if (record.idleSince != 0) {
                record.idleSince = 0;
                state.markDirty();
            }

            return false;
        }

        if (record.idleSince == 0) {
            record.idleSince = world.getTime();
            state.markDirty();
            return false;
        }

        return world.getTime() - record.idleSince >= relocateTicks;
    }

    private static void announceArrival(ServerWorld world, Entity mummy) {
        sandBurst(world, mummy, 40);
        world.playSound(
                null,
                mummy.getX(),
                mummy.getY(),
                mummy.getZ(),
                SoundEvents.ENTITY_HUSK_AMBIENT,
                SoundCategory.HOSTILE,
                1.5f,
                0.6f
        );
    }

    private static void retarget(MobEntity mummy, ServerPlayerEntity player) {
        LivingEntity target = mummy.getTarget();

        if (target == null || (target != player && mummy.squaredDistanceTo(player) <= RETARGET_DISTANCE * RETARGET_DISTANCE)) {
            mummy.setTarget(player);
        }
    }

    @Nullable
    private static MobEntity loadedMummy(ServerWorld world, CurseRecord record) {
        if (record.mummy == null) {
            return null;
        }

        Entity entity = world.getEntity(record.mummy);
        return entity instanceof MobEntity mummy && mummy.isAlive() ? mummy : null;
    }

    private static boolean spawnMummy(ServerWorld world, CurseState state, CurseRecord record, BlockPos spot) {
        MobEntity mummy = MummyFactory.create(world, spot, record.mummyName);

        if (mummy == null) {
            return false;
        }

        UUID previous = record.mummy;
        // The entity load hook runs inside spawnEntity and needs the owner already stored.
        record.mummy = mummy.getUuid();

        if (!world.spawnEntity(mummy)) {
            record.mummy = previous;
            return false;
        }

        state.markDirty();
        announceArrival(world, mummy);
        return true;
    }

    private static void crumbleLoaded(ServerWorld world, @Nullable UUID mummyId) {
        if (mummyId == null) {
            return;
        }

        if (world.getEntity(mummyId) instanceof MobEntity mummy) {
            crumble(mummy);
        }
    }

    private static void crumble(MobEntity mummy) {
        if (mummy.getWorld() instanceof ServerWorld world) {
            sandBurst(world, mummy, 30);
        }

        mummy.discard();
    }

    private static void sandBurst(ServerWorld world, Entity at, int count) {
        world.spawnParticles(
                new BlockStateParticleEffect(ParticleTypes.BLOCK, Blocks.SAND.getDefaultState()),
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
