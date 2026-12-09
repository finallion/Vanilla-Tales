package com.lion.golempatrol.goal;

import com.lion.golempatrol.config.GolemPatrolConfig;
import com.lion.golempatrol.village.NaturalVillage;
import com.lion.golempatrol.village.Village;
import java.util.Comparator;
import java.util.EnumSet;
import java.util.HashMap;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;
import java.util.WeakHashMap;
import net.minecraft.core.BlockPos;
import net.minecraft.core.GlobalPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.ai.goal.Goal;
import net.minecraft.world.entity.ai.memory.MemoryModuleType;
import net.minecraft.world.entity.animal.golem.IronGolem;
import net.minecraft.world.entity.npc.villager.Villager;
import net.minecraft.world.level.levelgen.structure.StructureStart;

/// At dusk, walks with a villager that is still outside until it is back in its house.
public class EscortVillagerGoal extends Goal {
    private static final double SPEED = 1.0;
    private static final double FOLLOW_DISTANCE = 3.0;
    private static final double FAR_FROM_HOME = 8.0;
    private static final double HOME_REACHED = 4.0;
    private static final int CHECK_INTERVAL = 40;
    private static final int MAX_TICKS = 600;

    private static final Map<ServerLevel, Map<UUID, UUID>> ESCORTS = new WeakHashMap<>();

    private final IronGolem golem;
    private final Progress progress = new Progress();
    private Villager villager;
    private long startTick;
    private long nextCheckTick;

    public EscortVillagerGoal(IronGolem golem) {
        this.golem = golem;
        this.setFlags(EnumSet.of(Flag.MOVE, Flag.LOOK));
    }

    @Override
    public boolean canUse() {
        if (!GolemPatrolConfig.get().escortEnabled) {
            return false;
        }

        if (!(this.golem.level() instanceof ServerLevel world)) {
            return false;
        }

        long time = world.getGameTime();

        if (time < this.nextCheckTick) {
            return false;
        }

        this.nextCheckTick = time + CHECK_INTERVAL;

        if (Village.phase(world) != Village.Phase.DUSK || Village.of(world, this.golem) == null) {
            return false;
        }

        StructureStart start = NaturalVillage.findStart(world, this.golem.blockPosition());

        if (start == null) {
            return false;
        }

        Map<UUID, UUID> escorts = escorts(world);
        escorts.values().removeIf(id -> !(world.getEntity(id) instanceof IronGolem escort && escort.isAlive()));
        this.villager = world.getEntitiesOfClass(
                Villager.class,
                NaturalVillage.searchBox(start.getBoundingBox()),
                villager -> villager.isAlive() && !villager.isSleeping() && belongsTo(start, villager)
                    && needsEscort(world, villager) && !isEscortedByOther(world, escorts, villager)
        )
            .stream()
            .min(Comparator.comparingDouble(this.golem::distanceToSqr))
            .orElse(null);
        return this.villager != null;
    }

    @Override
    public boolean canContinueToUse() {
        if (!(this.golem.level() instanceof ServerLevel world)) {
            return false;
        }

        if (this.villager == null || !this.villager.isAlive() || this.villager.isRemoved()) {
            return false;
        }

        if (world.getGameTime() - this.startTick > MAX_TICKS) {
            return false;
        }

        if (this.progress.isStuck(this.golem.distanceTo(this.villager), world.getGameTime())
            && this.golem.distanceTo(this.villager) > FOLLOW_DISTANCE) {
            return false;
        }

        return world.canSeeSky(this.villager.blockPosition()) && destinationDistance(this.villager) > HOME_REACHED;
    }

    @Override
    public void start() {
        if (this.golem.level() instanceof ServerLevel world) {
            escorts(world).put(this.villager.getUUID(), this.golem.getUUID());
            this.startTick = world.getGameTime();
            this.progress.reset(this.startTick);
        }

        WaterAvoidance.apply(this.golem);
    }

    @Override
    public void stop() {
        if (this.villager != null && this.golem.level() instanceof ServerLevel world) {
            escorts(world).remove(this.villager.getUUID(), this.golem.getUUID());
        }

        this.villager = null;
        this.golem.getNavigation().stop();
        WaterAvoidance.clear(this.golem);
    }

    @Override
    public void tick() {
        this.golem.getLookControl().setLookAt(this.villager, 30.0F, 30.0F);

        if (this.golem.distanceTo(this.villager) <= FOLLOW_DISTANCE) {
            this.golem.getNavigation().stop();
            this.progress.reset(this.golem.level().getGameTime());
        } else if (this.golem.tickCount % 10 == 0 || this.golem.getNavigation().isDone()) {
            this.golem.getNavigation().moveTo(this.villager, SPEED);
        }
    }

    /// Outdoors and far from its bed or its bell. A villager under a roof is home.
    private static boolean needsEscort(ServerLevel world, Villager villager) {
        return world.canSeeSky(villager.blockPosition()) && destinationDistance(villager) > FAR_FROM_HOME;
    }

    private static boolean belongsTo(StructureStart start, Villager villager) {
        return destinationOf(villager).filter(pos -> NaturalVillage.pieceAt(start, pos) != null).isPresent();
    }

    private static double destinationDistance(Villager villager) {
        return destinationOf(villager)
            .map(pos -> Math.sqrt(villager.blockPosition().distSqr(pos)))
            .orElse(0.0);
    }

    private static Optional<BlockPos> destinationOf(Villager villager) {
        return memoryPos(villager, MemoryModuleType.HOME).or(() -> memoryPos(villager, MemoryModuleType.MEETING_POINT));
    }

    private static Optional<BlockPos> memoryPos(Villager villager, MemoryModuleType<GlobalPos> type) {
        return villager.getBrain().getMemory(type)
            .filter(memory -> memory.dimension() == villager.level().dimension())
            .map(GlobalPos::pos);
    }

    private boolean isEscortedByOther(ServerLevel world, Map<UUID, UUID> escorts, Villager villager) {
        UUID escort = escorts.get(villager.getUUID());

        if (escort == null || escort.equals(this.golem.getUUID())) {
            return false;
        }

        Entity other = world.getEntity(escort);

        if (other instanceof IronGolem && other.isAlive()) {
            return true;
        }

        escorts.remove(villager.getUUID());
        return false;
    }

    private static Map<UUID, UUID> escorts(ServerLevel world) {
        return ESCORTS.computeIfAbsent(world, w -> new HashMap<>());
    }
}
