package com.lion.golempatrol.goal;

import com.lion.golempatrol.village.House;
import com.lion.golempatrol.village.VillageLayout;
import net.minecraft.entity.ai.goal.Goal;
import net.minecraft.entity.passive.IronGolemEntity;
import net.minecraft.server.world.ServerWorld;
import net.minecraft.util.math.BlockPos;

import java.util.EnumSet;
import java.util.List;

public class NightWatchGoal extends Goal {
    private static final double SPEED = 0.6;
    private static final double CLOSE_DISTANCE_SQ = 3.0 * 3.0;
    private static final double RETURN_DISTANCE_SQ = 4.0 * 4.0;
    private static final int CHECK_INTERVAL = 30;

    private final IronGolemEntity golem;
    private BlockPos post;
    private BlockPos outwardReference;
    private long nextCheckTick;

    public NightWatchGoal(IronGolemEntity golem) {
        this.golem = golem;
        this.setControls(EnumSet.of(Control.MOVE, Control.LOOK));
    }

    @Override
    public boolean canStart() {
        if (!(this.golem.getWorld() instanceof ServerWorld world)) return false;
        if (!VillageLayout.hasDayCycle(world) || world.isDay()) return false;
        long time = world.getTime();
        if (time < this.nextCheckTick) return false;
        this.nextCheckTick = time + CHECK_INTERVAL;
        BlockPos bellPos = VillageLayout.findBell(world, this.golem.getBlockPos());
        if (bellPos == null) return false;
        VillageLayout layout = VillageLayout.forGolem(world, this.golem, bellPos);
        if (layout == null) return false;
        this.assignPost(world, layout);
        return this.post != null;
    }

    @Override
    public boolean shouldContinue() {
        return !this.golem.getWorld().isDay() && this.post != null;
    }

    @Override
    public void start() {
        this.moveToPost();
    }

    @Override
    public void stop() {
        this.golem.getNavigation().stop();
        this.post = null;
        this.outwardReference = null;
    }

    @Override
    public void tick() {
        double distanceSq = this.golem.getBlockPos().getSquaredDistance(this.post);
        if (distanceSq > RETURN_DISTANCE_SQ) {
            if (this.golem.getNavigation().isIdle()) {
                this.moveToPost();
            }
        } else if (distanceSq <= CLOSE_DISTANCE_SQ) {
            this.golem.getNavigation().stop();
            this.lookOutward();
        }
    }

    private void moveToPost() {
        this.golem.getNavigation().startMovingTo(this.post.getX() + 0.5, this.post.getY(), this.post.getZ() + 0.5, SPEED);
    }

    private void lookOutward() {
        double dx = this.post.getX() - this.outwardReference.getX();
        double dz = this.post.getZ() - this.outwardReference.getZ();
        if (dx == 0 && dz == 0) {
            dx = (this.golem.getUuid().getLeastSignificantBits() & 1) == 0 ? 1 : -1;
        }
        double eyeY = this.post.getY() + this.golem.getStandingEyeHeight();
        this.golem.getLookControl().lookAt(this.post.getX() + dx * 4, eyeY, this.post.getZ() + dz * 4);
    }

    private void assignPost(ServerWorld world, VillageLayout layout) {
        List<IronGolemEntity> golems = VillageLayout.golemsInVillage(world, layout.center());
        int index = Math.max(0, golems.indexOf(this.golem));
        List<House> houses = layout.houses();
        int houseIndex = index - 1;
        if (index > 0 && houseIndex < houses.size()) {
            House house = houses.get(houseIndex);
            this.post = house.guardSpot();
            this.outwardReference = house.centroid();
        } else {
            this.post = layout.center();
            this.outwardReference = villageAnchor(layout);
        }
    }

    private static BlockPos villageAnchor(VillageLayout layout) {
        List<House> houses = layout.houses();
        if (houses.isEmpty()) return layout.center();
        long x = 0;
        long z = 0;
        for (House house : houses) {
            x += house.centroid().getX();
            z += house.centroid().getZ();
        }
        return new BlockPos((int) (x / houses.size()), layout.center().getY(), (int) (z / houses.size()));
    }
}
