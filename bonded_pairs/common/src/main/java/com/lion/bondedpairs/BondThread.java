package com.lion.bondedpairs;

import com.lion.bondedpairs.config.BondedPairsConfig;
import net.minecraft.core.particles.DustParticleOptions;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.util.ARGB;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.phys.Vec3;

/// Only the partner with the smaller UUID draws the thread, so each pair draws it once.
public final class BondThread {
    private static final int COLOR = ARGB.as8BitChannel(0.35F) << 16
            | ARGB.as8BitChannel(0.0F) << 8
            | ARGB.as8BitChannel(0.0F);
    private static final DustParticleOptions EFFECT = new DustParticleOptions(COLOR, 0.8F);
    private static final double STEP = 1.0;

    private BondThread() {}

    public static void tick(Mob self) {
        if (self.level().isClientSide() || !BondedPairsConfig.get().threadParticles) {
            return;
        }

        if (self.tickCount % 10 != 0 || !(self.level() instanceof ServerLevel serverWorld)) {
            return;
        }

        Mob partner = BondLookup.partner(self);

        if (partner == null || self.getUUID().compareTo(partner.getUUID()) >= 0) {
            return;
        }

        if (self.distanceTo(partner) > 16.0) {
            return;
        }

        double midX = (self.getX() + partner.getX()) / 2.0;
        double midY = (self.getY() + partner.getY()) / 2.0;
        double midZ = (self.getZ() + partner.getZ()) / 2.0;

        if (!serverWorld.hasNearbyAlivePlayer(midX, midY, midZ, 32.0)) {
            return;
        }

        draw(serverWorld, self, partner);
    }

    private static void draw(ServerLevel world, Mob a, Mob b) {
        Vec3 start = a.position().add(0, a.getBbHeight() * 0.6, 0);
        Vec3 end = b.position().add(0, b.getBbHeight() * 0.6, 0);
        double length = start.distanceTo(end);

        if (length < STEP) {
            return;
        }

        Vec3 step = end.subtract(start).scale(STEP / length);
        int steps = (int) (length / STEP);
        Vec3 point = start;
        for (int i = 0; i <= steps; i++) {
            world.sendParticles(EFFECT, point.x, point.y, point.z, 1, 0.0, 0.0, 0.0, 0.0);
            point = point.add(step);
        }
    }
}
