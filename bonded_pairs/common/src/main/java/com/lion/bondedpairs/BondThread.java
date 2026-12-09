package com.lion.bondedpairs;

import com.lion.bondedpairs.config.BondedPairsConfig;
import net.minecraft.entity.mob.MobEntity;
import net.minecraft.particle.DustParticleEffect;
import net.minecraft.server.world.ServerWorld;
import net.minecraft.util.math.ColorHelper;
import net.minecraft.util.math.Vec3d;

/// Only the partner with the smaller UUID draws the thread, so each pair draws it once.
public final class BondThread {
    private static final int COLOR = ColorHelper.channelFromFloat(0.35F) << 16
            | ColorHelper.channelFromFloat(0.0F) << 8
            | ColorHelper.channelFromFloat(0.0F);
    private static final DustParticleEffect EFFECT = new DustParticleEffect(COLOR, 0.8F);
    private static final double STEP = 1.0;

    private BondThread() {}

    public static void tick(MobEntity self) {
        if (self.getEntityWorld().isClient() || !BondedPairsConfig.get().threadParticles) {
            return;
        }

        if (self.age % 10 != 0 || !(self.getEntityWorld() instanceof ServerWorld serverWorld)) {
            return;
        }

        MobEntity partner = BondLookup.partner(self);

        if (partner == null || self.getUuid().compareTo(partner.getUuid()) >= 0) {
            return;
        }

        if (self.distanceTo(partner) > 16.0) {
            return;
        }

        double midX = (self.getX() + partner.getX()) / 2.0;
        double midY = (self.getY() + partner.getY()) / 2.0;
        double midZ = (self.getZ() + partner.getZ()) / 2.0;

        if (!serverWorld.isPlayerInRange(midX, midY, midZ, 32.0)) {
            return;
        }

        draw(serverWorld, self, partner);
    }

    private static void draw(ServerWorld world, MobEntity a, MobEntity b) {
        Vec3d start = a.getEntityPos().add(0, a.getHeight() * 0.6, 0);
        Vec3d end = b.getEntityPos().add(0, b.getHeight() * 0.6, 0);
        double length = start.distanceTo(end);

        if (length < STEP) {
            return;
        }

        Vec3d step = end.subtract(start).multiply(STEP / length);
        int steps = (int) (length / STEP);
        Vec3d point = start;
        for (int i = 0; i <= steps; i++) {
            world.spawnParticles(EFFECT, point.x, point.y, point.z, 1, 0.0, 0.0, 0.0, 0.0);
            point = point.add(step);
        }
    }
}
