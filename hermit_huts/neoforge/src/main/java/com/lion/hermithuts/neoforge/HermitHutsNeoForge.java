package com.lion.hermithuts.neoforge;

import com.lion.hermithuts.HermitHuts;
import com.lion.hermithuts.command.HermitHutsCommand;
import com.lion.hermithuts.structure.HermitHutStructures;
import com.lion.hermithuts.structure.HermitTrades;
import net.minecraft.core.registries.Registries;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.TickTask;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.npc.villager.Villager;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.fml.common.Mod;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.event.RegisterCommandsEvent;
import net.neoforged.neoforge.event.entity.EntityJoinLevelEvent;
import net.neoforged.neoforge.registries.RegisterEvent;

@Mod(HermitHuts.MOD_ID)
public class HermitHutsNeoForge {
    public HermitHutsNeoForge(IEventBus modBus) {
        HermitHuts.init();
        modBus.addListener(HermitHutsNeoForge::register);
        NeoForge.EVENT_BUS.addListener(HermitHutsNeoForge::onEntityJoin);
        NeoForge.EVENT_BUS.addListener((RegisterCommandsEvent event) ->
                HermitHutsCommand.register(event.getDispatcher()));
    }

    /// The join event fires before the chunk is ready. Run the trade setup on the next tick.
    private static void onEntityJoin(EntityJoinLevelEvent event) {
        if (!(event.getLevel() instanceof ServerLevel world) || !(event.getEntity() instanceof Villager villager)) {
            return;
        }

        MinecraftServer server = world.getServer();
        server.schedule(new TickTask(server.getTickCount(), () -> {
            if (!villager.isRemoved()) {
                HermitTrades.prepareIfPending(villager);
            }
        }));
    }

    private static void register(RegisterEvent event) {
        event.register(
                Registries.STRUCTURE_TYPE,
                helper ->
                helper.register(HermitHutStructures.STRUCTURE_ID, HermitHutStructures.STRUCTURE_TYPE)
        );
        event.register(
                Registries.STRUCTURE_PIECE,
                helper ->
                helper.register(HermitHutStructures.PIECE_ID, HermitHutStructures.PIECE_TYPE)
        );
    }
}
