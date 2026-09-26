package com.lion.golempatrol.goal;

import com.lion.golempatrol.village.NaturalVillage;
import com.lion.golempatrol.village.VillageLayout;
import net.minecraft.entity.Entity;
import net.minecraft.entity.ai.brain.MemoryModuleType;
import net.minecraft.entity.ai.goal.Goal;
import net.minecraft.entity.passive.IronGolemEntity;
import net.minecraft.entity.passive.VillagerEntity;
import net.minecraft.server.world.ServerWorld;

import java.util.Comparator;
import java.util.EnumSet;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.WeakHashMap;

public class EscortVillagerGoal extends Goal {
    private record EscortClaim(UUID golemUuid, long expiryTick) {
    }

    private static final class WorldEscorts {
        private final Map<UUID, EscortClaim> claims = new HashMap<>();
        private long nextPruneTick;
    }

    private static final Map<ServerWorld, WorldEscorts> ESCORTED = new WeakHashMap<>();

    private static final double SPEED = 0.7;
    private static final double SEARCH_RANGE = 16.0;
    private static final double SEARCH_RANGE_SQ = SEARCH_RANGE * SEARCH_RANGE;
    private static final double HOME_MIN_DISTANCE_SQ = 4.0 * 4.0;
    private static final double CLOSE_DISTANCE_SQ = 2.0 * 2.0;
    private static final double FAR_DISTANCE_SQ = 3.0 * 3.0;
    private static final double HOME_ARRIVED_DISTANCE_SQ = 2.0 * 2.0;
    private static final int MAX_TICKS = 600;
    private static final int LOOK_INTERVAL = 10;
    private static final int CHECK_INTERVAL = 30;
    private static final int PRUNE_INTERVAL = 200;

    private final IronGolemEntity golem;
    private VillagerEntity target;
    private long startTick;
    private long nextCheckTick;
    private int updateCountdown;

    public EscortVillagerGoal(IronGolemEntity golem) {
        this.golem = golem;
        this.setControls(EnumSet.of(Control.MOVE, Control.LOOK));
    }

    @Override
    public boolean canStart() {
        if (!VillageLayout.hasDayCycle(this.golem.getWorld())) return false;
        if (!isDuskOrNight(this.golem.getWorld().getTimeOfDay())) return false;
        if (!(this.golem.getWorld() instanceof ServerWorld world)) return false;
        long time = world.getTime();
        if (time < this.nextCheckTick) return false;
        this.nextCheckTick = time + CHECK_INTERVAL;
        if (!NaturalVillage.isInside(world, this.golem.getBlockPos())) return false;
        VillagerEntity found = findVillager(world);
        if (found == null) return false;
        if (VillageLayout.findBell(world, this.golem.getBlockPos()) == null) return false;
        this.target = found;
        return true;
    }

    @Override
    public boolean shouldContinue() {
        if (this.target == null || this.target.isRemoved() || !this.target.isAlive()) return false;
        if (!isDuskOrNight(this.golem.getWorld().getTimeOfDay())) return false;
        if (this.golem.getWorld().getTime() - this.startTick > MAX_TICKS) return false;
        return !isHome(this.target);
    }

    @Override
    public void start() {
        this.updateCountdown = 0;
        WaterAvoidance.apply(this.golem);
        if (this.golem.getWorld() instanceof ServerWorld world) {
            this.startTick = world.getTime();
            claims(world).put(this.target.getUuid(), new EscortClaim(this.golem.getUuid(), this.startTick + MAX_TICKS));
        }
    }

    @Override
    public void stop() {
        if (this.target != null && this.golem.getWorld() instanceof ServerWorld world) {
            Map<UUID, EscortClaim> claims = claims(world);
            EscortClaim claim = claims.get(this.target.getUuid());
            if (claim != null && claim.golemUuid().equals(this.golem.getUuid())) {
                claims.remove(this.target.getUuid());
            }
        }
        this.target = null;
        this.golem.getNavigation().stop();
        WaterAvoidance.clear(this.golem);
    }

    @Override
    public void tick() {
        this.golem.getLookControl().lookAt(this.target, 10.0F, this.golem.getMaxLookPitchChange());
        if (--this.updateCountdown > 0) return;
        this.updateCountdown = LOOK_INTERVAL;
        double distanceSq = this.golem.squaredDistanceTo(this.target);
        if (distanceSq > FAR_DISTANCE_SQ) {
            this.golem.getNavigation().startMovingTo(this.target, SPEED);
        } else if (distanceSq < CLOSE_DISTANCE_SQ) {
            this.golem.getNavigation().stop();
        }
    }

    private static boolean isDuskOrNight(long timeOfDay) {
        long time = timeOfDay % 24000;
        return time >= 12000 && time < 23000;
    }

    private boolean isHome(VillagerEntity villager) {
        return villager.getBrain().getOptionalRegisteredMemory(MemoryModuleType.HOME)
            .filter(home -> home.getDimension() == villager.getWorld().getRegistryKey())
            .map(home -> home.getPos().getSquaredDistance(villager.getBlockPos()) <= HOME_ARRIVED_DISTANCE_SQ)
            .orElse(false);
    }

    private VillagerEntity findVillager(ServerWorld world) {
        List<VillagerEntity> nearby = world.getEntitiesByClass(VillagerEntity.class,
            this.golem.getBoundingBox().expand(SEARCH_RANGE), villager -> this.qualifies(world, villager));
        return nearby.stream()
            .min(Comparator.comparingDouble(this.golem::squaredDistanceTo))
            .orElse(null);
    }

    private boolean qualifies(ServerWorld world, VillagerEntity villager) {
        if (this.golem.squaredDistanceTo(villager) > SEARCH_RANGE_SQ) return false;
        if (isClaimed(world, villager)) return false;
        boolean farFromHome = villager.getBrain().getOptionalRegisteredMemory(MemoryModuleType.HOME)
            .filter(home -> home.getDimension() == villager.getWorld().getRegistryKey())
            .map(home -> home.getPos().getSquaredDistance(villager.getBlockPos()) > HOME_MIN_DISTANCE_SQ)
            .orElse(false);
        return farFromHome && villager.getWorld().isSkyVisible(villager.getBlockPos());
    }

    private boolean isClaimed(ServerWorld world, VillagerEntity villager) {
        Map<UUID, EscortClaim> claims = claims(world);
        EscortClaim claim = claims.get(villager.getUuid());
        if (claim == null) return false;
        if (world.getTime() >= claim.expiryTick() || !isActiveGolem(world, claim.golemUuid())) {
            claims.remove(villager.getUuid());
            return false;
        }
        return true;
    }

    private static boolean isActiveGolem(ServerWorld world, UUID golemUuid) {
        Entity golem = world.getEntity(golemUuid);
        return golem instanceof IronGolemEntity && golem.isAlive();
    }

    private static Map<UUID, EscortClaim> claims(ServerWorld world) {
        WorldEscorts escorts = ESCORTED.computeIfAbsent(world, w -> new WorldEscorts());
        long time = world.getTime();
        if (time >= escorts.nextPruneTick) {
            escorts.nextPruneTick = time + PRUNE_INTERVAL;
            escorts.claims.entrySet().removeIf(entry -> !isActiveGolem(world, entry.getValue().golemUuid()));
        }
        return escorts.claims;
    }
}
