package com.lion.pacifiedoutposts.outpost;

import it.unimi.dsi.fastutil.ints.IntList;
import net.minecraft.component.DataComponentTypes;
import net.minecraft.component.type.FireworkExplosionComponent;
import net.minecraft.component.type.FireworksComponent;
import net.minecraft.entity.projectile.FireworkRocketEntity;
import net.minecraft.item.ItemStack;
import net.minecraft.item.Items;
import net.minecraft.server.world.ServerWorld;
import net.minecraft.util.DyeColor;
import net.minecraft.util.math.BlockBox;

import java.util.List;

public final class FireworkLauncher {
    private FireworkLauncher() {}

    public static void launchAbove(ServerWorld world, BlockBox tower) {
        ItemStack stack = new ItemStack(Items.FIREWORK_ROCKET);
        FireworkExplosionComponent explosion = new FireworkExplosionComponent(
                FireworkExplosionComponent.Type.LARGE_BALL,
                IntList.of(DyeColor.WHITE.getFireworkColor(), DyeColor.LIGHT_GRAY.getFireworkColor()),
                IntList.of(),
                false,
                false
        );
        stack.set(DataComponentTypes.FIREWORKS, new FireworksComponent(1, List.of(explosion)));
        double x = (tower.getMinX() + tower.getMaxX() + 1) / 2.0;
        double z = (tower.getMinZ() + tower.getMaxZ() + 1) / 2.0;
        world.spawnEntity(new FireworkRocketEntity(world, x, tower.getMaxY() + 3, z, stack));
    }
}
