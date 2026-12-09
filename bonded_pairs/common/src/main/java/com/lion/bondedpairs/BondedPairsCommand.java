package com.lion.bondedpairs;

import com.lion.bondedpairs.access.BondedPairAccess;
import com.mojang.brigadier.CommandDispatcher;
import com.mojang.brigadier.context.CommandContext;
import java.util.Comparator;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.commands.Commands;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.permissions.Permission;
import net.minecraft.server.permissions.PermissionLevel;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;

public final class BondedPairsCommand {
    private BondedPairsCommand() {}

    public static void register(CommandDispatcher<CommandSourceStack> dispatcher) {
        dispatcher.register(Commands.literal("bondedpairs")
                .requires(source -> source.permissions().hasPermission(new Permission.HasCommandLevel(PermissionLevel.GAMEMASTERS)))
                .then(Commands.literal("bond").executes(BondedPairsCommand::bond)));
    }

    private static int bond(CommandContext<CommandSourceStack> context) {
        CommandSourceStack source = context.getSource();
        ServerLevel world = source.getLevel();
        Vec3 origin = source.getPosition();
        AABB box = new AABB(origin.x - 16, origin.y - 16, origin.z - 16, origin.x + 16, origin.y + 16, origin.z + 16);
        List<Mob> candidates = world.getEntitiesOfClass(
                Mob.class,
                box,
                mob ->
                !mob.hasCustomName()
                        && mob.getType().builtInRegistryHolder().is(NaturalBonding.CAN_BOND)
                        && ((BondedPairAccess) mob).bondedPairs$getPartner() == null
                        && mob.distanceToSqr(origin.x, origin.y, origin.z) <= 256.0
        );
        candidates.sort(Comparator.comparingDouble(mob -> mob.distanceToSqr(origin.x, origin.y, origin.z)));

        Map<EntityType<?>, Mob> seen = new HashMap<>();
        for (Mob mob : candidates) {
            Mob first = seen.get(mob.getType());

            if (first != null) {
                String name = BondPairing.bond(world, first, mob);
                source.sendSuccess(
                        () -> Component.literal("Bonded two ").append(mob.getType().getDescription())
                        .append(Component.literal(" as " + name)),
                        true
                );
                return 1;
            }

            seen.put(mob.getType(), mob);
        }
        source.sendFailure(Component.literal("No two unbonded mobs of the same kind within 16 blocks."));
        return 0;
    }
}
