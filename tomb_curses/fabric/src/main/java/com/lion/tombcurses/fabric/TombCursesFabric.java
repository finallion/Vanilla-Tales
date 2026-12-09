package com.lion.tombcurses.fabric;

import com.lion.tombcurses.TombCurses;
import com.lion.tombcurses.command.TombCursesCommand;
import com.lion.tombcurses.curse.CurseManager;
import com.lion.tombcurses.curse.CurseTrigger;
import net.fabricmc.api.ModInitializer;
import net.fabricmc.fabric.api.command.v2.CommandRegistrationCallback;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerEntityEvents;
import net.fabricmc.fabric.api.entity.event.v1.ServerLivingEntityEvents;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerTickEvents;
import net.fabricmc.fabric.api.event.player.PlayerBlockBreakEvents;
import net.fabricmc.fabric.api.event.player.UseBlockCallback;
import net.minecraft.server.network.ServerPlayerEntity;
import net.minecraft.server.world.ServerWorld;
import net.minecraft.util.ActionResult;

public class TombCursesFabric implements ModInitializer {
    @Override
    public void onInitialize() {
        TombCurses.init();
        CommandRegistrationCallback.EVENT.register((dispatcher, registryAccess, environment) ->
                TombCursesCommand.register(dispatcher));
        UseBlockCallback.EVENT.register((player, world, hand, hitResult) -> {
            if (player instanceof ServerPlayerEntity serverPlayer && world instanceof ServerWorld serverWorld) {
                CurseTrigger.onChestUsed(serverPlayer, serverWorld, hitResult.getBlockPos());
            }

            return ActionResult.PASS;
        });
        PlayerBlockBreakEvents.BEFORE.register((world, player, pos, state, blockEntity) -> {
            if (player instanceof ServerPlayerEntity serverPlayer && world instanceof ServerWorld serverWorld) {
                CurseTrigger.onChestTouched(serverPlayer, serverWorld, pos);
            }

            return true;
        });
        ServerTickEvents.END_WORLD_TICK.register(CurseManager::tick);
        ServerEntityEvents.ENTITY_LOAD.register(CurseManager::onEntityLoad);
        ServerLivingEntityEvents.MOB_CONVERSION.register((previous, converted, keepEquipment) ->
                CurseManager.onConversion(previous, converted));
        ServerLivingEntityEvents.AFTER_DEATH.register((entity, source) -> CurseManager.onDeath(entity));
    }
}
