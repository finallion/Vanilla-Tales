package com.lion.bondedpairs.mixin;

import com.lion.bondedpairs.BondPairing;
import com.lion.bondedpairs.NaturalBonding;
import com.lion.bondedpairs.access.BondedPairAccess;
import com.mojang.brigadier.CommandDispatcher;
import com.mojang.brigadier.context.CommandContext;
import net.minecraft.command.CommandRegistryAccess;
import net.minecraft.entity.EntityType;
import net.minecraft.entity.mob.MobEntity;
import net.minecraft.server.command.CommandManager;
import net.minecraft.server.command.ServerCommandSource;
import net.minecraft.server.world.ServerWorld;
import net.minecraft.text.Text;
import net.minecraft.util.math.Box;
import net.minecraft.util.math.Vec3d;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

import java.util.Comparator;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

@Mixin(CommandManager.class)
public abstract class CommandManagerMixin {
    @Shadow
    @Final
    private CommandDispatcher<ServerCommandSource> dispatcher;

    @Inject(method = "<init>", at = @At("TAIL"))
    private void bondedPairs$registerCommand(CommandManager.RegistrationEnvironment environment,
                                              CommandRegistryAccess registryAccess, CallbackInfo ci) {
        this.dispatcher.register(CommandManager.literal("bondedpairs")
                .requires(source -> source.hasPermissionLevel(2))
                .then(CommandManager.literal("bond").executes(CommandManagerMixin::bondedPairs$bond)));
    }

    @Unique
    private static int bondedPairs$bond(CommandContext<ServerCommandSource> context) {
        ServerCommandSource source = context.getSource();
        ServerWorld world = source.getWorld();
        Vec3d origin = source.getPosition();
        Box box = new Box(origin.x - 16, origin.y - 16, origin.z - 16, origin.x + 16, origin.y + 16, origin.z + 16);
        List<MobEntity> candidates = world.getEntitiesByClass(MobEntity.class, box, mob ->
                !mob.hasCustomName()
                        && mob.getType().isIn(NaturalBonding.CAN_BOND)
                        && ((BondedPairAccess) mob).bondedPairs$getPartner() == null
                        && mob.squaredDistanceTo(origin.x, origin.y, origin.z) <= 256.0);
        candidates.sort(Comparator.comparingDouble(mob -> mob.squaredDistanceTo(origin.x, origin.y, origin.z)));

        Map<EntityType<?>, MobEntity> seen = new HashMap<>();
        for (MobEntity mob : candidates) {
            MobEntity first = seen.get(mob.getType());
            if (first != null) {
                String name = BondPairing.bond(world, first, mob);
                source.sendFeedback(() -> Text.literal("Bonded two ").append(mob.getType().getName())
                        .append(Text.literal(" as " + name)), true);
                return 1;
            }
            seen.put(mob.getType(), mob);
        }
        source.sendError(Text.literal("No two unbonded mobs of the same kind within 16 blocks."));
        return 0;
    }
}
