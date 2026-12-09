package com.lion.occupiedvillages.village;

import net.minecraft.entity.attribute.EntityAttributeInstance;
import net.minecraft.entity.attribute.EntityAttributeModifier;
import net.minecraft.entity.attribute.EntityAttributes;
import net.minecraft.entity.mob.MobEntity;

import java.util.UUID;

/// Keeps a captive in place with its AI running: it looks around and reacts, but its walking speed is zero.
public final class CaptiveHold {
    private static final UUID MODIFIER_ID = UUID.fromString("5b6f0f1e-6c1a-4f7e-9a53-0c2f4e8d7a31");

    private CaptiveHold() {}

    public static void hold(MobEntity captive) {
        EntityAttributeInstance speed = captive.getAttributeInstance(EntityAttributes.GENERIC_MOVEMENT_SPEED);

        if (speed == null || speed.getModifier(MODIFIER_ID) != null) {
            return;
        }

        captive.getNavigation().stop();
        speed.addPersistentModifier(new EntityAttributeModifier(
                MODIFIER_ID,
                "occupied_villages:captive",
                -1.0,
                EntityAttributeModifier.Operation.MULTIPLY_TOTAL
        ));
    }

    public static void release(MobEntity captive) {
        EntityAttributeInstance speed = captive.getAttributeInstance(EntityAttributes.GENERIC_MOVEMENT_SPEED);

        if (speed != null) {
            speed.removeModifier(MODIFIER_ID);
        }
    }
}
