package com.lion.newtenants.site;

import com.lion.newtenants.NewTenants;
import com.lion.newtenants.advancement.Advancements;
import com.lion.newtenants.config.NewTenantsConfig;
import com.lion.newtenants.story.TenantStories;
import com.lion.newtenants.story.TenantStory;
import com.lion.newtenants.tenant.TenantFactory;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.Identifier;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.storage.loot.LootTable;

import java.util.UUID;

public final class TenantEvents {
    private TenantEvents() {}

    public static void onDeath(LivingEntity entity, DamageSource source) {
        if (!(entity.level() instanceof ServerLevel world) || !isTenant(entity)) {
            return;
        }

        SiteState state = SiteState.get(world);
        UUID uuid = entity.getUUID();
        SiteRecord record = state.findByTenant(uuid);

        if (record == null) {
            return;
        }

        TenantStory story = TenantStories.forStructure(world, record.structure);
        record.removeTenant(uuid);
        record.lastDeath = world.getGameTime();

        boolean hostile = record.variant == Variant.HOSTILE && story != null;

        if (hostile && uuid.equals(record.leader)) {
            dropLeaderLoot(world, record, story, entity, source);
        }

        if (hostile && record.tenants.isEmpty() && !record.resolved) {
            record.resolved = true;

            if (source.getEntity() instanceof ServerPlayer killer) {
                Advancements.grant(killer, story.id() + "_hostile");
            }
        }

        state.setDirty();
    }

    private static void dropLeaderLoot(
            ServerLevel world,
            SiteRecord record,
            TenantStory story,
            LivingEntity leader,
            DamageSource source
    ) {
        if (record.dropped) {
            return;
        }

        record.dropped = true;
        ResourceKey<LootTable> key = ResourceKey.create(
                Registries.LOOT_TABLE,
                Identifier.fromNamespaceAndPath(NewTenants.MOD_ID, "leader/" + story.id())
        );
        leader.dropFromLootTable(world, source, source.getEntity() instanceof Player, key);
    }

    public static void onInteract(Player player, Entity target) {
        if (!(player instanceof ServerPlayer serverPlayer) || !(target.level() instanceof ServerLevel world)) {
            return;
        }

        if (serverPlayer.isSpectator() || !NewTenantsConfig.get().enabled || !isTenant(target)) {
            return;
        }

        SiteRecord record = SiteState.get(world).findByTenant(target.getUUID());

        if (record == null || record.variant != Variant.FRIENDLY || !target.getUUID().equals(record.leader)) {
            return;
        }

        TenantStory story = TenantStories.forStructure(world, record.structure);

        if (story != null && story.earnsFriendlyAdvancement(serverPlayer)) {
            Advancements.grant(serverPlayer, story.id() + "_friendly");
        }
    }

    /// Vanilla copies the name and the persistence. The tenant tag and the home stay with this mod.
    public static void onConversion(Entity previous, Entity converted) {
        if (!(previous.level() instanceof ServerLevel world) || !isTenant(previous)) {
            return;
        }

        SiteState state = SiteState.get(world);
        SiteRecord record = state.findByTenant(previous.getUUID());

        if (record == null) {
            return;
        }

        record.replaceTenant(previous.getUUID(), converted.getUUID());

        if (previous.getUUID().equals(record.leader)) {
            record.leader = converted.getUUID();
        }

        converted.addTag(TenantFactory.TAG);

        if (converted instanceof Mob mob && previous instanceof Mob old && old.hasHome()) {
            mob.setHomeTo(old.getHomePosition(), (int) old.getHomeRadius());
        }

        state.setDirty();
    }

    private static boolean isTenant(Entity entity) {
        return entity.entityTags().contains(TenantFactory.TAG);
    }
}
