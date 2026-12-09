package com.lion.occupiedvillages.mixin;

import com.lion.occupiedvillages.access.GarrisonMark;
import com.lion.occupiedvillages.goal.GarrisonGuardGoal;
import com.lion.occupiedvillages.goal.GarrisonPatrolGoal;
import com.lion.occupiedvillages.village.GarrisonRole;
import net.minecraft.entity.ai.goal.GoalSelector;
import net.minecraft.entity.raid.RaiderEntity;
import net.minecraft.storage.ReadView;
import net.minecraft.storage.WriteView;
import net.minecraft.util.math.BlockPos;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

import java.util.Optional;

/// Carries the garrison assignment on a raider. Its goals are always present and only ever
/// active once the assignment is set, since it is set after this entity already exists.
@Mixin(RaiderEntity.class)
public abstract class RaiderEntityGarrisonMixin implements GarrisonMark {
    @Unique
    private static final String VILLAGE_KEY = "occupied_villages:garrison";
    @Unique
    private static final String POST_KEY = "occupied_villages:post";
    @Unique
    private static final String ROLE_KEY = "occupied_villages:role";

    @Unique
    private boolean occupiedVillages$garrison;
    @Unique
    private long occupiedVillages$village;
    @Unique
    private BlockPos occupiedVillages$post = BlockPos.ORIGIN;
    @Unique
    private GarrisonRole occupiedVillages$role = GarrisonRole.GUARD;
    @Unique
    private BlockPos occupiedVillages$perimeterMin = BlockPos.ORIGIN;
    @Unique
    private BlockPos occupiedVillages$perimeterMax = BlockPos.ORIGIN;

    @Override
    public boolean occupiedVillages$isGarrison() {
        return this.occupiedVillages$garrison;
    }

    @Override
    public long occupiedVillages$getGarrisonVillage() {
        return this.occupiedVillages$village;
    }

    @Override
    public BlockPos occupiedVillages$getPost() {
        return this.occupiedVillages$post;
    }

    @Override
    public GarrisonRole occupiedVillages$getRole() {
        return this.occupiedVillages$role;
    }

    @Override
    public BlockPos occupiedVillages$getPerimeterMin() {
        return this.occupiedVillages$perimeterMin;
    }

    @Override
    public BlockPos occupiedVillages$getPerimeterMax() {
        return this.occupiedVillages$perimeterMax;
    }

    @Override
    public void occupiedVillages$setGarrison(long villageKey, BlockPos post, GarrisonRole role, BlockPos perimeterMin, BlockPos perimeterMax) {
        this.occupiedVillages$garrison = true;
        this.occupiedVillages$village = villageKey;
        this.occupiedVillages$post = post;
        this.occupiedVillages$role = role;
        this.occupiedVillages$perimeterMin = perimeterMin;
        this.occupiedVillages$perimeterMax = perimeterMax;
    }

    @Inject(method = "initGoals", at = @At("TAIL"))
    private void occupiedVillages$addGarrisonGoals(CallbackInfo ci) {
        RaiderEntity self = (RaiderEntity) (Object) this;
        GoalSelector goalSelector = ((MobEntityAccessor) self).occupiedVillages$getGoalSelector();
        goalSelector.add(4, new GarrisonGuardGoal(self));
        goalSelector.add(4, new GarrisonPatrolGoal(self));
    }

    @Inject(method = "writeCustomData", at = @At("TAIL"))
    private void occupiedVillages$write(WriteView view, CallbackInfo ci) {
        if (!this.occupiedVillages$garrison) {
            return;
        }

        view.putLong(VILLAGE_KEY, this.occupiedVillages$village);
        view.putLong(POST_KEY, this.occupiedVillages$post.asLong());
        view.putString(ROLE_KEY, this.occupiedVillages$role.name());
        view.putLong("occupied_villages:perimeter_min", this.occupiedVillages$perimeterMin.asLong());
        view.putLong("occupied_villages:perimeter_max", this.occupiedVillages$perimeterMax.asLong());
    }

    @Inject(method = "readCustomData", at = @At("TAIL"))
    private void occupiedVillages$read(ReadView view, CallbackInfo ci) {
        Optional<Long> village = view.getOptionalLong(VILLAGE_KEY);

        if (village.isEmpty()) {
            return;
        }

        this.occupiedVillages$garrison = true;
        this.occupiedVillages$village = village.get();
        this.occupiedVillages$post = BlockPos.fromLong(view.getLong(POST_KEY, 0L));
        this.occupiedVillages$role = GarrisonRole.fromString(view.getString(ROLE_KEY, ""));
        view.getOptionalLong("occupied_villages:perimeter_min").ifPresent(v -> this.occupiedVillages$perimeterMin = BlockPos.fromLong(v));
        view.getOptionalLong("occupied_villages:perimeter_max").ifPresent(v -> this.occupiedVillages$perimeterMax = BlockPos.fromLong(v));
    }
}
