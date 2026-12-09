package com.lion.zombiesieges.siege;

import com.lion.zombiesieges.advancement.Advancements;
import com.lion.zombiesieges.config.ZombieSiegesConfig;
import com.lion.zombiesieges.mixin.MobEntityAccessor;
import it.unimi.dsi.fastutil.ints.IntArrayList;
import it.unimi.dsi.fastutil.ints.IntList;
import net.minecraft.block.Block;
import net.minecraft.block.BellBlock;
import net.minecraft.component.DataComponentTypes;
import net.minecraft.component.type.FireworkExplosionComponent;
import net.minecraft.component.type.FireworksComponent;
import net.minecraft.entity.Entity;
import net.minecraft.entity.EntityData;
import net.minecraft.entity.EntityType;
import net.minecraft.entity.ExperienceOrbEntity;
import net.minecraft.entity.SpawnReason;
import net.minecraft.entity.boss.BossBar;
import net.minecraft.entity.boss.ServerBossBar;
import net.minecraft.entity.mob.HostileEntity;
import net.minecraft.entity.mob.MobEntity;
import net.minecraft.entity.mob.ZombieEntity;
import net.minecraft.entity.projectile.FireworkRocketEntity;
import net.minecraft.item.ItemStack;
import net.minecraft.item.Items;
import net.minecraft.loot.LootTable;
import net.minecraft.loot.context.LootContextParameterSet;
import net.minecraft.loot.context.LootContextParameters;
import net.minecraft.loot.context.LootContextTypes;
import net.minecraft.nbt.NbtCompound;
import net.minecraft.nbt.NbtElement;
import net.minecraft.nbt.NbtList;
import net.minecraft.registry.RegistryKey;
import net.minecraft.registry.RegistryKeys;
import net.minecraft.server.network.ServerPlayerEntity;
import net.minecraft.server.world.ServerWorld;
import net.minecraft.sound.SoundCategory;
import net.minecraft.sound.SoundEvents;
import net.minecraft.structure.StructureStart;
import net.minecraft.text.Text;
import net.minecraft.util.DyeColor;
import net.minecraft.util.Identifier;
import net.minecraft.util.math.BlockBox;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.ChunkPos;
import net.minecraft.util.math.ChunkSectionPos;
import net.minecraft.util.math.MathHelper;
import net.minecraft.util.math.Vec3d;
import net.minecraft.world.Difficulty;
import net.minecraft.world.Heightmap;

import java.util.ArrayList;
import java.util.HashSet;
import java.util.Iterator;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Set;
import java.util.UUID;

final class Siege {
    private static final Identifier LOOT_TABLE_ID = Identifier.of("zombie_sieges", "gameplay/siege_reward");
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

    private ServerBossBar bossBar;
    private BlockBox villageBox;
    private boolean villageBoxResolved;

    private Siege(BlockPos center, BlockPos origin, int wavesTotal, int zombiesPerWaveTotal, long startTick) {
        this.center = center;
        this.origin = origin;
        this.wavesTotal = wavesTotal;
        this.zombiesPerWaveTotal = zombiesPerWaveTotal;
        this.startTick = startTick;
    }

    static Siege start(ServerWorld world, BlockPos center, BlockPos origin, ZombieSiegesConfig config) {
        Siege siege = new Siege(center, origin, config.waves, config.zombiesPerWave, world.getTime());
        siege.ringBell(world, config);
        return siege;
    }

    boolean tick(ServerWorld world, ZombieSiegesConfig config) {
        long currentTick = world.getTime();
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

            victoryFireworksRemaining = FIREWORK_MIN_COUNT + world.random.nextInt(FIREWORK_MAX_COUNT - FIREWORK_MIN_COUNT + 1);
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
    private boolean tickVictoryFireworks(ServerWorld world, ZombieSiegesConfig config) {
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

    private void launchVictoryFirework(ServerWorld world) {
        BlockPos launchPos = center.up();
        ItemStack stack = new ItemStack(Items.FIREWORK_ROCKET);
        stack.set(DataComponentTypes.FIREWORKS, new FireworksComponent(1, List.of(randomExplosion(world))));
        FireworkRocketEntity rocket = new FireworkRocketEntity(
                world,
                launchPos.getX() + 0.5,
                launchPos.getY(),
                launchPos.getZ() + 0.5,
                stack
        );
        world.spawnEntity(rocket);
    }

    private static FireworkExplosionComponent randomExplosion(ServerWorld world) {
        FireworkExplosionComponent.Type shape = FireworkExplosionComponent.Type.byId(
                FIREWORK_SHAPES[world.random.nextInt(FIREWORK_SHAPES.length)]);
        IntList colors = new IntArrayList(pickVillageColors(world));
        IntList fadeColors = world.random.nextBoolean() ? new IntArrayList(pickVillageColors(world)) : IntList.of();
        return new FireworkExplosionComponent(shape, colors, fadeColors, false, false);
    }

    private static int[] pickVillageColors(ServerWorld world) {
        int count = 1 + world.random.nextInt(2);
        int[] colors = new int[count];
        for (int i = 0; i < count; i++) {
            colors[i] = VILLAGE_FIREWORK_COLORS[world.random.nextInt(VILLAGE_FIREWORK_COLORS.length)].getFireworkColor();
        }
        return colors;
    }

    Set<UUID> collectStranded() {
        return strandedOnStop;
    }

    Set<UUID> forceStop(ServerWorld world) {
        refreshZombies(world);
        Set<UUID> unresolved = clearPersistence(world);
        cleanupBossBar();
        return unresolved;
    }

    private void refreshZombies(ServerWorld world) {
        Iterator<TrackedZombie> iterator = zombies.iterator();
        while (iterator.hasNext()) {
            TrackedZombie zombie = iterator.next();
            Entity entity = world.getEntity(zombie.id);

            if (entity != null) {
                zombie.lastPos = entity.getBlockPos();

                if (!entity.isAlive()) {
                    iterator.remove();
                }
            } else if (world.isChunkLoaded(ChunkPos.toLong(zombie.lastPos))) {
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

    private void trySpawn(ServerWorld world, ZombieSiegesConfig config) {
        if (spawnedInWave >= zombiesPerWaveTotal) {
            return;
        }

        if (spawnCooldown > 0) {
            spawnCooldown--;
            return;
        }

        spawnCooldown = SPAWN_INTERVAL_TICKS;
        Vec3d spawnPos = findSpawnVector(world, origin);

        if (spawnPos == null) {
            if (world.getDifficulty() != Difficulty.PEACEFUL && isChunkReady(world, origin.getX(), origin.getZ())) {
                countSpawnAttempt(world);
            }

            return;
        }

        BlockPos spawnBlockPos = BlockPos.ofFloored(spawnPos);
        ZombieEntity zombie = new ZombieEntity(world);
        zombie.refreshPositionAndAngles(spawnPos.x, spawnPos.y, spawnPos.z, world.random.nextFloat() * 360.0F, 0.0F);
        EntityData entityData = new ZombieEntity.ZombieData(ZombieEntity.shouldBeBaby(world.random), false);
        zombie.initialize(world, world.getLocalDifficulty(spawnBlockPos), SpawnReason.EVENT, entityData);
        zombie.setPersistent();
        world.spawnEntityAndPassengers(zombie);
        zombies.add(new TrackedZombie(zombie.getUuid(), waveIndex, zombie.getBlockPos()));
        anyZombieSpawned = true;
        countSpawnAttempt(world);
    }

    private void countSpawnAttempt(ServerWorld world) {
        spawnedInWave++;

        if (spawnedInWave >= zombiesPerWaveTotal) {
            waveSpawnFinishedTick = world.getTime();
        }
    }

    static boolean hasSpawnVector(ServerWorld world, BlockPos pos) {
        return findSpawnVector(world, pos) != null;
    }

    private static Vec3d findSpawnVector(ServerWorld world, BlockPos pos) {
        for (int i = 0; i < SPAWN_ATTEMPTS; i++) {
            int x = pos.getX() + world.random.nextInt(2 * SPAWN_SEARCH_RADIUS) - SPAWN_SEARCH_RADIUS;
            int z = pos.getZ() + world.random.nextInt(2 * SPAWN_SEARCH_RADIUS) - SPAWN_SEARCH_RADIUS;

            if (!isChunkReady(world, x, z)) {
                continue;
            }

            int y = world.getTopY(Heightmap.Type.WORLD_SURFACE, x, z);
            BlockPos candidate = new BlockPos(x, y, z);

            if (world.isNearOccupiedPointOfInterest(candidate)
                    && HostileEntity.canSpawnInDark(EntityType.ZOMBIE, world, SpawnReason.EVENT, candidate, world.random)) {
                return Vec3d.ofBottomCenter(candidate);
            }
        }
        return null;
    }

    private static boolean isChunkReady(ServerWorld world, int blockX, int blockZ) {
        return world.getChunkManager().getWorldChunk(
                ChunkSectionPos.getSectionCoord(blockX),
                ChunkSectionPos.getSectionCoord(blockZ)
        ) != null;
    }

    private void marchIfDue(ServerWorld world, long currentTick) {
        if (currentTick % MARCH_INTERVAL_TICKS != 0) {
            return;
        }

        if (!isBellAtCenter(world)) {
            return;
        }

        for (TrackedZombie zombie : zombies) {
            Entity entity = world.getEntity(zombie.id);

            if (entity instanceof MobEntity mob && mob.getTarget() == null) {
                mob.getNavigation().startMovingTo(center.getX() + 0.5, center.getY(), center.getZ() + 0.5, 1.0);
            }
        }
    }

    private void maybeAdvanceWave(ServerWorld world, ZombieSiegesConfig config, long currentTick) {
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

    private void ringBell(ServerWorld world, ZombieSiegesConfig config) {
        if (!config.ringBell) {
            return;
        }

        if (isBellAtCenter(world)) {
            ((BellBlock) world.getBlockState(center).getBlock()).ring(null, world, center, null);
            return;
        }

        world.playSound(null, center, SoundEvents.BLOCK_BELL_USE, SoundCategory.BLOCKS, 2.0F, 1.0F);
    }

    private boolean isBellAtCenter(ServerWorld world) {
        return isChunkReady(world, center.getX(), center.getZ())
                && world.getBlockState(center).getBlock() instanceof BellBlock;
    }

    private void updateBossBarAudience(ServerWorld world, ZombieSiegesConfig config, long currentTick) {
        if (currentTick % BOSS_BAR_REFRESH_TICKS != 0) {
            return;
        }

        if (config.bossBar && bossBar == null) {
            bossBar = new ServerBossBar(waveTitle(), BossBar.Color.RED, BossBar.Style.NOTCHED_10);
        }

        BlockBox area = findVillageBox(world);
        Set<UUID> inRange = new HashSet<>();
        for (ServerPlayerEntity player : world.getPlayers()) {
            if (!player.isAlive() || !isInSiegeArea(player.getBlockPos(), area)) {
                continue;
            }

            inRange.add(player.getUuid());
            participants.add(player.getUuid());

            if (bossBar != null) {
                bossBar.addPlayer(player);
            }
        }

        if (bossBar != null) {
            for (ServerPlayerEntity viewer : List.copyOf(bossBar.getPlayers())) {
                if (!inRange.contains(viewer.getUuid())) {
                    bossBar.removePlayer(viewer);
                }
            }
        }
    }

    private BlockBox findVillageBox(ServerWorld world) {
        if (!villageBoxResolved && isChunkReady(world, center.getX(), center.getZ())) {
            StructureStart village = SiegeManager.findVillage(world, center);
            villageBox = village != null ? village.getBoundingBox() : null;
            villageBoxResolved = true;
        }
        return villageBox;
    }

    private boolean isInSiegeArea(BlockPos pos, BlockBox box) {
        if (box == null) {
            return pos.isWithinDistance(center, BOSS_BAR_RADIUS);
        }

        return pos.getX() >= box.getMinX() && pos.getX() <= box.getMaxX()
                && pos.getZ() >= box.getMinZ() && pos.getZ() <= box.getMaxZ();
    }

    private void updateBossBarProgress(int alive, long spawnedTotal, long totalZombies) {
        if (bossBar == null) {
            return;
        }

        bossBar.setName(waveTitle());
        long notYetSpawned = Math.max(0, totalZombies - spawnedTotal);
        float progress = totalZombies <= 0 ? 0.0F
                : MathHelper.clamp((alive + notYetSpawned) / (float) totalZombies, 0.0F, 1.0F);
        bossBar.setPercent(progress);
    }

    private Text waveTitle() {
        int shown = Math.min(waveIndex + 1, wavesTotal);
        return Text.translatableWithFallback(
                "zombie_sieges.bossbar.siege",
                "Zombie Siege: wave %s/%s",
                shown,
                wavesTotal
        );
    }

    private void cleanupBossBar() {
        if (bossBar != null) {
            bossBar.clearPlayers();
            bossBar = null;
        }
    }

    private void reward(ServerWorld world, ZombieSiegesConfig config) {
        LootTable table = world.getServer().getReloadableRegistries()
                .getLootTable(RegistryKey.of(RegistryKeys.LOOT_TABLE, LOOT_TABLE_ID));
        LootContextParameterSet params = new LootContextParameterSet.Builder(world)
                .add(LootContextParameters.ORIGIN, Vec3d.ofCenter(center))
                .build(LootContextTypes.CHEST);
        BlockPos dropPos = center.up();
        for (ServerPlayerEntity player : List.copyOf(world.getPlayers())) {
            if (!participants.contains(player.getUuid())) {
                continue;
            }

            for (int roll = 0; roll < wavesTotal; roll++) {
                for (ItemStack stack : table.generateLoot(params)) {
                    Block.dropStack(world, dropPos, stack);
                }
            }
            ExperienceOrbEntity.spawn(world, Vec3d.ofCenter(dropPos), config.xpPerPlayer);
            player.sendMessage(
                    Text.translatableWithFallback(
                            "zombie_sieges.message.siege_won",
                            "The village held. The siege is over."
                    ),
                    false
            );
            Advancements.grant(player, "hold_the_line");
        }
    }

    /// Zombies in unloaded chunks cannot be reached here; their UUID goes back to the caller.
    private Set<UUID> clearPersistence(ServerWorld world) {
        Set<UUID> unresolved = new LinkedHashSet<>();
        for (TrackedZombie zombie : zombies) {
            Entity entity = world.getEntity(zombie.id);

            if (entity instanceof MobEntity mob) {
                ((MobEntityAccessor) mob).zombiesieges$setPersistent(false);
            } else {
                unresolved.add(zombie.id);
            }
        }
        return unresolved;
    }

    NbtCompound writeNbt(NbtCompound nbt) {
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
        NbtList zombieList = new NbtList();
        for (TrackedZombie zombie : zombies) {
            NbtCompound entry = blockPosToNbt(zombie.lastPos);
            entry.putUuid("Id", zombie.id);
            entry.putInt("Wave", zombie.wave);
            zombieList.add(entry);
        }
        nbt.put("Zombies", zombieList);
        NbtList participantList = new NbtList();
        for (UUID uuid : participants) {
            NbtCompound entry = new NbtCompound();
            entry.putUuid("Id", uuid);
            participantList.add(entry);
        }
        nbt.put("Participants", participantList);
        return nbt;
    }

    static Siege fromNbt(NbtCompound nbt) {
        BlockPos center = blockPosFromNbt(nbt.getCompound("Center"));
        BlockPos origin = blockPosFromNbt(nbt.getCompound("Origin"));
        int wavesTotal = Math.max(1, nbt.getInt("WavesTotal"));
        int zombiesPerWaveTotal = Math.max(1, nbt.getInt("ZombiesPerWaveTotal"));
        long startTick = nbt.getLong("StartTick");
        Siege siege = new Siege(center, origin, wavesTotal, zombiesPerWaveTotal, startTick);
        siege.waveIndex = nbt.getInt("WaveIndex");
        siege.spawnedInWave = nbt.getInt("SpawnedInWave");
        siege.spawnCooldown = nbt.getInt("SpawnCooldown");
        siege.waveSpawnFinishedTick = nbt.contains("WaveSpawnFinishedTick") ? nbt.getLong("WaveSpawnFinishedTick") : -1;
        siege.victoryFireworksRemaining = nbt.contains("VictoryFireworksRemaining") ? nbt.getInt("VictoryFireworksRemaining") : -1;
        siege.victoryFireworksCooldown = nbt.getInt("VictoryFireworksCooldown");
        NbtList zombieList = nbt.getList("Zombies", NbtElement.COMPOUND_TYPE);
        for (int i = 0; i < zombieList.size(); i++) {
            NbtCompound entry = zombieList.getCompound(i);

            if (!entry.containsUuid("Id")) {
                continue;
            }

            siege.zombies.add(new TrackedZombie(entry.getUuid("Id"), entry.getInt("Wave"), blockPosFromNbt(entry)));
        }
        siege.anyZombieSpawned = nbt.contains("AnyZombieSpawned")
                ? nbt.getBoolean("AnyZombieSpawned")
                : siege.waveIndex > 0 || siege.spawnedInWave > 0 || !siege.zombies.isEmpty();
        NbtList participantList = nbt.getList("Participants", NbtElement.COMPOUND_TYPE);
        for (int i = 0; i < participantList.size(); i++) {
            NbtCompound entry = participantList.getCompound(i);

            if (!entry.containsUuid("Id")) {
                continue;
            }

            siege.participants.add(entry.getUuid("Id"));
        }
        return siege;
    }

    /// Writes the X/Y/Z compound that existing save files hold. `NbtHelper.fromBlockPos` writes an int array.
    private static NbtCompound blockPosToNbt(BlockPos pos) {
        NbtCompound nbt = new NbtCompound();
        nbt.putInt("X", pos.getX());
        nbt.putInt("Y", pos.getY());
        nbt.putInt("Z", pos.getZ());
        return nbt;
    }

    private static BlockPos blockPosFromNbt(NbtCompound nbt) {
        return new BlockPos(nbt.getInt("X"), nbt.getInt("Y"), nbt.getInt("Z"));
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
