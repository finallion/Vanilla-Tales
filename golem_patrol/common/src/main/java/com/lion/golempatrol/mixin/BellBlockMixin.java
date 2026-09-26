package com.lion.golempatrol.mixin;

import com.lion.golempatrol.access.GolemBellCallAccess;
import com.lion.golempatrol.advancement.Advancements;
import com.lion.golempatrol.config.GolemPatrolConfig;
import net.minecraft.block.BellBlock;
import net.minecraft.entity.Entity;
import net.minecraft.entity.passive.IronGolemEntity;
import net.minecraft.server.network.ServerPlayerEntity;
import net.minecraft.server.world.ServerWorld;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.Box;
import net.minecraft.util.math.Direction;
import net.minecraft.world.World;
import org.jetbrains.annotations.Nullable;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

import java.util.List;

/// Notifies every iron golem near a bell whenever it rings.
@Mixin(BellBlock.class)
public abstract class BellBlockMixin {
    @Inject(
        method = "ring(Lnet/minecraft/entity/Entity;Lnet/minecraft/world/World;Lnet/minecraft/util/math/BlockPos;Lnet/minecraft/util/math/Direction;)Z",
        at = @At("RETURN")
    )
    private void golempatrol$onRing(@Nullable Entity entity, World world, BlockPos pos, @Nullable Direction direction, CallbackInfoReturnable<Boolean> cir) {
        if (!cir.getReturnValue() || !(world instanceof ServerWorld serverWorld)) return;
        GolemPatrolConfig config = GolemPatrolConfig.get();
        if (!config.bellCallEnabled) return;

        BlockPos bellPos = pos.toImmutable();
        long expiryTick = serverWorld.getTime() + 400;
        double range = config.bellCallRange;
        double rangeSq = range * range;
        List<IronGolemEntity> golems = serverWorld.getEntitiesByClass(IronGolemEntity.class, new Box(bellPos).expand(range),
            golem -> golem.getBlockPos().getSquaredDistance(bellPos) <= rangeSq);
        for (IronGolemEntity golem : golems) {
            ((GolemBellCallAccess) golem).golempatrol$setBellCall(entity, bellPos, expiryTick);
        }
        if (!golems.isEmpty() && entity instanceof ServerPlayerEntity player) {
            Advancements.grant(player, "rally_the_guard");
        }
    }
}
