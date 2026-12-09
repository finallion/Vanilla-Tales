package com.lion.ghostcrews.mixin;

import com.lion.ghostcrews.access.GhostCrewDrownedAccess;
import com.lion.ghostcrews.wreck.WreckManager;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.PathfinderMob;
import net.minecraft.world.entity.ai.goal.MoveTowardsRestrictionGoal;
import net.minecraft.world.entity.monster.zombie.Zombie;
import net.minecraft.world.level.storage.ValueInput;
import net.minecraft.world.level.storage.ValueOutput;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(Zombie.class)
public abstract class ZombieEntityMixin implements GhostCrewDrownedAccess {
    @Unique private boolean ghostCrews$hasWreck;
    @Unique private long ghostCrews$wreck;
    @Unique private int ghostCrews$crewIndex;
    @Unique private boolean ghostCrews$hasWalkGoal;

    @Override
    public boolean ghostCrews$hasWreck() {
        return this.ghostCrews$hasWreck;
    }

    @Override
    public long ghostCrews$getWreck() {
        return this.ghostCrews$wreck;
    }

    @Override
    public int ghostCrews$getCrewIndex() {
        return this.ghostCrews$crewIndex;
    }

    @Override
    public void ghostCrews$setWreck(long wreck, int crewIndex) {
        this.ghostCrews$hasWreck = true;
        this.ghostCrews$wreck = wreck;
        this.ghostCrews$crewIndex = crewIndex;
        this.ghostCrews$ensureWalkGoal();
    }

    @Override
    public void ghostCrews$ensureWalkGoal() {
        if (this.ghostCrews$hasWalkGoal) {
            return;
        }

        this.ghostCrews$hasWalkGoal = true;
        PathfinderMob self = (PathfinderMob) (Object) this;
        ((MobEntityAccessor) self).ghostCrews$getGoalSelector().addGoal(5, new MoveTowardsRestrictionGoal(self, 1.0));
    }

    @Inject(method = "addAdditionalSaveData", at = @At("TAIL"))
    private void ghostCrews$writeWreck(ValueOutput view, CallbackInfo ci) {
        if (this.ghostCrews$hasWreck) {
            view.putLong("ghost_crews:wreck", this.ghostCrews$wreck);
            view.putInt("ghost_crews:crew_index", this.ghostCrews$crewIndex);
        }
    }

    @Inject(method = "readAdditionalSaveData", at = @At("TAIL"))
    private void ghostCrews$readWreck(ValueInput view, CallbackInfo ci) {
        view.getLong("ghost_crews:wreck").ifPresent(wreck -> {
            this.ghostCrews$hasWreck = true;
            this.ghostCrews$wreck = wreck;
            this.ghostCrews$crewIndex = view.getIntOr("ghost_crews:crew_index", 0);
        });
    }

    @Inject(method = "tick", at = @At("HEAD"))
    private void ghostCrews$validateCrew(CallbackInfo ci) {
        if (!this.ghostCrews$hasWreck) {
            return;
        }

        Entity self = (Entity) (Object) this;

        if (self.tickCount % 100 != 0) {
            return;
        }

        if (self.level() instanceof ServerLevel serverWorld) {
            WreckManager.validateCrewMember(serverWorld, self, this.ghostCrews$wreck, this.ghostCrews$crewIndex);
        }
    }
}
