package com.lion.bondedpairs;

import net.minecraft.entity.mob.MobEntity;
import net.minecraft.particle.DustParticleEffect;
import net.minecraft.server.world.ServerWorld;
import net.minecraft.util.math.Vec3d;
import org.joml.Vector3f;

/// Only the partner with the smaller UUID draws the thread, so each pair draws it once.
public final class BondThread {
    private static final DustParticleEffect EFFECT = new DustParticleEffect(new Vector3f(0.35F, 0.0F, 0.0F), 0.8F);
    private static final double STEP = 0.5;

    private BondThread() {}

    public static void draw(ServerWorld world, MobEntity a, MobEntity b) {
        Vec3d start = a.getPos().add(0, a.getHeight() * 0.6, 0);
        Vec3d end = b.getPos().add(0, b.getHeight() * 0.6, 0);
        double length = start.distanceTo(end);
        if (length < STEP) return;
        Vec3d step = end.subtract(start).multiply(STEP / length);
        int steps = (int) (length / STEP);
        Vec3d point = start;
        for (int i = 0; i <= steps; i++) {
            world.spawnParticles(EFFECT, point.x, point.y, point.z, 1, 0.0, 0.0, 0.0, 0.0);
            point = point.add(step);
        }
    }
}
