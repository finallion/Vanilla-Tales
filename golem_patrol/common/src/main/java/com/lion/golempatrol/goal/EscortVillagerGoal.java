package com.lion.golempatrol.goal;

import com.lion.golempatrol.config.GolemPatrolConfig;
import com.lion.golempatrol.village.NaturalVillage;
import com.lion.golempatrol.village.Village;
import net.minecraft.entity.Entity;
import net.minecraft.entity.ai.brain.MemoryModuleType;
import net.minecraft.entity.ai.goal.Goal;
import net.minecraft.entity.passive.IronGolemEntity;
import net.minecraft.entity.passive.VillagerEntity;
import net.minecraft.server.world.ServerWorld;
import net.minecraft.structure.StructureStart;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.GlobalPos;

import java.util.Comparator;
import java.util.EnumSet;
import java.util.HashMap;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;
import java.util.WeakHashMap;

/// At dusk, walks with a villager that is still outside until it is back in its house.
public class EscortVillagerGoal extends Goal {
    private static final double SPEED = 1.0;
    private static final double FOLLOW_DISTANCE = 3.0;
    private static final double FAR_FROM_HOME = 8.0;
    private static final double HOME_REACHED = 4.0;
    private static final int CHECK_INTERVAL = 40;
    private static final int MAX_TICKS = 600;

    private static final Map<ServerWorld, Map<UUID, UUID>> ESCORTS = new WeakHashMap<>();

    private final IronGolemEntity golem;
    private final Progress progress = new Progress();
    private VillagerEntity villager;
    private long startTick;
    private long nextCheckTick;

    public EscortVillagerGoal(IronGolemEntity golem) {
        this.golem = golem;
        this.setControls(EnumSet.of(Control.MOVE, Control.LOOK));
    }

    @Override
    public boolean canStart() {
        if (!GolemPatrolConfig.get().escortEnabled) {
            return false;
        }

        if (!(this.golem.getEntityWorld() instanceof ServerWorld world)) {
            return false;
        }

        long time = world.getTime();

        if (time < this.nextCheckTick) {
            return false;
        }

        this.nextCheckTick = time + CHECK_INTERVAL;

        if (Village.phase(world) != Village.Phase.DUSK || Village.of(world, this.golem) == null) {
            return false;
        }

        StructureStart start = NaturalVillage.findStart(world, this.golem.getBlockPos());

        if (start == null) {
            return false;
        }

        Map<UUID, UUID> escorts = escorts(world);
        escorts.values().removeIf(id -> !(world.getEntity(id) instanceof IronGolemEntity escort && escort.isAlive()));
        this.villager = world.getEntitiesByClass(
                VillagerEntity.class,
                NaturalVillage.searchBox(start.getBoundingBox()),
                villager -> villager.isAlive() && !villager.isSleeping() && belongsTo(start, villager)
                    && needsEscort(world, villager) && !isEscortedByOther(world, escorts, villager)
        )
            .stream()
            .min(Comparator.comparingDouble(this.golem::squaredDistanceTo))
            .orElse(null);
        return this.villager != null;
    }

    @Override
    public boolean shouldContinue() {
        if (!(this.golem.getEntityWorld() instanceof ServerWorld world)) {
            return false;
        }

        if (this.villager == null || !this.villager.isAlive() || this.villager.isRemoved()) {
            return false;
        }

        if (world.getTime() - this.startTick > MAX_TICKS) {
            return false;
        }

        if (this.progress.isStuck(this.golem.distanceTo(this.villager), world.getTime())
            && this.golem.distanceTo(this.villager) > FOLLOW_DISTANCE) {
            return false;
        }

        return world.isSkyVisible(this.villager.getBlockPos()) && destinationDistance(this.villager) > HOME_REACHED;
    }

    @Override
    public void start() {
        if (this.golem.getEntityWorld() instanceof ServerWorld world) {
            escorts(world).put(this.villager.getUuid(), this.golem.getUuid());
            this.startTick = world.getTime();
            this.progress.reset(this.startTick);
        }

        WaterAvoidance.apply(this.golem);
    }

    @Override
    public void stop() {
        if (this.villager != null && this.golem.getEntityWorld() instanceof ServerWorld world) {
            escorts(world).remove(this.villager.getUuid(), this.golem.getUuid());
        }

        this.villager = null;
        this.golem.getNavigation().stop();
        WaterAvoidance.clear(this.golem);
    }

    @Override
    public void tick() {
        this.golem.getLookControl().lookAt(this.villager, 30.0F, 30.0F);

        if (this.golem.distanceTo(this.villager) <= FOLLOW_DISTANCE) {
            this.golem.getNavigation().stop();
            this.progress.reset(this.golem.getEntityWorld().getTime());
        } else if (this.golem.age % 10 == 0 || this.golem.getNavigation().isIdle()) {
            this.golem.getNavigation().startMovingTo(this.villager, SPEED);
        }
    }

    /// Outdoors and far from its bed or its bell. A villager under a roof is home.
    private static boolean needsEscort(ServerWorld world, VillagerEntity villager) {
        return world.isSkyVisible(villager.getBlockPos()) && destinationDistance(villager) > FAR_FROM_HOME;
    }

    private static boolean belongsTo(StructureStart start, VillagerEntity villager) {
        return destinationOf(villager).filter(pos -> NaturalVillage.pieceAt(start, pos) != null).isPresent();
    }

    private static double destinationDistance(VillagerEntity villager) {
        return destinationOf(villager)
            .map(pos -> Math.sqrt(villager.getBlockPos().getSquaredDistance(pos)))
            .orElse(0.0);
    }

    private static Optional<BlockPos> destinationOf(VillagerEntity villager) {
        return memoryPos(villager, MemoryModuleType.HOME).or(() -> memoryPos(villager, MemoryModuleType.MEETING_POINT));
    }

    private static Optional<BlockPos> memoryPos(VillagerEntity villager, MemoryModuleType<GlobalPos> type) {
        return villager.getBrain().getOptionalRegisteredMemory(type)
            .filter(memory -> memory.dimension() == villager.getEntityWorld().getRegistryKey())
            .map(GlobalPos::pos);
    }

    private boolean isEscortedByOther(ServerWorld world, Map<UUID, UUID> escorts, VillagerEntity villager) {
        UUID escort = escorts.get(villager.getUuid());

        if (escort == null || escort.equals(this.golem.getUuid())) {
            return false;
        }

        Entity other = world.getEntity(escort);

        if (other instanceof IronGolemEntity && other.isAlive()) {
            return true;
        }

        escorts.remove(villager.getUuid());
        return false;
    }

    private static Map<UUID, UUID> escorts(ServerWorld world) {
        return ESCORTS.computeIfAbsent(world, w -> new HashMap<>());
    }
}
