package com.lion.occupiedvillages.village;

import com.lion.occupiedvillages.OccupiedVillages;
import net.minecraft.item.ItemStack;
import net.minecraft.item.Items;
import net.minecraft.loot.LootTable;
import net.minecraft.loot.context.LootContextParameterSet;
import net.minecraft.loot.context.LootContextParameters;
import net.minecraft.loot.context.LootContextTypes;
import net.minecraft.registry.RegistryKey;
import net.minecraft.registry.RegistryKeys;
import net.minecraft.server.world.ServerWorld;
import net.minecraft.util.Identifier;
import net.minecraft.util.math.Vec3d;

import java.util.ArrayList;
import java.util.List;

/// Builds the Spoils chest reward on top of the recovered stash: emeralds for the garrison size,
/// a totem if an evoker led part of it, and the datapack's own chance roll.
public final class SpoilsReward {
    private static final Identifier LOOT_TABLE_ID = Identifier.of(OccupiedVillages.MOD_ID, "spoils_reward");

    private SpoilsReward() {}

    public static List<ItemStack> build(ServerWorld world, VillageRecord record) {
        List<ItemStack> reward = new ArrayList<>();

        if (record.initialGarrison > 0) {
            reward.add(new ItemStack(Items.EMERALD, record.initialGarrison));
        }

        if (record.hadEvoker) {
            reward.add(new ItemStack(Items.TOTEM_OF_UNDYING));
        }

        LootTable table = world.getServer().getReloadableRegistries()
            .getLootTable(RegistryKey.of(RegistryKeys.LOOT_TABLE, LOOT_TABLE_ID));
        LootContextParameterSet params = new LootContextParameterSet.Builder(world)
            .add(LootContextParameters.ORIGIN, Vec3d.ofCenter(record.bellPos))
            .build(LootContextTypes.CHEST);
        reward.addAll(table.generateLoot(params));
        return reward;
    }
}
