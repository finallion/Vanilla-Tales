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
import net.minecraft.nbt.NbtCompound;
import net.minecraft.nbt.NbtElement;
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

    @Inject(method = "writeCustomDataToNbt", at = @At("TAIL"))
    private void illagerScouts$writeScout(NbtCompound nbt, CallbackInfo ci) {
        if (illagerScouts$bell != null) {
            nbt.putLong("illager_scouts:scout", illagerScouts$bell.asLong());
        }

        if (illagerScouts$post != null) {
            nbt.putLong("illager_scouts:post", illagerScouts$post.asLong());
        }

        if (illagerScouts$returnCooldownUntil != 0L) {
            nbt.putLong("illager_scouts:return_after", illagerScouts$returnCooldownUntil);
        }
    }

    @Inject(method = "readCustomDataFromNbt", at = @At("TAIL"))
    private void illagerScouts$readScout(NbtCompound nbt, CallbackInfo ci) {
        illagerScouts$bell = nbt.contains("illager_scouts:scout", NbtElement.LONG_TYPE)
                ? BlockPos.fromLong(nbt.getLong("illager_scouts:scout"))
                : null;
        illagerScouts$post = nbt.contains("illager_scouts:post", NbtElement.LONG_TYPE)
                ? BlockPos.fromLong(nbt.getLong("illager_scouts:post"))
                : null;
        illagerScouts$returnCooldownUntil = nbt.contains("illager_scouts:return_after", NbtElement.LONG_TYPE)
                ? nbt.getLong("illager_scouts:return_after")
                : 0L;
    }
}
