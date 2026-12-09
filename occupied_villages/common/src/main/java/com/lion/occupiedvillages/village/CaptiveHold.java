package com.lion.occupiedvillages.village;

import net.minecraft.entity.attribute.EntityAttributeInstance;
import net.minecraft.entity.attribute.EntityAttributeModifier;
import net.minecraft.entity.attribute.EntityAttributes;
import net.minecraft.entity.mob.MobEntity;
import net.minecraft.util.Identifier;

/// Keeps a captive in place with its AI running: it looks around and reacts, but its walking speed is zero.
public final class CaptiveHold {
    private static final Identifier MODIFIER_ID = Identifier.of("occupied_villages", "captive");
    // The vanilla attribute fixer gives this ID to the captive modifier that still has the UUID form.
    private static final Identifier UPGRADED_MODIFIER_ID = Identifier.of("minecraft", "5b6f0f1e-6c1a-4f7e-9a53-0c2f4e8d7a31");

    private CaptiveHold() {}

    public static void hold(MobEntity captive) {
        EntityAttributeInstance speed = captive.getAttributeInstance(EntityAttributes.GENERIC_MOVEMENT_SPEED);

        if (speed == null || speed.getModifier(MODIFIER_ID) != null || speed.getModifier(UPGRADED_MODIFIER_ID) != null) {
            return;
        }

        captive.getNavigation().stop();
        speed.addPersistentModifier(new EntityAttributeModifier(
                MODIFIER_ID,
                -1.0,
                EntityAttributeModifier.Operation.ADD_MULTIPLIED_TOTAL
        ));
    }

    public static void release(MobEntity captive) {
        EntityAttributeInstance speed = captive.getAttributeInstance(EntityAttributes.GENERIC_MOVEMENT_SPEED);

        if (speed == null) {
            return;
        }

        speed.removeModifier(MODIFIER_ID);
        speed.removeModifier(UPGRADED_MODIFIER_ID);
    }
}
