package com.lion.tombcurses.forge;

import com.lion.tombcurses.TombCurses;
import com.lion.tombcurses.command.TombCursesCommand;
import com.lion.tombcurses.curse.CurseManager;
import com.lion.tombcurses.curse.CurseTrigger;
import net.minecraft.server.network.ServerPlayerEntity;
import net.minecraft.server.world.ServerWorld;
import net.minecraftforge.common.MinecraftForge;
import net.minecraftforge.event.RegisterCommandsEvent;
import net.minecraftforge.event.TickEvent;
import net.minecraftforge.event.entity.EntityJoinLevelEvent;
import net.minecraftforge.event.entity.living.LivingConversionEvent;
import net.minecraftforge.event.entity.living.LivingDeathEvent;
import net.minecraftforge.event.entity.player.PlayerInteractEvent;
import net.minecraftforge.event.level.BlockEvent;
import net.minecraftforge.eventbus.api.Event;
import net.minecraftforge.eventbus.api.EventPriority;
import net.minecraftforge.fml.common.Mod;

@Mod(TombCurses.MOD_ID)
public class TombCursesForge {
    public TombCursesForge() {
        TombCurses.init();
        MinecraftForge.EVENT_BUS.addListener((RegisterCommandsEvent event) ->
                TombCursesCommand.register(event.getDispatcher()));
        MinecraftForge.EVENT_BUS.addListener(EventPriority.LOWEST, (PlayerInteractEvent.RightClickBlock event) -> {
            if (event.getUseBlock() == Event.Result.DENY) {
                return;
            }

            if (event.getEntity() instanceof ServerPlayerEntity player && event.getLevel() instanceof ServerWorld world) {
                CurseTrigger.onChestUsed(player, world, event.getPos());
            }
        });
        MinecraftForge.EVENT_BUS.addListener(EventPriority.LOWEST, (BlockEvent.BreakEvent event) -> {
            if (event.getPlayer() instanceof ServerPlayerEntity player && event.getLevel() instanceof ServerWorld world) {
                CurseTrigger.onChestTouched(player, world, event.getPos());
            }
        });
        MinecraftForge.EVENT_BUS.addListener((TickEvent.LevelTickEvent event) -> {
            if (event.phase == TickEvent.Phase.END && event.level instanceof ServerWorld world) {
                CurseManager.tick(world);
            }
        });
        MinecraftForge.EVENT_BUS.addListener((EntityJoinLevelEvent event) -> {
            if (event.getLevel() instanceof ServerWorld world) {
                CurseManager.onEntityLoad(event.getEntity(), world);
            }
        });
        MinecraftForge.EVENT_BUS.addListener((LivingConversionEvent.Post event) ->
                CurseManager.onConversion(event.getEntity(), event.getOutcome()));
        MinecraftForge.EVENT_BUS.addListener(
                EventPriority.LOWEST,
                (LivingDeathEvent event) ->
                CurseManager.onDeath(event.getEntity())
        );
    }
}
