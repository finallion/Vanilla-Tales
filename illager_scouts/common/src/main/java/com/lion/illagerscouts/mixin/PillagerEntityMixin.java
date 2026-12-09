package com.lion.illagerscouts.mixin;

import com.lion.illagerscouts.access.ScoutData;
import com.lion.illagerscouts.config.IllagerScoutsConfig;
import com.lion.illagerscouts.goal.ScoutFleeGoal;
import com.lion.illagerscouts.goal.ScoutOrphanCheckGoal;
import com.lion.illagerscouts.goal.ScoutWatchVillageGoal;
import net.minecraft.entity.ai.goal.GoalSelector;
import net.minecraft.entity.mob.PillagerEntity;
import net.minecraft.entity.passive.IronGolemEntity;
import net.minecraft.entity.player.PlayerEntity;
import net.minecraft.storage.ReadView;
import net.minecraft.storage.WriteView;
import net.minecraft.util.math.BlockPos;
import org.jetbrains.annotations.Nullable;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(PillagerEntity.class)
public abstract class PillagerEntityMixin implements ScoutData {
    @Unique
    private BlockPos illagerScouts$bell;
    @Unique
    private BlockPos illagerScouts$post;
    @Unique
    private long illagerScouts$returnCooldownUntil;

    @Override
    public @Nullable BlockPos illagerScouts$getBell() {
        return illagerScouts$bell;
    }

    @Override
    public void illagerScouts$setBell(@Nullable BlockPos bell) {
        illagerScouts$bell = bell;
    }

    @Override
    public @Nullable BlockPos illagerScouts$getPost() {
        return illagerScouts$post;
    }

    @Override
    public void illagerScouts$setPost(@Nullable BlockPos post) {
        illagerScouts$post = post;
    }

    @Override
    public long illagerScouts$getReturnCooldownUntil() {
        return illagerScouts$returnCooldownUntil;
    }

    @Override
    public void illagerScouts$setReturnCooldownUntil(long tick) {
        illagerScouts$returnCooldownUntil = tick;
    }

    @Inject(method = "initGoals", at = @At("TAIL"))
    private void illagerScouts$addScoutGoals(CallbackInfo ci) {
        PillagerEntity self = (PillagerEntity) (Object) this;
        GoalSelector goalSelector = ((MobEntityAccessor) self).illagerScouts$getGoalSelector();
        IllagerScoutsConfig config = IllagerScoutsConfig.get();
        goalSelector.add(0, new ScoutFleeGoal<>(self, PlayerEntity.class, config.fleeDistance));
        goalSelector.add(0, new ScoutFleeGoal<>(self, IronGolemEntity.class, config.golemFleeDistance));
        goalSelector.add(6, new ScoutWatchVillageGoal(self));
        goalSelector.add(7, new ScoutOrphanCheckGoal(self));
    }

    @Inject(method = "writeCustomData", at = @At("TAIL"))
    private void illagerScouts$writeScout(WriteView view, CallbackInfo ci) {
        if (illagerScouts$bell != null) {
            view.putLong("illager_scouts:scout", illagerScouts$bell.asLong());
        }

        if (illagerScouts$post != null) {
            view.putLong("illager_scouts:post", illagerScouts$post.asLong());
        }

        if (illagerScouts$returnCooldownUntil != 0L) {
            view.putLong("illager_scouts:return_after", illagerScouts$returnCooldownUntil);
        }
    }

    @Inject(method = "readCustomData", at = @At("TAIL"))
    private void illagerScouts$readScout(ReadView view, CallbackInfo ci) {
        illagerScouts$bell = view.getOptionalLong("illager_scouts:scout").map(BlockPos::fromLong).orElse(null);
        illagerScouts$post = view.getOptionalLong("illager_scouts:post").map(BlockPos::fromLong).orElse(null);
        illagerScouts$returnCooldownUntil = view.getLong("illager_scouts:return_after", 0L);
    }
}
