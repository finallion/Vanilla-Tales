package com.lion.zombiesieges.siege;

import com.lion.zombiesieges.advancement.Advancements;
import com.lion.zombiesieges.config.ZombieSiegesConfig;
import com.lion.zombiesieges.mixin.MobEntityAccessor;
import it.unimi.dsi.fastutil.ints.IntArrayList;
import it.unimi.dsi.fastutil.ints.IntList;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.Iterator;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;
import net.minecraft.core.BlockPos;
import net.minecraft.core.SectionPos;
import net.minecraft.core.UUIDUtil;
import net.minecraft.core.component.DataComponents;
import net.minecraft.core.registries.Registries;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.level.ServerBossEvent;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.Mth;
import net.minecraft.world.BossEvent;
import net.minecraft.world.Difficulty;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntitySpawnReason;
import net.minecraft.world.entity.EntityTypes;
import net.minecraft.world.entity.ExperienceOrb;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.SpawnGroupData;
import net.minecraft.world.entity.monster.Monster;
import net.minecraft.world.entity.monster.zombie.Zombie;
import net.minecraft.world.entity.projectile.FireworkRocketEntity;
import net.minecraft.world.item.DyeColor;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.component.FireworkExplosion;
import net.minecraft.world.item.component.Fireworks;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.block.BellBlock;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.level.levelgen.structure.BoundingBox;
import net.minecraft.world.level.levelgen.structure.StructureStart;
import net.minecraft.world.level.storage.loot.LootParams;
import net.minecraft.world.level.storage.loot.LootTable;
import net.minecraft.world.level.storage.loot.parameters.LootContextParamSets;
import net.minecraft.world.level.storage.loot.parameters.LootContextParams;
import net.minecraft.world.phys.Vec3;

final class Siege {
    private static final Identifier LOOT_TABLE_ID = Identifier.fromNamespaceAndPath("zombie_sieges", "gameplay/siege_reward");
    private static final int SPAWN_INTERVAL_TICKS = 5;
    private static final int MARCH_INTERVAL_TICKS = 40;
    private static final int BOSS_BAR_REFRESH_TICKS = 20;
    private static final int BOSS_BAR_RADIUS = 128;
    private static final long TIMEOUT_TICKS = 24000L;
    private static final int SPAWN_SEARCH_RADIUS = 8;
    private static final int SPAWN_ATTEMPTS = 10;
    private static final int FIREWORK_MIN_COUNT = 3;
    private static final int FIREWORK_MAX_COUNT = 5;
    private static final int FIREWORK_INTERVAL_TICKS = 15;
    private static final byte[] FIREWORK_SHAPES = {0, 1, 2, 4};
    private static final DyeColor[] VILLAGE_FIREWORK_COLORS =
            {DyeColor.YELLOW, DyeColor.ORANGE, DyeColor.WHITE, DyeColor.BLUE, DyeColor.GREEN};

    private final BlockPos center;
    private final BlockPos origin;
    private final int wavesTotal;
    private final int zombiesPerWaveTotal;
    private final long startTick;

    private int waveIndex;
    private int spawnedInWave;
    private int spawnCooldown;
    private long waveSpawnFinishedTick = -1;
    private int victoryFireworksRemaining = -1;
    private int victoryFireworksCooldown;
    private boolean anyZombieSpawned;
    private final List<TrackedZombie> zombies = new ArrayList<>();
    private final Set<UUID> participants = new LinkedHashSet<>();
    private Set<UUID> strandedOnStop = Set.of();

    private ServerBossEvent bossBar;
    private BoundingBox villageBox;
    private boolean villageBoxResolved;

    private Siege(BlockPos center, BlockPos origin, int wavesTotal, int zombiesPerWaveTotal, long startTick) {
        this.center = center;
        this.origin = origin;
        this.wavesTotal = wavesTotal;
        this.zombiesPerWaveTotal = zombiesPerWaveTotal;
        this.startTick = startTick;
    }

    static Siege start(ServerLevel world, BlockPos center, BlockPos origin, ZombieSiegesConfig config) {
        Siege siege = new Siege(center, origin, config.waves, config.zombiesPerWave, world.getGameTime());
        siege.ringBell(world, config);
        return siege;
    }

    boolean tick(ServerLevel world, ZombieSiegesConfig config) {
        long currentTick = world.getGameTime();
        refreshZombies(world);
        trySpawn(world, config);
        marchIfDue(world, currentTick);
        maybeAdvanceWave(world, config, currentTick);
        updateBossBarAudience(world, config, currentTick);

        int alive = countAlive();
        long totalZombies = (long) wavesTotal * zombiesPerWaveTotal;
        long spawnedTotal = (long) waveIndex * zombiesPerWaveTotal + spawnedInWave;
        updateBossBarProgress(alive, spawnedTotal, totalZombies);

        if (victoryFireworksRemaining >= 0) {
            return tickVictoryFireworks(world, config);
        }

        if (spawnedTotal >= totalZombies && alive == 0) {
            if (!anyZombieSpawned) {
                strandedOnStop = forceStop(world);
                return true;
            }

            victoryFireworksRemaining = FIREWORK_MIN_COUNT + world.getRandom().nextInt(FIREWORK_MAX_COUNT - FIREWORK_MIN_COUNT + 1);
            victoryFireworksCooldown = 0;
            return false;
        }

        if (currentTick - startTick >= TIMEOUT_TICKS) {
            strandedOnStop = forceStop(world);
            return true;
        }

        return false;
    }

    /// Spaces the victory show over a few seconds, then hands out the reward.
    private boolean tickVictoryFireworks(ServerLevel world, ZombieSiegesConfig config) {
        if (victoryFireworksRemaining == 0) {
            reward(world, config);
            cleanupBossBar();
            return true;
        }

        if (victoryFireworksCooldown > 0) {
            victoryFireworksCooldown--;
            return false;
        }

        launchVictoryFirework(world);
        victoryFireworksRemaining--;
        victoryFireworksCooldown = FIREWORK_INTERVAL_TICKS;
        return false;
    }

    private void launchVictoryFirework(ServerLevel world) {
        BlockPos launchPos = center.above();
        ItemStack stack = new ItemStack(Items.FIREWORK_ROCKET);
        stack.set(DataComponents.FIREWORKS, new Fireworks(1, List.of(randomExplosion(world))));
        FireworkRocketEntity rocket = new FireworkRocketEntity(
                world,
                launchPos.getX() + 0.5,
                launchPos.getY(),
                launchPos.getZ() + 0.5,
                stack
        );
        world.addFreshEntity(rocket);
    }

    private static FireworkExplosion randomExplosion(ServerLevel world) {
        FireworkExplosion.Shape shape = FireworkExplosion.Shape.byId(
                FIREWORK_SHAPES[world.getRandom().nextInt(FIREWORK_SHAPES.length)]);
        IntList colors = new IntArrayList(pickVillageColors(world));
        IntList fadeColors = world.getRandom().nextBoolean() ? new IntArrayList(pickVillageColors(world)) : IntList.of();
        return new FireworkExplosion(shape, colors, fadeColors, false, false);
    }

    private static int[] pickVillageColors(ServerLevel world) {
        int count = 1 + world.getRandom().nextInt(2);
        int[] colors = new int[count];
        for (int i = 0; i < count; i++) {
            colors[i] = VILLAGE_FIREWORK_COLORS[world.getRandom().nextInt(VILLAGE_FIREWORK_COLORS.length)].getFireworkColor();
        }
        return colors;
    }

    Set<UUID> collectStranded() {
        return strandedOnStop;
    }

    Set<UUID> forceStop(ServerLevel world) {
        refreshZombies(world);
        Set<UUID> unresolved = clearPersistence(world);
        cleanupBossBar();
        return unresolved;
    }

    private void refreshZombies(ServerLevel world) {
        Iterator<TrackedZombie> iterator = zombies.iterator();
        while (iterator.hasNext()) {
            TrackedZombie zombie = iterator.next();
            Entity entity = world.getEntity(zombie.id);

            if (entity != null) {
                zombie.lastPos = entity.blockPosition();

                if (!entity.isAlive()) {
                    iterator.remove();
                }
            } else if (world.areEntitiesLoaded(ChunkPos.pack(zombie.lastPos))) {
                iterator.remove();
            }
        }
    }

    private int countAlive() {
        return zombies.size();
    }

    private int countAliveInWave(int wave) {
        int count = 0;
        for (TrackedZombie zombie : zombies) {
            if (zombie.wave == wave) {
                count++;
            }
        }
        return count;
    }

    private void trySpawn(ServerLevel world, ZombieSiegesConfig config) {
        if (spawnedInWave >= zombiesPerWaveTotal) {
            return;
        }

        if (spawnCooldown > 0) {
            spawnCooldown--;
            return;
        }

        spawnCooldown = SPAWN_INTERVAL_TICKS;
        Vec3 spawnPos = findSpawnVector(world, origin);

        if (spawnPos == null) {
            if (world.getDifficulty() != Difficulty.PEACEFUL && isChunkReady(world, origin.getX(), origin.getZ())) {
                countSpawnAttempt(world);
            }

            return;
        }

        BlockPos spawnBlockPos = BlockPos.containing(spawnPos);
        Zombie zombie = new Zombie(world);
        zombie.snapTo(spawnPos.x, spawnPos.y, spawnPos.z, world.getRandom().nextFloat() * 360.0F, 0.0F);
        SpawnGroupData entityData = new Zombie.ZombieGroupData(Zombie.getSpawnAsBabyOdds(world.getRandom()), false);
        zombie.finalizeSpawn(world, world.getCurrentDifficultyAt(spawnBlockPos), EntitySpawnReason.EVENT, entityData);
        zombie.setPersistenceRequired();
        world.addFreshEntityWithPassengers(zombie);
        zombies.add(new TrackedZombie(zombie.getUUID(), waveIndex, zombie.blockPosition()));
        anyZombieSpawned = true;
        countSpawnAttempt(world);
    }

    private void countSpawnAttempt(ServerLevel world) {
        spawnedInWave++;

        if (spawnedInWave >= zombiesPerWaveTotal) {
            waveSpawnFinishedTick = world.getGameTime();
        }
    }

    static boolean hasSpawnVector(ServerLevel world, BlockPos pos) {
        return findSpawnVector(world, pos) != null;
    }

    private static Vec3 findSpawnVector(ServerLevel world, BlockPos pos) {
        for (int i = 0; i < SPAWN_ATTEMPTS; i++) {
            int x = pos.getX() + world.getRandom().nextInt(2 * SPAWN_SEARCH_RADIUS) - SPAWN_SEARCH_RADIUS;
            int z = pos.getZ() + world.getRandom().nextInt(2 * SPAWN_SEARCH_RADIUS) - SPAWN_SEARCH_RADIUS;

            if (!isChunkReady(world, x, z)) {
                continue;
            }

            int y = world.getHeight(Heightmap.Types.WORLD_SURFACE, x, z);
            BlockPos candidate = new BlockPos(x, y, z);

            if (world.isVillage(candidate)
                    && Monster.checkMonsterSpawnRules(EntityTypes.ZOMBIE, world, EntitySpawnReason.EVENT, candidate, world.getRandom())) {
                return Vec3.atBottomCenterOf(candidate);
            }
        }
        return null;
    }

    private static boolean isChunkReady(ServerLevel world, int blockX, int blockZ) {
        return world.getChunkSource().getChunkNow(
                SectionPos.blockToSectionCoord(blockX),
                SectionPos.blockToSectionCoord(blockZ)
        ) != null;
    }

    private void marchIfDue(ServerLevel world, long currentTick) {
        if (currentTick % MARCH_INTERVAL_TICKS != 0) {
            return;
        }

        if (!isBellAtCenter(world)) {
            return;
        }

        for (TrackedZombie zombie : zombies) {
            Entity entity = world.getEntity(zombie.id);

            if (entity instanceof Mob mob && mob.getTarget() == null) {
                mob.getNavigation().moveTo(center.getX() + 0.5, center.getY(), center.getZ() + 0.5, 1.0);
            }
        }
    }

    private void maybeAdvanceWave(ServerLevel world, ZombieSiegesConfig config, long currentTick) {
        if (spawnedInWave < zombiesPerWaveTotal) {
            return;
        }

        if (waveIndex + 1 >= wavesTotal) {
            return;
        }

        int aliveInWave = countAliveInWave(waveIndex);
        boolean thinnedOut = aliveInWave <= zombiesPerWaveTotal * config.nextWaveThreshold;
        boolean timedOut = waveSpawnFinishedTick >= 0
                && currentTick - waveSpawnFinishedTick >= config.nextWaveDelaySeconds * 20L;

        if (!thinnedOut && !timedOut) {
            return;
        }

        waveIndex++;
        spawnedInWave = 0;
        spawnCooldown = 0;
        waveSpawnFinishedTick = -1;
        ringBell(world, config);
    }

    private void ringBell(ServerLevel world, ZombieSiegesConfig config) {
        if (!config.ringBell) {
            return;
        }

        if (isBellAtCenter(world)) {
            ((BellBlock) world.getBlockState(center).getBlock()).attemptToRing(null, world, center, null);
            return;
        }

        world.playSound(null, center, SoundEvents.BELL_BLOCK, SoundSource.BLOCKS, 2.0F, 1.0F);
    }

    private boolean isBellAtCenter(ServerLevel world) {
        return isChunkReady(world, center.getX(), center.getZ())
                && world.getBlockState(center).getBlock() instanceof BellBlock;
    }

    private void updateBossBarAudience(ServerLevel world, ZombieSiegesConfig config, long currentTick) {
        if (currentTick % BOSS_BAR_REFRESH_TICKS != 0) {
            return;
        }

        if (config.bossBar && bossBar == null) {
            bossBar = new ServerBossEvent(UUID.randomUUID(), waveTitle(), BossEvent.BossBarColor.RED, BossEvent.BossBarOverlay.NOTCHED_10);
        }

        BoundingBox area = findVillageBox(world);
        Set<UUID> inRange = new HashSet<>();
        for (ServerPlayer player : world.players()) {
            if (!player.isAlive() || !isInSiegeArea(player.blockPosition(), area)) {
                continue;
            }

            inRange.add(player.getUUID());
            participants.add(player.getUUID());

            if (bossBar != null) {
                bossBar.addPlayer(player);
            }
        }

        if (bossBar != null) {
            for (ServerPlayer viewer : List.copyOf(bossBar.getPlayers())) {
                if (!inRange.contains(viewer.getUUID())) {
                    bossBar.removePlayer(viewer);
                }
            }
        }
    }

    private BoundingBox findVillageBox(ServerLevel world) {
        if (!villageBoxResolved && isChunkReady(world, center.getX(), center.getZ())) {
            StructureStart village = SiegeManager.findVillage(world, center);
            villageBox = village != null ? village.getBoundingBox() : null;
            villageBoxResolved = true;
        }
        return villageBox;
    }

    private boolean isInSiegeArea(BlockPos pos, BoundingBox box) {
        if (box == null) {
            return pos.closerThan(center, BOSS_BAR_RADIUS);
        }

        return pos.getX() >= box.minX() && pos.getX() <= box.maxX()
                && pos.getZ() >= box.minZ() && pos.getZ() <= box.maxZ();
    }

    private void updateBossBarProgress(int alive, long spawnedTotal, long totalZombies) {
        if (bossBar == null) {
            return;
        }

        bossBar.setName(waveTitle());
        long notYetSpawned = Math.max(0, totalZombies - spawnedTotal);
        float progress = totalZombies <= 0 ? 0.0F
                : Mth.clamp((alive + notYetSpawned) / (float) totalZombies, 0.0F, 1.0F);
        bossBar.setProgress(progress);
    }

    private Component waveTitle() {
        int shown = Math.min(waveIndex + 1, wavesTotal);
        return Component.translatableWithFallback(
                "zombie_sieges.bossbar.siege",
                "Zombie Siege: wave %s/%s",
                shown,
                wavesTotal
        );
    }

    private void cleanupBossBar() {
        if (bossBar != null) {
            bossBar.removeAllPlayers();
            bossBar = null;
        }
    }

    private void reward(ServerLevel world, ZombieSiegesConfig config) {
        LootTable table = world.getServer().reloadableRegistries()
                .getLootTable(ResourceKey.create(Registries.LOOT_TABLE, LOOT_TABLE_ID));
        LootParams params = new LootParams.Builder(world)
                .withParameter(LootContextParams.ORIGIN, Vec3.atCenterOf(center))
                .create(LootContextParamSets.CHEST);
        BlockPos dropPos = center.above();
        for (ServerPlayer player : List.copyOf(world.players())) {
            if (!participants.contains(player.getUUID())) {
                continue;
            }

            for (int roll = 0; roll < wavesTotal; roll++) {
                for (ItemStack stack : table.getRandomItems(params)) {
                    Block.popResource(world, dropPos, stack);
                }
            }
            ExperienceOrb.award(world, Vec3.atCenterOf(dropPos), config.xpPerPlayer);
            player.sendSystemMessage(Component.translatableWithFallback(
                    "zombie_sieges.message.siege_won",
                    "The village held. The siege is over."
            ));
            Advancements.grant(player, "hold_the_line");
        }
    }

    /// Zombies in unloaded chunks cannot be reached here; their UUID goes back to the caller.
    private Set<UUID> clearPersistence(ServerLevel world) {
        Set<UUID> unresolved = new LinkedHashSet<>();
        for (TrackedZombie zombie : zombies) {
            Entity entity = world.getEntity(zombie.id);

            if (entity instanceof Mob mob) {
                ((MobEntityAccessor) mob).zombiesieges$setPersistent(false);
            } else {
                unresolved.add(zombie.id);
            }
        }
        return unresolved;
    }

    CompoundTag writeNbt(CompoundTag nbt) {
        nbt.put("Center", blockPosToNbt(center));
        nbt.put("Origin", blockPosToNbt(origin));
        nbt.putInt("WavesTotal", wavesTotal);
        nbt.putInt("ZombiesPerWaveTotal", zombiesPerWaveTotal);
        nbt.putLong("StartTick", startTick);
        nbt.putInt("WaveIndex", waveIndex);
        nbt.putInt("SpawnedInWave", spawnedInWave);
        nbt.putInt("SpawnCooldown", spawnCooldown);
        nbt.putLong("WaveSpawnFinishedTick", waveSpawnFinishedTick);
        nbt.putInt("VictoryFireworksRemaining", victoryFireworksRemaining);
        nbt.putInt("VictoryFireworksCooldown", victoryFireworksCooldown);
        nbt.putBoolean("AnyZombieSpawned", anyZombieSpawned);
        ListTag zombieList = new ListTag();
        for (TrackedZombie zombie : zombies) {
            CompoundTag entry = blockPosToNbt(zombie.lastPos);
            entry.store("Id", UUIDUtil.CODEC, zombie.id);
            entry.putInt("Wave", zombie.wave);
            zombieList.add(entry);
        }
        nbt.put("Zombies", zombieList);
        ListTag participantList = new ListTag();
        for (UUID uuid : participants) {
            CompoundTag entry = new CompoundTag();
            entry.store("Id", UUIDUtil.CODEC, uuid);
            participantList.add(entry);
        }
        nbt.put("Participants", participantList);
        return nbt;
    }

    static Siege fromNbt(CompoundTag nbt) {
        BlockPos center = blockPosFromNbt(nbt.getCompoundOrEmpty("Center"));
        BlockPos origin = blockPosFromNbt(nbt.getCompoundOrEmpty("Origin"));
        int wavesTotal = Math.max(1, nbt.getIntOr("WavesTotal", 0));
        int zombiesPerWaveTotal = Math.max(1, nbt.getIntOr("ZombiesPerWaveTotal", 0));
        long startTick = nbt.getLongOr("StartTick", 0);
        Siege siege = new Siege(center, origin, wavesTotal, zombiesPerWaveTotal, startTick);
        siege.waveIndex = nbt.getIntOr("WaveIndex", 0);
        siege.spawnedInWave = nbt.getIntOr("SpawnedInWave", 0);
        siege.spawnCooldown = nbt.getIntOr("SpawnCooldown", 0);
        siege.waveSpawnFinishedTick = nbt.getLongOr("WaveSpawnFinishedTick", -1);
        siege.victoryFireworksRemaining = nbt.getIntOr("VictoryFireworksRemaining", -1);
        siege.victoryFireworksCooldown = nbt.getIntOr("VictoryFireworksCooldown", 0);
        ListTag zombieList = nbt.getListOrEmpty("Zombies");
        for (int i = 0; i < zombieList.size(); i++) {
            CompoundTag entry = zombieList.getCompoundOrEmpty(i);
            Optional<UUID> id = entry.read("Id", UUIDUtil.CODEC);

            if (id.isEmpty()) {
                continue;
            }

            siege.zombies.add(new TrackedZombie(id.get(), entry.getIntOr("Wave", 0), blockPosFromNbt(entry)));
        }
        siege.anyZombieSpawned = nbt.contains("AnyZombieSpawned")
                ? nbt.getBooleanOr("AnyZombieSpawned", false)
                : siege.waveIndex > 0 || siege.spawnedInWave > 0 || !siege.zombies.isEmpty();
        ListTag participantList = nbt.getListOrEmpty("Participants");
        for (int i = 0; i < participantList.size(); i++) {
            CompoundTag entry = participantList.getCompoundOrEmpty(i);
            entry.read("Id", UUIDUtil.CODEC).ifPresent(siege.participants::add);
        }
        return siege;
    }

    /// Writes the X/Y/Z compound that existing save files hold. `NbtHelper.fromBlockPos` writes an int array.
    private static CompoundTag blockPosToNbt(BlockPos pos) {
        CompoundTag nbt = new CompoundTag();
        nbt.putInt("X", pos.getX());
        nbt.putInt("Y", pos.getY());
        nbt.putInt("Z", pos.getZ());
        return nbt;
    }

    private static BlockPos blockPosFromNbt(CompoundTag nbt) {
        return new BlockPos(nbt.getIntOr("X", 0), nbt.getIntOr("Y", 0), nbt.getIntOr("Z", 0));
    }

    private static final class TrackedZombie {
        final UUID id;
        final int wave;
        BlockPos lastPos;

        TrackedZombie(UUID id, int wave, BlockPos lastPos) {
            this.id = id;
            this.wave = wave;
            this.lastPos = lastPos;
        }
    }
}
