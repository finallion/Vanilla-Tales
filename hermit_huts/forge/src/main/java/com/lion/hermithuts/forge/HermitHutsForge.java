package com.lion.hermithuts.forge;

import com.lion.hermithuts.HermitHuts;
import com.lion.hermithuts.command.HermitHutsCommand;
import com.lion.hermithuts.structure.HermitHutStructures;
import net.minecraft.registry.RegistryKeys;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.ServerTask;
import net.minecraft.server.world.ServerWorld;
import com.lion.hermithuts.structure.HermitTrades;
import net.minecraft.entity.passive.VillagerEntity;
import net.minecraftforge.common.MinecraftForge;
import net.minecraftforge.event.entity.EntityJoinLevelEvent;
import net.minecraftforge.event.RegisterCommandsEvent;
import net.minecraftforge.fml.common.Mod;
import net.minecraftforge.fml.javafmlmod.FMLJavaModLoadingContext;
import net.minecraftforge.registries.RegisterEvent;

@Mod(HermitHuts.MOD_ID)
public class HermitHutsForge {
    public HermitHutsForge() {
        HermitHuts.init();
        FMLJavaModLoadingContext.get().getModEventBus().addListener(HermitHutsForge::register);
        MinecraftForge.EVENT_BUS.addListener(HermitHutsForge::onEntityJoin);
        MinecraftForge.EVENT_BUS.addListener((RegisterCommandsEvent event) ->
                HermitHutsCommand.register(event.getDispatcher()));
    }

    /// The join event fires before the chunk is ready. Run the trade setup on the next tick.
    private static void onEntityJoin(EntityJoinLevelEvent event) {
        if (!(event.getLevel() instanceof ServerWorld world) || !(event.getEntity() instanceof VillagerEntity villager)) {
            return;
        }

        MinecraftServer server = world.getServer();
        server.send(new ServerTask(server.getTicks(), () -> {
            if (!villager.isRemoved()) {
                HermitTrades.prepareIfPending(villager);
            }
        }));
    }

    private static void register(RegisterEvent event) {
        event.register(
                RegistryKeys.STRUCTURE_TYPE,
                helper ->
                helper.register(HermitHutStructures.STRUCTURE_ID, HermitHutStructures.STRUCTURE_TYPE)
        );
        event.register(
                RegistryKeys.STRUCTURE_PIECE,
                helper ->
                helper.register(HermitHutStructures.PIECE_ID, HermitHutStructures.PIECE_TYPE)
        );
    }
}
