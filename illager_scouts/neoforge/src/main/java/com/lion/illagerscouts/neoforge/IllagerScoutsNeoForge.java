package com.lion.illagerscouts.neoforge;

import com.lion.illagerscouts.IllagerScouts;
import com.lion.illagerscouts.command.IllagerScoutsCommand;
import com.lion.illagerscouts.village.ForecastService;
import net.minecraft.server.world.ServerWorld;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.event.RegisterCommandsEvent;
import net.neoforged.neoforge.event.tick.LevelTickEvent;
import net.neoforged.neoforge.event.entity.living.LivingDeathEvent;
import net.neoforged.bus.api.EventPriority;
import net.neoforged.fml.common.Mod;

@Mod(IllagerScouts.MOD_ID)
public class IllagerScoutsNeoForge {
    public IllagerScoutsNeoForge() {
        IllagerScouts.init();
        NeoForge.EVENT_BUS.addListener(this::onRegisterCommands);
        NeoForge.EVENT_BUS.addListener(this::onWorldTick);
        NeoForge.EVENT_BUS.addListener(EventPriority.LOWEST, this::onLivingDeath);
    }

    private void onRegisterCommands(RegisterCommandsEvent event) {
        IllagerScoutsCommand.register(event.getDispatcher());
    }

    private void onWorldTick(LevelTickEvent.Post event) {
        if (event.getLevel() instanceof ServerWorld world) {
            ForecastService.onEndWorldTick(world);
        }
    }

    private void onLivingDeath(LivingDeathEvent event) {
        ForecastService.onLivingDeath(event.getEntity(), event.getSource());
    }
}
