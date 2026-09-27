package com.lion.bondedpairs.neoforge;

import com.lion.bondedpairs.BondDeath;
import com.lion.bondedpairs.BondedPairs;
import com.lion.bondedpairs.BondedPairsCommand;
import net.neoforged.neoforge.event.RegisterCommandsEvent;
import net.neoforged.neoforge.event.entity.living.LivingDeathEvent;
import net.neoforged.bus.api.EventPriority;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;

@EventBusSubscriber(modid = BondedPairs.MOD_ID)
public final class BondedPairsNeoForgeEvents {
    private BondedPairsNeoForgeEvents() {}

    @SubscribeEvent
    public static void onRegisterCommands(RegisterCommandsEvent event) {
        BondedPairsCommand.register(event.getDispatcher());
    }

    @SubscribeEvent(priority = EventPriority.LOWEST)
    public static void onLivingDeath(LivingDeathEvent event) {
        BondDeath.onDeath(event.getEntity(), event.getSource());
    }
}
