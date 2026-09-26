package com.lion.illagerscouts.forge;

import com.lion.illagerscouts.IllagerScouts;
import com.lion.illagerscouts.command.IllagerScoutsCommand;
import com.lion.illagerscouts.village.ForecastService;
import net.minecraft.server.world.ServerWorld;
import net.minecraftforge.common.MinecraftForge;
import net.minecraftforge.event.RegisterCommandsEvent;
import net.minecraftforge.event.TickEvent;
import net.minecraftforge.event.entity.living.LivingDeathEvent;
import net.minecraftforge.eventbus.api.EventPriority;
import net.minecraftforge.fml.common.Mod;

@Mod(IllagerScouts.MOD_ID)
public class IllagerScoutsForge {
    public IllagerScoutsForge() {
        IllagerScouts.init();
        MinecraftForge.EVENT_BUS.addListener(this::onRegisterCommands);
        MinecraftForge.EVENT_BUS.addListener(this::onWorldTick);
        MinecraftForge.EVENT_BUS.addListener(EventPriority.LOWEST, this::onLivingDeath);
    }

    private void onRegisterCommands(RegisterCommandsEvent event) {
        IllagerScoutsCommand.register(event.getDispatcher());
    }

    private void onWorldTick(TickEvent.LevelTickEvent event) {
        if (event.phase == TickEvent.Phase.END && event.level instanceof ServerWorld world) {
            ForecastService.onEndWorldTick(world);
        }
    }

    private void onLivingDeath(LivingDeathEvent event) {
        ForecastService.onLivingDeath(event.getEntity(), event.getSource());
    }
}
