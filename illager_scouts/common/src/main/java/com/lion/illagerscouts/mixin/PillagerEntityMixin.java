package com.lion.illagerscouts.mixin;

import com.lion.illagerscouts.access.ScoutData;
import com.lion.illagerscouts.config.IllagerScoutsConfig;
import com.lion.illagerscouts.goal.ScoutFleeGoal;
import com.lion.illagerscouts.goal.ScoutOrphanCheckGoal;
import com.lion.illagerscouts.goal.ScoutWatchVillageGoal;
import net.minecraft.core.BlockPos;
import net.minecraft.world.entity.ai.goal.GoalSelector;
import net.minecraft.world.entity.animal.golem.IronGolem;
import net.minecraft.world.entity.monster.illager.Pillager;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.storage.ValueInput;
import net.minecraft.world.level.storage.ValueOutput;
import org.jetbrains.annotations.Nullable;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(Pillager.class)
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

    @Inject(method = "registerGoals", at = @At("TAIL"))
    private void illagerScouts$addScoutGoals(CallbackInfo ci) {
        Pillager self = (Pillager) (Object) this;
        GoalSelector goalSelector = ((MobEntityAccessor) self).illagerScouts$getGoalSelector();
        IllagerScoutsConfig config = IllagerScoutsConfig.get();
        goalSelector.addGoal(0, new ScoutFleeGoal<>(self, Player.class, config.fleeDistance));
        goalSelector.addGoal(0, new ScoutFleeGoal<>(self, IronGolem.class, config.golemFleeDistance));
        goalSelector.addGoal(6, new ScoutWatchVillageGoal(self));
        goalSelector.addGoal(7, new ScoutOrphanCheckGoal(self));
    }

    @Inject(method = "addAdditionalSaveData", at = @At("TAIL"))
    private void illagerScouts$writeScout(ValueOutput view, CallbackInfo ci) {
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

    @Inject(method = "readAdditionalSaveData", at = @At("TAIL"))
    private void illagerScouts$readScout(ValueInput view, CallbackInfo ci) {
        illagerScouts$bell = view.getLong("illager_scouts:scout").map(BlockPos::of).orElse(null);
        illagerScouts$post = view.getLong("illager_scouts:post").map(BlockPos::of).orElse(null);
        illagerScouts$returnCooldownUntil = view.getLongOr("illager_scouts:return_after", 0L);
    }
}
