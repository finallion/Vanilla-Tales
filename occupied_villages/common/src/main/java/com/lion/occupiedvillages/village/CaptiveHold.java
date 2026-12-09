package com.lion.occupiedvillages.village;

import net.minecraft.resources.Identifier;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.ai.attributes.AttributeInstance;
import net.minecraft.world.entity.ai.attributes.AttributeModifier;
import net.minecraft.world.entity.ai.attributes.Attributes;

/// Keeps a captive in place with its AI running: it looks around and reacts, but its walking speed is zero.
public final class CaptiveHold {
    private static final Identifier MODIFIER_ID = Identifier.fromNamespaceAndPath("occupied_villages", "captive");
    // The vanilla attribute fixer gives this ID to the captive modifier that still has the UUID form.
    private static final Identifier UPGRADED_MODIFIER_ID = Identifier.fromNamespaceAndPath("minecraft", "5b6f0f1e-6c1a-4f7e-9a53-0c2f4e8d7a31");

    private CaptiveHold() {}

    public static void hold(Mob captive) {
        AttributeInstance speed = captive.getAttribute(Attributes.MOVEMENT_SPEED);

        if (speed == null || speed.getModifier(MODIFIER_ID) != null || speed.getModifier(UPGRADED_MODIFIER_ID) != null) {
            return;
        }

        captive.getNavigation().stop();
        speed.addPermanentModifier(new AttributeModifier(
                MODIFIER_ID,
                -1.0,
                AttributeModifier.Operation.ADD_MULTIPLIED_TOTAL
        ));
    }

    public static void release(Mob captive) {
        AttributeInstance speed = captive.getAttribute(Attributes.MOVEMENT_SPEED);

        if (speed == null) {
            return;
        }

        speed.removeModifier(MODIFIER_ID);
        speed.removeModifier(UPGRADED_MODIFIER_ID);
    }
}
