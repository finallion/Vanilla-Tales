package com.lion.ghostcrews.mixin;

import com.lion.ghostcrews.access.GhostCrewDrownedAccess;
import com.lion.ghostcrews.wreck.WreckManager;
import net.minecraft.entity.Entity;
import net.minecraft.entity.ai.goal.GoToWalkTargetGoal;
import net.minecraft.entity.mob.PathAwareEntity;
import net.minecraft.entity.mob.ZombieEntity;
import net.minecraft.server.world.ServerWorld;
import net.minecraft.storage.ReadView;
import net.minecraft.storage.WriteView;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(ZombieEntity.class)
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
        PathAwareEntity self = (PathAwareEntity) (Object) this;
        ((MobEntityAccessor) self).ghostCrews$getGoalSelector().add(5, new GoToWalkTargetGoal(self, 1.0));
    }

    @Inject(method = "writeCustomData", at = @At("TAIL"))
    private void ghostCrews$writeWreck(WriteView view, CallbackInfo ci) {
        if (this.ghostCrews$hasWreck) {
            view.putLong("ghost_crews:wreck", this.ghostCrews$wreck);
            view.putInt("ghost_crews:crew_index", this.ghostCrews$crewIndex);
        }
    }

    @Inject(method = "readCustomData", at = @At("TAIL"))
    private void ghostCrews$readWreck(ReadView view, CallbackInfo ci) {
        view.getOptionalLong("ghost_crews:wreck").ifPresent(wreck -> {
            this.ghostCrews$hasWreck = true;
            this.ghostCrews$wreck = wreck;
            this.ghostCrews$crewIndex = view.getInt("ghost_crews:crew_index", 0);
        });
    }

    @Inject(method = "tick", at = @At("HEAD"))
    private void ghostCrews$validateCrew(CallbackInfo ci) {
        if (!this.ghostCrews$hasWreck) {
            return;
        }

        Entity self = (Entity) (Object) this;

        if (self.age % 100 != 0) {
            return;
        }

        if (self.getEntityWorld() instanceof ServerWorld serverWorld) {
            WreckManager.validateCrewMember(serverWorld, self, this.ghostCrews$wreck, this.ghostCrews$crewIndex);
        }
    }
}
