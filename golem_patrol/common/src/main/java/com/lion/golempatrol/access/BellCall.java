package com.lion.golempatrol.access;

import com.lion.golempatrol.advancement.Advancements;
import com.lion.golempatrol.config.GolemPatrolConfig;
import com.lion.golempatrol.village.NaturalVillage;
import org.jetbrains.annotations.Nullable;

import java.util.List;
import java.util.UUID;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.animal.golem.IronGolem;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.levelgen.structure.StructureStart;

public record BellCall(@Nullable UUID ringerUuid, BlockPos bellPos, long expiryTick) {
    /// Only a player's ring calls the golems, and only those of the bell's own village.
    public static void notifyGolems(@Nullable Entity ringer, ServerLevel world, BlockPos pos) {
        GolemPatrolConfig config = GolemPatrolConfig.get();

        if (!config.bellCallEnabled || !(ringer instanceof ServerPlayer)) {
            return;
        }

        BlockPos bellPos = pos.immutable();
        StructureStart start = NaturalVillage.findStart(world, bellPos);

        if (start == null) {
            return;
        }

        ChunkPos village = start.getChunkPos();
        long expiryTick = world.getGameTime() + 400;
        List<IronGolem> golems = world.getEntitiesOfClass(
                IronGolem.class,
                NaturalVillage.searchBox(start.getBoundingBox()),
                golem -> village.equals(NaturalVillage.villageId(world, golem.blockPosition()))
        );
        for (IronGolem golem : golems) {
            ((GolemBellCallAccess) golem).golempatrol$setBellCall(ringer, bellPos, expiryTick);
        }

        if (!golems.isEmpty() && ringer instanceof ServerPlayer player) {
            Advancements.grant(player, "rally_the_guard");
        }
    }
}
