package com.lion.tombcurses.curse;

import com.lion.tombcurses.config.TombCursesConfig;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Holder;
import net.minecraft.core.component.DataComponents;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.util.ProblemReporter;
import net.minecraft.util.RandomSource;
import net.minecraft.world.effect.MobEffect;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.EntitySpawnReason;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.EntityTypes;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.ai.attributes.AttributeInstance;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.monster.zombie.Husk;
import net.minecraft.world.entity.monster.zombie.Zombie;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.component.DyedItemColor;
import net.minecraft.world.level.storage.TagValueInput;
import net.minecraft.world.level.storage.TagValueOutput;
import org.jetbrains.annotations.Nullable;

import java.util.ArrayList;
import java.util.List;

public final class MummyFactory {
    public static final String MUMMY_TAG = "tomb_curses_mummy";
    private static final String LOOT_TABLE = "tomb_curses:entities/mummy";
    private static final int WRAPPING_COLOR = 0xE8DCC0;
    private static final double KNOCKBACK_RESISTANCE = 0.5;
    private static final double ATTACK_DAMAGE = 6.0;
    private static final List<Holder<MobEffect>> EFFECT_POOL = List.of(
            MobEffects.SPEED,
            MobEffects.STRENGTH,
            MobEffects.RESISTANCE,
            MobEffects.ABSORPTION,
            MobEffects.FIRE_RESISTANCE
    );

    private MummyFactory() {}

    @Nullable
    public static Husk create(ServerLevel world, BlockPos spot, String name) {
        Husk mummy = EntityTypes.HUSK.create(world, EntitySpawnReason.EVENT);

        if (mummy == null) {
            return null;
        }

        mummy.snapTo(spot.getX() + 0.5, spot.getY(), spot.getZ() + 0.5, world.getRandom().nextFloat() * 360.0f, 0.0f);
        mummy.finalizeSpawn(
                world,
                world.getCurrentDifficultyAt(spot),
                EntitySpawnReason.EVENT,
                new Zombie.ZombieGroupData(false, false)
        );
        mummy.stopRiding();
        mummy.ejectPassengers();
        applyStats(mummy);
        addRandomEffects(mummy);
        mummy.setCustomName(Component.literal(name));
        return mummy;
    }

    /// Conversion creates a new entity without effects, so the mummy hands its effects to the successor.
    public static void copyEffects(LivingEntity from, LivingEntity to) {
        for (MobEffectInstance effect : from.getActiveEffects()) {
            to.addEffect(new MobEffectInstance(effect));
        }
    }

    private static void addRandomEffects(Mob mummy) {
        List<Holder<MobEffect>> pool = new ArrayList<>(EFFECT_POOL);
        RandomSource random = mummy.level().getRandom();
        int count = 1 + random.nextInt(2);

        for (int i = 0; i < count; i++) {
            Holder<MobEffect> effect = pool.remove(random.nextInt(pool.size()));
            mummy.addEffect(new MobEffectInstance(effect, MobEffectInstance.INFINITE_DURATION, 0, false, false, true));
        }
    }

    public static void applyStats(Mob mob) {
        TagValueOutput writeView = TagValueOutput.createWithContext(ProblemReporter.DISCARDING, mob.registryAccess());
        mob.saveWithoutId(writeView);
        CompoundTag nbt = writeView.buildResult();
        nbt.putString("DeathLootTable", LOOT_TABLE);
        mob.load(TagValueInput.create(ProblemReporter.DISCARDING, mob.registryAccess(), nbt));
        mob.setBaby(false);
        wrap(mob);
        applyAttributes(mob);
        mob.setCanPickUpLoot(false);
        mob.setPersistenceRequired();
        mob.setCustomNameVisible(true);
        mob.addTag(MUMMY_TAG);
    }

    private static void wrap(Mob mummy) {
        for (EquipmentSlot slot : EquipmentSlot.values()) {
            mummy.setItemSlot(slot, ItemStack.EMPTY);
            mummy.setDropChance(slot, 0.0f);
        }
        mummy.setItemSlot(EquipmentSlot.HEAD, dyed(Items.LEATHER_HELMET));
        mummy.setItemSlot(EquipmentSlot.CHEST, dyed(Items.LEATHER_CHESTPLATE));
        mummy.setItemSlot(EquipmentSlot.LEGS, dyed(Items.LEATHER_LEGGINGS));
        mummy.setItemSlot(EquipmentSlot.FEET, dyed(Items.LEATHER_BOOTS));
    }

    private static ItemStack dyed(Item item) {
        ItemStack stack = new ItemStack(item);
        stack.set(DataComponents.DYED_COLOR, new DyedItemColor(WRAPPING_COLOR));
        return stack;
    }

    private static void applyAttributes(Mob mummy) {
        mummy.getAttribute(Attributes.MAX_HEALTH).removeModifiers();
        AttributeInstance reinforcements = mummy.getAttribute(Attributes.SPAWN_REINFORCEMENTS_CHANCE);
        reinforcements.removeModifiers();
        reinforcements.setBaseValue(0.0);
        mummy.getAttribute(Attributes.MAX_HEALTH)
                .setBaseValue(TombCursesConfig.get().mummyHealth);
        mummy.setHealth(mummy.getMaxHealth());
        mummy.getAttribute(Attributes.KNOCKBACK_RESISTANCE).setBaseValue(KNOCKBACK_RESISTANCE);
        mummy.getAttribute(Attributes.ATTACK_DAMAGE).setBaseValue(ATTACK_DAMAGE);
    }
}
