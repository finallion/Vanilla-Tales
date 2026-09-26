package com.lion.golempatrol.goal;

import com.lion.golempatrol.village.House;
import com.lion.golempatrol.village.NaturalVillage;
import com.lion.golempatrol.village.VillageLayout;
import net.minecraft.entity.Entity;
import net.minecraft.entity.ai.goal.Goal;
import net.minecraft.entity.passive.IronGolemEntity;
import net.minecraft.server.world.ServerWorld;
import net.minecraft.util.math.BlockPos;

import java.util.ArrayList;
import java.util.EnumSet;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.WeakHashMap;

/// Sends a golem to guard the bell or a house door at night, one golem to a post.
public class NightWatchGoal extends Goal {
    private record PostClaim(UUID golemUuid) {
    }

    private static final class WorldPosts {
        private final Map<BlockPos, PostClaim> claims = new HashMap<>();
        private long nextPruneTick;
    }

    private static final Map<ServerWorld, WorldPosts> POSTS = new WeakHashMap<>();

    private static final double SPEED = 0.6;
    private static final double CLOSE_DISTANCE_SQ = 3.0 * 3.0;
    private static final double RETURN_DISTANCE_SQ = 4.0 * 4.0;
    private static final int CHECK_INTERVAL = 30;
    private static final int PRUNE_INTERVAL = 200;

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
        if (!NaturalVillage.isInside(world, this.golem.getBlockPos())) return false;
        BlockPos bellPos = VillageLayout.findBell(world, this.golem.getBlockPos());
        if (bellPos == null) return false;
        VillageLayout layout = VillageLayout.forGolem(world, this.golem, bellPos);
        if (layout == null) return false;
        this.pickPost(world, layout);
        return this.post != null;
    }

    @Override
    public boolean shouldContinue() {
        return !this.golem.getWorld().isDay() && this.post != null;
    }

    @Override
    public void start() {
        if (this.golem.getWorld() instanceof ServerWorld world) {
            claims(world).put(this.post, new PostClaim(this.golem.getUuid()));
        }
        WaterAvoidance.apply(this.golem);
        this.moveToPost();
    }

    @Override
    public void stop() {
        this.golem.getNavigation().stop();
        WaterAvoidance.clear(this.golem);
        if (this.post != null && this.golem.getWorld() instanceof ServerWorld world) {
            Map<BlockPos, PostClaim> claims = claims(world);
            PostClaim claim = claims.get(this.post);
            if (claim != null && claim.golemUuid().equals(this.golem.getUuid())) {
                claims.remove(this.post);
            }
        }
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

    /// Picks the highest-priority free post: the bell first, then houses by bed count. A post already
    /// claimed by another live golem is skipped so golems spread over the doors instead of stacking on one.
    private void pickPost(ServerWorld world, VillageLayout layout) {
        List<BlockPos> posts = new ArrayList<>();
        List<BlockPos> anchors = new ArrayList<>();
        posts.add(layout.center());
        anchors.add(villageAnchor(layout));
        for (House house : layout.houses()) {
            posts.add(house.guardSpot());
            anchors.add(house.centroid());
        }

        Map<BlockPos, PostClaim> claims = claims(world);
        for (int i = 0; i < posts.size(); i++) {
            BlockPos candidate = posts.get(i);
            if (isClaimedByOther(world, claims, candidate)) continue;
            this.post = candidate;
            this.outwardReference = anchors.get(i);
            return;
        }
        this.post = layout.center();
        this.outwardReference = villageAnchor(layout);
    }

    private boolean isClaimedByOther(ServerWorld world, Map<BlockPos, PostClaim> claims, BlockPos post) {
        PostClaim claim = claims.get(post);
        if (claim == null || claim.golemUuid().equals(this.golem.getUuid())) return false;
        if (!isActiveGolem(world, claim.golemUuid())) {
            claims.remove(post);
            return false;
        }
        return true;
    }

    private static boolean isActiveGolem(ServerWorld world, UUID golemUuid) {
        Entity golem = world.getEntity(golemUuid);
        return golem instanceof IronGolemEntity && golem.isAlive();
    }

    private static Map<BlockPos, PostClaim> claims(ServerWorld world) {
        WorldPosts posts = POSTS.computeIfAbsent(world, w -> new WorldPosts());
        long time = world.getTime();
        if (time >= posts.nextPruneTick) {
            posts.nextPruneTick = time + PRUNE_INTERVAL;
            posts.claims.entrySet().removeIf(entry -> !isActiveGolem(world, entry.getValue().golemUuid()));
        }
        return posts.claims;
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
