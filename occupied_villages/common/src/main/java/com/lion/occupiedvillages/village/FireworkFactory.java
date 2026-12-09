package com.lion.occupiedvillages.village;

import it.unimi.dsi.fastutil.ints.IntArrayList;
import it.unimi.dsi.fastutil.ints.IntList;
import java.util.List;
import net.minecraft.core.BlockPos;
import net.minecraft.core.component.DataComponents;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.util.RandomSource;
import net.minecraft.world.entity.projectile.FireworkRocketEntity;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.component.FireworkExplosion;
import net.minecraft.world.item.component.Fireworks;

public final class FireworkFactory {
    private static final int[] PALETTE = {
        0xB0171F, 0xF9801D, 0xFED83D, 0x80C71F, 0x3AB3DA, 0x3C44AA, 0x8932B8, 0xF38BAA
    };

    private FireworkFactory() {}

    public static void celebrateLiberation(ServerLevel world, BlockPos bellPos, RandomSource random, int count) {
        for (int i = 0; i < count; i++) {
            ItemStack stack = new ItemStack(Items.FIREWORK_ROCKET);
            stack.set(DataComponents.FIREWORKS, new Fireworks(1, List.of(explosion(random))));

            double x = bellPos.getX() + 0.5 + random.nextGaussian() * 1.5;
            double z = bellPos.getZ() + 0.5 + random.nextGaussian() * 1.5;
            world.addFreshEntity(new FireworkRocketEntity(world, x, bellPos.getY() + 1, z, stack));
        }
    }

    private static FireworkExplosion explosion(RandomSource random) {
        IntList colors = new IntArrayList(new int[] {PALETTE[random.nextInt(PALETTE.length)], PALETTE[random.nextInt(PALETTE.length)]});
        return new FireworkExplosion(FireworkExplosion.Shape.SMALL_BALL, colors, IntList.of(), false, false);
    }
}
