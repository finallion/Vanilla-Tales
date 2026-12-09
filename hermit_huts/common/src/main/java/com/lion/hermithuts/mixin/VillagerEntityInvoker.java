package com.lion.hermithuts.mixin;

import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.npc.villager.Villager;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.gen.Invoker;

@Mixin(Villager.class)
public interface VillagerEntityInvoker {
    @Invoker("updateTrades")
    void hermitHuts$fillRecipes(ServerLevel world);
}
