package com.lion.occupiedvillages.village;

import it.unimi.dsi.fastutil.ints.IntArrayList;
import it.unimi.dsi.fastutil.ints.IntList;
import net.minecraft.component.DataComponentTypes;
import net.minecraft.component.type.FireworkExplosionComponent;
import net.minecraft.component.type.FireworksComponent;
import net.minecraft.entity.projectile.FireworkRocketEntity;
import net.minecraft.item.ItemStack;
import net.minecraft.item.Items;
import net.minecraft.server.world.ServerWorld;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.random.Random;

import java.util.List;

public final class FireworkFactory {
    private static final int[] PALETTE = {
        0xB0171F, 0xF9801D, 0xFED83D, 0x80C71F, 0x3AB3DA, 0x3C44AA, 0x8932B8, 0xF38BAA
    };

    private FireworkFactory() {}

    public static void celebrateLiberation(ServerWorld world, BlockPos bellPos, Random random, int count) {
        for (int i = 0; i < count; i++) {
            ItemStack stack = new ItemStack(Items.FIREWORK_ROCKET);
            stack.set(DataComponentTypes.FIREWORKS, new FireworksComponent(1, List.of(explosion(random))));

            double x = bellPos.getX() + 0.5 + random.nextGaussian() * 1.5;
            double z = bellPos.getZ() + 0.5 + random.nextGaussian() * 1.5;
            world.spawnEntity(new FireworkRocketEntity(world, x, bellPos.getY() + 1, z, stack));
        }
    }

    private static FireworkExplosionComponent explosion(Random random) {
        IntList colors = new IntArrayList(new int[] {PALETTE[random.nextInt(PALETTE.length)], PALETTE[random.nextInt(PALETTE.length)]});
        return new FireworkExplosionComponent(FireworkExplosionComponent.Type.SMALL_BALL, colors, IntList.of(), false, false);
    }
}
