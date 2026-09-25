package com.lion.ghostcrews.mixin;

import com.lion.ghostcrews.access.GhostCrewDrownedAccess;
import com.lion.ghostcrews.wreck.WreckManager;
import net.minecraft.entity.Entity;
import net.minecraft.entity.EntityType;
import net.minecraft.entity.LivingEntity;
import net.minecraft.entity.damage.DamageSource;
import net.minecraft.entity.mob.DrownedEntity;
import net.minecraft.entity.player.PlayerEntity;
import net.minecraft.server.world.ServerWorld;
import net.minecraft.world.World;
import org.objectweb.asm.Opcodes;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(LivingEntity.class)
public abstract class LivingEntityMixin extends Entity {

    private LivingEntityMixin(EntityType<?> type, World world) {
        super(type, world);
    }

    @Inject(method = "onDeath",
            at = @At(value = "FIELD", target = "Lnet/minecraft/entity/LivingEntity;dead:Z", opcode = Opcodes.PUTFIELD))
    private void ghostCrews$onCrewDeath(DamageSource source, CallbackInfo ci) {
        Entity self = this;
        if (this.getWorld() instanceof ServerWorld serverWorld
                && this instanceof GhostCrewDrownedAccess access
                && access.ghostCrews$hasWreck()
                && self instanceof DrownedEntity drowned) {
            WreckManager.onCrewDeath(serverWorld, drowned, access.ghostCrews$getWreck(),
                    access.ghostCrews$getCrewIndex(), source.getAttacker() instanceof PlayerEntity);
        }
    }

    @Inject(method = "tick", at = @At("HEAD"))
    private void ghostCrews$validateCrew(CallbackInfo ci) {
        if (this.age % 100 == 0
                && this instanceof GhostCrewDrownedAccess access
                && access.ghostCrews$hasWreck()
                && this.getWorld() instanceof ServerWorld serverWorld) {
            WreckManager.validateCrewMember(serverWorld, this, access.ghostCrews$getWreck(), access.ghostCrews$getCrewIndex());
        }
    }
}
