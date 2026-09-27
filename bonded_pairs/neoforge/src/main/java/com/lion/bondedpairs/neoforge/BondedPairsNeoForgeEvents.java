package com.lion.bondedpairs.forge;

import com.lion.bondedpairs.BondDeath;
import com.lion.bondedpairs.BondedPairs;
import com.lion.bondedpairs.BondedPairsCommand;
import net.minecraftforge.event.RegisterCommandsEvent;
import net.minecraftforge.event.entity.living.LivingDeathEvent;
import net.minecraftforge.eventbus.api.EventPriority;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;

@Mod.EventBusSubscriber(modid = BondedPairs.MOD_ID, bus = Mod.EventBusSubscriber.Bus.FORGE)
public final class BondedPairsForgeEvents {
    private BondedPairsForgeEvents() {}

    @SubscribeEvent
    public static void onRegisterCommands(RegisterCommandsEvent event) {
        BondedPairsCommand.register(event.getDispatcher());
    }

    @SubscribeEvent(priority = EventPriority.LOWEST)
    public static void onLivingDeath(LivingDeathEvent event) {
        BondDeath.onDeath(event.getEntity(), event.getSource());
    }
}
