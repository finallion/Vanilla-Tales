package com.lion.golempatrol.access;

import com.lion.golempatrol.advancement.Advancements;
import com.lion.golempatrol.config.GolemPatrolConfig;
import com.lion.golempatrol.village.NaturalVillage;
import net.minecraft.entity.Entity;
import net.minecraft.entity.passive.IronGolemEntity;
import net.minecraft.server.network.ServerPlayerEntity;
import net.minecraft.server.world.ServerWorld;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.Box;
import org.jetbrains.annotations.Nullable;

import java.util.List;
import java.util.UUID;

public record BellCall(@Nullable UUID ringerUuid, BlockPos bellPos, long expiryTick) {
    public static void notifyGolems(@Nullable Entity ringer, ServerWorld world, BlockPos pos) {
        GolemPatrolConfig config = GolemPatrolConfig.get();
        if (!config.bellCallEnabled) return;

        BlockPos bellPos = pos.toImmutable();
        long expiryTick = world.getTime() + 400;
        double range = config.bellCallRange;
        double rangeSq = range * range;
        List<IronGolemEntity> golems = world.getEntitiesByClass(IronGolemEntity.class, new Box(bellPos).expand(range),
            golem -> golem.getBlockPos().getSquaredDistance(bellPos) <= rangeSq
                && NaturalVillage.isInside(world, golem.getBlockPos()));
        for (IronGolemEntity golem : golems) {
            ((GolemBellCallAccess) golem).golempatrol$setBellCall(ringer, bellPos, expiryTick);
        }
        if (!golems.isEmpty() && ringer instanceof ServerPlayerEntity player) {
            Advancements.grant(player, "rally_the_guard");
        }
    }
}
