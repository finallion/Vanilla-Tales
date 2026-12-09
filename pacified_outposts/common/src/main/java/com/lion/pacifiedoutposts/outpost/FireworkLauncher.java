package com.lion.pacifiedoutposts.outpost;

import net.minecraft.entity.projectile.FireworkRocketEntity;
import net.minecraft.item.ItemStack;
import net.minecraft.item.Items;
import net.minecraft.nbt.NbtCompound;
import net.minecraft.nbt.NbtList;
import net.minecraft.server.world.ServerWorld;
import net.minecraft.util.DyeColor;
import net.minecraft.util.math.BlockBox;

public final class FireworkLauncher {
    private static final byte LARGE_BALL = 1;

    private FireworkLauncher() {}

    public static void launchAbove(ServerWorld world, BlockBox tower) {
        ItemStack stack = new ItemStack(Items.FIREWORK_ROCKET);
        NbtCompound fireworks = stack.getOrCreateSubNbt("Fireworks");
        fireworks.putByte("Flight", (byte) 1);
        NbtCompound explosion = new NbtCompound();
        explosion.putByte("Type", LARGE_BALL);
        explosion.putIntArray("Colors", new int[] {DyeColor.WHITE.getFireworkColor(), DyeColor.LIGHT_GRAY.getFireworkColor()});
        NbtList explosions = new NbtList();
        explosions.add(explosion);
        fireworks.put("Explosions", explosions);
        double x = (tower.getMinX() + tower.getMaxX() + 1) / 2.0;
        double z = (tower.getMinZ() + tower.getMaxZ() + 1) / 2.0;
        world.spawnEntity(new FireworkRocketEntity(world, x, tower.getMaxY() + 3, z, stack));
    }
}
