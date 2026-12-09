package com.lion.pacifiedoutposts.outpost;

import it.unimi.dsi.fastutil.ints.IntList;
import java.util.List;
import net.minecraft.core.component.DataComponents;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.projectile.FireworkRocketEntity;
import net.minecraft.world.item.DyeColor;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.component.FireworkExplosion;
import net.minecraft.world.item.component.Fireworks;
import net.minecraft.world.level.levelgen.structure.BoundingBox;

public final class FireworkLauncher {
    private FireworkLauncher() {}

    public static void launchAbove(ServerLevel world, BoundingBox tower) {
        ItemStack stack = new ItemStack(Items.FIREWORK_ROCKET);
        FireworkExplosion explosion = new FireworkExplosion(
                FireworkExplosion.Shape.LARGE_BALL,
                IntList.of(DyeColor.WHITE.getFireworkColor(), DyeColor.LIGHT_GRAY.getFireworkColor()),
                IntList.of(),
                false,
                false
        );
        stack.set(DataComponents.FIREWORKS, new Fireworks(1, List.of(explosion)));
        double x = (tower.minX() + tower.maxX() + 1) / 2.0;
        double z = (tower.minZ() + tower.maxZ() + 1) / 2.0;
        world.addFreshEntity(new FireworkRocketEntity(world, x, tower.maxY() + 3, z, stack));
    }
}
