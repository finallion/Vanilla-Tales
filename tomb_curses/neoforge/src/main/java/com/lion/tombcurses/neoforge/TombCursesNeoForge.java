package com.lion.tombcurses.neoforge;

import com.lion.tombcurses.TombCurses;
import com.lion.tombcurses.command.TombCursesCommand;
import com.lion.tombcurses.curse.CurseManager;
import com.lion.tombcurses.curse.CurseTrigger;
import net.minecraft.server.network.ServerPlayerEntity;
import net.minecraft.server.world.ServerWorld;
import net.neoforged.bus.api.EventPriority;
import net.neoforged.fml.common.Mod;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.common.util.TriState;
import net.neoforged.neoforge.event.RegisterCommandsEvent;
import net.neoforged.neoforge.event.entity.EntityJoinLevelEvent;
import net.neoforged.neoforge.event.entity.living.LivingConversionEvent;
import net.neoforged.neoforge.event.entity.living.LivingDeathEvent;
import net.neoforged.neoforge.event.entity.player.PlayerInteractEvent;
import net.neoforged.neoforge.event.level.BlockEvent;
import net.neoforged.neoforge.event.tick.LevelTickEvent;

@Mod(TombCurses.MOD_ID)
public class TombCursesNeoForge {
    public TombCursesNeoForge() {
        TombCurses.init();
        NeoForge.EVENT_BUS.addListener((RegisterCommandsEvent event) ->
                TombCursesCommand.register(event.getDispatcher()));
        NeoForge.EVENT_BUS.addListener(EventPriority.LOWEST, (PlayerInteractEvent.RightClickBlock event) -> {
            if (event.getUseBlock() == TriState.FALSE) {
                return;
            }

            if (event.getEntity() instanceof ServerPlayerEntity player && event.getLevel() instanceof ServerWorld world) {
                CurseTrigger.onChestUsed(player, world, event.getPos());
            }
        });
        NeoForge.EVENT_BUS.addListener(EventPriority.LOWEST, (BlockEvent.BreakEvent event) -> {
            if (event.getPlayer() instanceof ServerPlayerEntity player && event.getLevel() instanceof ServerWorld world) {
                CurseTrigger.onChestTouched(player, world, event.getPos());
            }
        });
        NeoForge.EVENT_BUS.addListener((LevelTickEvent.Post event) -> {
            if (event.getLevel() instanceof ServerWorld world) {
                CurseManager.tick(world);
            }
        });
        NeoForge.EVENT_BUS.addListener((EntityJoinLevelEvent event) -> {
            if (event.getLevel() instanceof ServerWorld world) {
                CurseManager.onEntityLoad(event.getEntity(), world);
            }
        });
        NeoForge.EVENT_BUS.addListener((LivingConversionEvent.Post event) ->
                CurseManager.onConversion(event.getEntity(), event.getOutcome()));
        NeoForge.EVENT_BUS.addListener(
                EventPriority.LOWEST,
                (LivingDeathEvent event) ->
                CurseManager.onDeath(event.getEntity())
        );
    }
}
