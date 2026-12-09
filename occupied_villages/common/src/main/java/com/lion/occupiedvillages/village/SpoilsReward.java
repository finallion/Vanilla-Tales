package com.lion.occupiedvillages.village;

import com.lion.occupiedvillages.OccupiedVillages;
import java.util.ArrayList;
import java.util.List;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.Identifier;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.storage.loot.LootParams;
import net.minecraft.world.level.storage.loot.LootTable;
import net.minecraft.world.level.storage.loot.parameters.LootContextParamSets;
import net.minecraft.world.level.storage.loot.parameters.LootContextParams;
import net.minecraft.world.phys.Vec3;

/// Builds the Spoils chest reward on top of the recovered stash: emeralds for the garrison size,
/// a totem if an evoker led part of it, and the datapack's own chance roll.
public final class SpoilsReward {
    private static final Identifier LOOT_TABLE_ID = Identifier.fromNamespaceAndPath(OccupiedVillages.MOD_ID, "spoils_reward");

    private SpoilsReward() {}

    public static List<ItemStack> build(ServerLevel world, VillageRecord record) {
        List<ItemStack> reward = new ArrayList<>();

        if (record.initialGarrison > 0) {
            reward.add(new ItemStack(Items.EMERALD, record.initialGarrison));
        }

        if (record.hadEvoker) {
            reward.add(new ItemStack(Items.TOTEM_OF_UNDYING));
        }

        LootTable table = world.getServer().reloadableRegistries()
            .getLootTable(ResourceKey.create(Registries.LOOT_TABLE, LOOT_TABLE_ID));
        LootParams params = new LootParams.Builder(world)
            .withParameter(LootContextParams.ORIGIN, Vec3.atCenterOf(record.bellPos))
            .create(LootContextParamSets.CHEST);
        reward.addAll(table.getRandomItems(params));
        return reward;
    }
}
