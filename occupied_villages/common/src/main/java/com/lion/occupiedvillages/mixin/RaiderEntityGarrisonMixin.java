package com.lion.occupiedvillages.mixin;

import com.lion.occupiedvillages.access.GarrisonMark;
import com.lion.occupiedvillages.goal.GarrisonGuardGoal;
import com.lion.occupiedvillages.goal.GarrisonPatrolGoal;
import com.lion.occupiedvillages.village.GarrisonRole;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

import java.util.Optional;
import net.minecraft.core.BlockPos;
import net.minecraft.world.entity.ai.goal.GoalSelector;
import net.minecraft.world.entity.raid.Raider;
import net.minecraft.world.level.storage.ValueInput;
import net.minecraft.world.level.storage.ValueOutput;

/// Carries the garrison assignment on a raider. Its goals are always present and only ever
/// active once the assignment is set, since it is set after this entity already exists.
@Mixin(Raider.class)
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
    private BlockPos occupiedVillages$post = BlockPos.ZERO;
    @Unique
    private GarrisonRole occupiedVillages$role = GarrisonRole.GUARD;
    @Unique
    private BlockPos occupiedVillages$perimeterMin = BlockPos.ZERO;
    @Unique
    private BlockPos occupiedVillages$perimeterMax = BlockPos.ZERO;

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

    @Inject(method = "registerGoals", at = @At("TAIL"))
    private void occupiedVillages$addGarrisonGoals(CallbackInfo ci) {
        Raider self = (Raider) (Object) this;
        GoalSelector goalSelector = ((MobEntityAccessor) self).occupiedVillages$getGoalSelector();
        goalSelector.addGoal(4, new GarrisonGuardGoal(self));
        goalSelector.addGoal(4, new GarrisonPatrolGoal(self));
    }

    @Inject(method = "addAdditionalSaveData", at = @At("TAIL"))
    private void occupiedVillages$write(ValueOutput view, CallbackInfo ci) {
        if (!this.occupiedVillages$garrison) {
            return;
        }

        view.putLong(VILLAGE_KEY, this.occupiedVillages$village);
        view.putLong(POST_KEY, this.occupiedVillages$post.asLong());
        view.putString(ROLE_KEY, this.occupiedVillages$role.name());
        view.putLong("occupied_villages:perimeter_min", this.occupiedVillages$perimeterMin.asLong());
        view.putLong("occupied_villages:perimeter_max", this.occupiedVillages$perimeterMax.asLong());
    }

    @Inject(method = "readAdditionalSaveData", at = @At("TAIL"))
    private void occupiedVillages$read(ValueInput view, CallbackInfo ci) {
        Optional<Long> village = view.getLong(VILLAGE_KEY);

        if (village.isEmpty()) {
            return;
        }

        this.occupiedVillages$garrison = true;
        this.occupiedVillages$village = village.get();
        this.occupiedVillages$post = BlockPos.of(view.getLongOr(POST_KEY, 0L));
        this.occupiedVillages$role = GarrisonRole.fromString(view.getStringOr(ROLE_KEY, ""));
        view.getLong("occupied_villages:perimeter_min").ifPresent(v -> this.occupiedVillages$perimeterMin = BlockPos.of(v));
        view.getLong("occupied_villages:perimeter_max").ifPresent(v -> this.occupiedVillages$perimeterMax = BlockPos.of(v));
    }
}
