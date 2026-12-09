package com.lion.newtenants.site;

import com.lion.newtenants.NewTenants;
import com.lion.newtenants.advancement.Advancements;
import com.lion.newtenants.config.NewTenantsConfig;
import com.lion.newtenants.mixin.LivingEntityAccessor;
import com.lion.newtenants.story.TenantStories;
import com.lion.newtenants.story.TenantStory;
import com.lion.newtenants.tenant.TenantFactory;
import net.minecraft.entity.Entity;
import net.minecraft.entity.LivingEntity;
import net.minecraft.entity.damage.DamageSource;
import net.minecraft.entity.mob.MobEntity;
import net.minecraft.entity.player.PlayerEntity;
import net.minecraft.loot.LootTable;
import net.minecraft.loot.context.LootContextParameterSet;
import net.minecraft.loot.context.LootContextParameters;
import net.minecraft.loot.context.LootContextTypes;
import net.minecraft.registry.RegistryKey;
import net.minecraft.registry.RegistryKeys;
import net.minecraft.server.network.ServerPlayerEntity;
import net.minecraft.server.world.ServerWorld;
import net.minecraft.util.Identifier;

import java.util.UUID;

public final class TenantEvents {
    private TenantEvents() {}

    public static void onDeath(LivingEntity entity, DamageSource source) {
        if (!(entity.getWorld() instanceof ServerWorld world) || !isTenant(entity)) {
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

    /// Rolls the loot table of the story with the entity context of a vanilla mob death.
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
        LootTable table = world.getServer().getReloadableRegistries().getLootTable(key);
        LootContextParameterSet.Builder parameters = new LootContextParameterSet.Builder(world)
                .add(LootContextParameters.THIS_ENTITY, leader)
                .add(LootContextParameters.ORIGIN, leader.getPos())
                .add(LootContextParameters.DAMAGE_SOURCE, source)
                .addOptional(LootContextParameters.ATTACKING_ENTITY, source.getAttacker())
                .addOptional(LootContextParameters.DIRECT_ATTACKING_ENTITY, source.getSource());
        LivingEntityAccessor hits = (LivingEntityAccessor) leader;
        PlayerEntity player = hits.newTenants$getAttackingPlayer();

        if (hits.newTenants$getPlayerHitTimer() > 0 && player != null) {
            parameters.add(LootContextParameters.LAST_DAMAGE_PLAYER, player)
                    .luck(player.getLuck());
        }

        table.generateLoot(parameters.build(LootContextTypes.ENTITY), leader::dropStack);
    }

    public static void onInteract(PlayerEntity player, Entity target) {
        if (!(player instanceof ServerPlayerEntity serverPlayer) || !(target.getWorld() instanceof ServerWorld world)) {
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
        if (!(previous.getWorld() instanceof ServerWorld world) || !isTenant(previous)) {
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
