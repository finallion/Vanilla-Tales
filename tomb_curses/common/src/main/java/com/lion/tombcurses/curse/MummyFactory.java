package com.lion.tombcurses.curse;

import com.lion.tombcurses.config.TombCursesConfig;
import net.minecraft.entity.EntityType;
import net.minecraft.entity.EquipmentSlot;
import net.minecraft.entity.SpawnReason;
import net.minecraft.entity.LivingEntity;
import net.minecraft.entity.attribute.EntityAttributeInstance;
import net.minecraft.entity.effect.StatusEffect;
import net.minecraft.entity.effect.StatusEffectInstance;
import net.minecraft.entity.effect.StatusEffects;
import net.minecraft.entity.attribute.EntityAttributes;
import net.minecraft.entity.mob.HuskEntity;
import net.minecraft.entity.mob.MobEntity;
import net.minecraft.entity.mob.ZombieEntity;
import net.minecraft.component.DataComponentTypes;
import net.minecraft.component.type.DyedColorComponent;
import net.minecraft.item.Item;
import net.minecraft.item.ItemStack;
import net.minecraft.item.Items;
import net.minecraft.nbt.NbtCompound;
import net.minecraft.registry.entry.RegistryEntry;
import net.minecraft.server.world.ServerWorld;
import net.minecraft.storage.NbtReadView;
import net.minecraft.storage.NbtWriteView;
import net.minecraft.util.ErrorReporter;
import net.minecraft.text.Text;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.random.Random;
import org.jetbrains.annotations.Nullable;

import java.util.ArrayList;
import java.util.List;

public final class MummyFactory {
    public static final String MUMMY_TAG = "tomb_curses_mummy";
    private static final String LOOT_TABLE = "tomb_curses:entities/mummy";
    private static final int WRAPPING_COLOR = 0xE8DCC0;
    private static final double KNOCKBACK_RESISTANCE = 0.5;
    private static final double ATTACK_DAMAGE = 6.0;

    private static final List<RegistryEntry<StatusEffect>> EFFECT_POOL = List.of(
            StatusEffects.SPEED,
            StatusEffects.STRENGTH,
            StatusEffects.RESISTANCE,
            StatusEffects.ABSORPTION,
            StatusEffects.FIRE_RESISTANCE
    );

    private MummyFactory() {}

    @Nullable
    public static HuskEntity create(ServerWorld world, BlockPos spot, String name) {
        HuskEntity mummy = EntityType.HUSK.create(world, SpawnReason.EVENT);

        if (mummy == null) {
            return null;
        }

        mummy.refreshPositionAndAngles(
                spot.getX() + 0.5,
                spot.getY(),
                spot.getZ() + 0.5,
                world.getRandom().nextFloat() * 360.0f,
                0.0f
        );
        mummy.initialize(
                world,
                world.getLocalDifficulty(spot),
                SpawnReason.EVENT,
                new ZombieEntity.ZombieData(false, false)
        );
        mummy.stopRiding();
        mummy.removeAllPassengers();
        applyStats(mummy);
        addRandomEffects(mummy);
        mummy.setCustomName(Text.literal(name));
        return mummy;
    }

    /// Conversion creates a new entity without effects, so the mummy hands its effects to the successor.
    public static void copyEffects(LivingEntity from, LivingEntity to) {
        for (StatusEffectInstance effect : from.getStatusEffects()) {
            to.addStatusEffect(new StatusEffectInstance(effect));
        }
    }

    private static void addRandomEffects(MobEntity mummy) {
        List<RegistryEntry<StatusEffect>> pool = new ArrayList<>(EFFECT_POOL);
        Random random = mummy.getEntityWorld().getRandom();
        int count = 1 + random.nextInt(2);

        for (int i = 0; i < count; i++) {
            RegistryEntry<StatusEffect> effect = pool.remove(random.nextInt(pool.size()));
            mummy.addStatusEffect(new StatusEffectInstance(effect, StatusEffectInstance.INFINITE, 0, false, false, true));
        }
    }

    public static void applyStats(MobEntity mob) {
        NbtWriteView writeView = NbtWriteView.create(ErrorReporter.EMPTY, mob.getRegistryManager());
        mob.writeData(writeView);
        NbtCompound nbt = writeView.getNbt();
        nbt.putString("DeathLootTable", LOOT_TABLE);
        mob.readData(NbtReadView.create(ErrorReporter.EMPTY, mob.getRegistryManager(), nbt));
        mob.setBaby(false);
        wrap(mob);
        applyAttributes(mob);
        mob.setCanPickUpLoot(false);
        mob.setPersistent();
        mob.setCustomNameVisible(true);
        mob.addCommandTag(MUMMY_TAG);
    }

    private static void wrap(MobEntity mummy) {
        for (EquipmentSlot slot : EquipmentSlot.values()) {
            mummy.equipStack(slot, ItemStack.EMPTY);
            mummy.setEquipmentDropChance(slot, 0.0f);
        }
        mummy.equipStack(EquipmentSlot.HEAD, dyed(Items.LEATHER_HELMET));
        mummy.equipStack(EquipmentSlot.CHEST, dyed(Items.LEATHER_CHESTPLATE));
        mummy.equipStack(EquipmentSlot.LEGS, dyed(Items.LEATHER_LEGGINGS));
        mummy.equipStack(EquipmentSlot.FEET, dyed(Items.LEATHER_BOOTS));
    }

    private static ItemStack dyed(Item item) {
        ItemStack stack = new ItemStack(item);
        stack.set(DataComponentTypes.DYED_COLOR, new DyedColorComponent(WRAPPING_COLOR));
        return stack;
    }

    private static void applyAttributes(MobEntity mummy) {
        mummy.getAttributeInstance(EntityAttributes.MAX_HEALTH).clearModifiers();
        EntityAttributeInstance reinforcements = mummy.getAttributeInstance(EntityAttributes.SPAWN_REINFORCEMENTS);
        reinforcements.clearModifiers();
        reinforcements.setBaseValue(0.0);
        mummy.getAttributeInstance(EntityAttributes.MAX_HEALTH)
                .setBaseValue(TombCursesConfig.get().mummyHealth);
        mummy.setHealth(mummy.getMaxHealth());
        mummy.getAttributeInstance(EntityAttributes.KNOCKBACK_RESISTANCE).setBaseValue(KNOCKBACK_RESISTANCE);
        mummy.getAttributeInstance(EntityAttributes.ATTACK_DAMAGE).setBaseValue(ATTACK_DAMAGE);
    }
}
