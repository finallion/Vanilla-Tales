package com.lion.occupiedvillages.village;

import net.minecraft.entity.projectile.FireworkRocketEntity;
import net.minecraft.item.ItemStack;
import net.minecraft.item.Items;
import net.minecraft.nbt.NbtCompound;
import net.minecraft.nbt.NbtList;
import net.minecraft.server.world.ServerWorld;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.random.Random;

public final class FireworkFactory {
    private static final int[] PALETTE = {
        0xB0171F, 0xF9801D, 0xFED83D, 0x80C71F, 0x3AB3DA, 0x3C44AA, 0x8932B8, 0xF38BAA
    };

    private FireworkFactory() {}

    public static void celebrateLiberation(ServerWorld world, BlockPos bellPos, Random random, int count) {
        for (int i = 0; i < count; i++) {
            ItemStack stack = new ItemStack(Items.FIREWORK_ROCKET);
            NbtCompound fireworks = stack.getOrCreateSubNbt("Fireworks");
            fireworks.putByte("Flight", (byte) 1);
            NbtList explosions = new NbtList();
            explosions.add(explosion(random));
            fireworks.put("Explosions", explosions);

            double x = bellPos.getX() + 0.5 + random.nextGaussian() * 1.5;
            double z = bellPos.getZ() + 0.5 + random.nextGaussian() * 1.5;
            world.spawnEntity(new FireworkRocketEntity(world, x, bellPos.getY() + 1, z, stack));
        }
    }

    private static NbtCompound explosion(Random random) {
        NbtCompound explosion = new NbtCompound();
        explosion.putByte("Type", (byte) 0);
        int[] colors = {PALETTE[random.nextInt(PALETTE.length)], PALETTE[random.nextInt(PALETTE.length)]};
        explosion.putIntArray("Colors", colors);
        return explosion;
    }
}
