package com.lion.newtenants.site;

import com.lion.newtenants.NewTenants;
import com.lion.newtenants.advancement.Advancements;
import com.lion.newtenants.config.NewTenantsConfig;
import com.lion.newtenants.story.TenantStories;
import com.lion.newtenants.story.TenantStory;
import com.lion.newtenants.tenant.TenantFactory;
import net.minecraft.entity.Entity;
import net.minecraft.entity.LivingEntity;
import net.minecraft.entity.damage.DamageSource;
import net.minecraft.entity.mob.MobEntity;
import net.minecraft.entity.player.PlayerEntity;
import net.minecraft.loot.LootTable;
import net.minecraft.registry.RegistryKey;
import net.minecraft.registry.RegistryKeys;
import net.minecraft.server.network.ServerPlayerEntity;
import net.minecraft.server.world.ServerWorld;
import net.minecraft.util.Identifier;

import java.util.UUID;

public final class TenantEvents {
    private TenantEvents() {}

    public static void onDeath(LivingEntity entity, DamageSource source) {
        if (!(entity.getEntityWorld() instanceof ServerWorld world) || !isTenant(entity)) {
            return;
        }

        SiteState state = SiteState.get(world);
        UUID uuid = entity.getUuid();
        SiteRecord record = state.findByTenant(uuid);

        if (record == null) {
            return;
        }

        TenantStory story = TenantStories.forStructure(world, record.structure);
        record.removeTenant(uuid);
        record.lastDeath = world.getTime();

        boolean hostile = record.variant == Variant.HOSTILE && story != null;

        if (hostile && uuid.equals(record.leader)) {
            dropLeaderLoot(world, record, story, entity, source);
        }

        if (hostile && record.tenants.isEmpty() && !record.resolved) {
            record.resolved = true;

            if (source.getAttacker() instanceof ServerPlayerEntity killer) {
                Advancements.grant(killer, story.id() + "_hostile");
            }
        }

        state.markDirty();
    }

    private static void dropLeaderLoot(
            ServerWorld world,
            SiteRecord record,
            TenantStory story,
            LivingEntity leader,
            DamageSource source
    ) {
        if (record.dropped) {
            return;
        }

        record.dropped = true;
        RegistryKey<LootTable> key = RegistryKey.of(
                RegistryKeys.LOOT_TABLE,
                Identifier.of(NewTenants.MOD_ID, "leader/" + story.id())
        );
        leader.dropLoot(world, source, source.getAttacker() instanceof PlayerEntity, key);
    }

    public static void onInteract(PlayerEntity player, Entity target) {
        if (!(player instanceof ServerPlayerEntity serverPlayer) || !(target.getEntityWorld() instanceof ServerWorld world)) {
            return;
        }

        if (serverPlayer.isSpectator() || !NewTenantsConfig.get().enabled || !isTenant(target)) {
            return;
        }

        SiteRecord record = SiteState.get(world).findByTenant(target.getUuid());

        if (record == null || record.variant != Variant.FRIENDLY || !target.getUuid().equals(record.leader)) {
            return;
        }

        TenantStory story = TenantStories.forStructure(world, record.structure);

        if (story != null && story.earnsFriendlyAdvancement(serverPlayer)) {
            Advancements.grant(serverPlayer, story.id() + "_friendly");
        }
    }

    /// Vanilla copies the name and the persistence. The tenant tag and the home stay with this mod.
    public static void onConversion(Entity previous, Entity converted) {
        if (!(previous.getEntityWorld() instanceof ServerWorld world) || !isTenant(previous)) {
            return;
        }

        SiteState state = SiteState.get(world);
        SiteRecord record = state.findByTenant(previous.getUuid());

        if (record == null) {
            return;
        }

        record.replaceTenant(previous.getUuid(), converted.getUuid());

        if (previous.getUuid().equals(record.leader)) {
            record.leader = converted.getUuid();
        }

        converted.addCommandTag(TenantFactory.TAG);

        if (converted instanceof MobEntity mob && previous instanceof MobEntity old && old.hasPositionTarget()) {
            mob.setPositionTarget(old.getPositionTarget(), (int) old.getPositionTargetRange());
        }

        state.markDirty();
    }

    private static boolean isTenant(Entity entity) {
        return entity.getCommandTags().contains(TenantFactory.TAG);
    }
}
