package com.lion.villagerpockets;

import net.minecraft.entity.EquipmentSlot;
import net.minecraft.entity.passive.MerchantEntity;
import net.minecraft.entity.player.PlayerEntity;
import net.minecraft.inventory.Inventory;
import net.minecraft.item.ItemStack;
import org.jetbrains.annotations.Nullable;

/// Row one shows the merchant pockets, row two its equipment.
/// Slot 8 and the slots after the equipment have no backing slot and always stay empty.
/// The hand slots are read only, because vanilla puts and clears display items there.
final class PocketsInventory implements Inventory {
    static final int ROW = 9;
    static final int SIZE = 2 * ROW;
    static final int POCKETS = 8;
    static final int ARMOR_COUNT = 4;
    private static final EquipmentSlot[] EQUIPMENT = {
            EquipmentSlot.HEAD,
            EquipmentSlot.CHEST,
            EquipmentSlot.LEGS,
            EquipmentSlot.FEET,
            EquipmentSlot.MAINHAND,
            EquipmentSlot.OFFHAND
    };

    private final MerchantEntity merchant;
    private final Inventory pockets;

    PocketsInventory(MerchantEntity merchant) {
        this.merchant = merchant;
        this.pockets = merchant.getInventory();
    }

    MerchantEntity merchant() {
        return merchant;
    }

    @Nullable
    static EquipmentSlot equipmentAt(int slot) {
        int offset = slot - ROW;
        return offset >= 0 && offset < EQUIPMENT.length ? EQUIPMENT[offset] : null;
    }

    static boolean isArmor(int slot) {
        int offset = slot - ROW;
        return offset >= 0 && offset < ARMOR_COUNT;
    }

    static boolean isPocket(int slot) {
        return slot >= 0 && slot < POCKETS;
    }

    @Override
    public int size() {
        return SIZE;
    }

    @Override
    public boolean isEmpty() {
        for (int slot = 0; slot < SIZE; slot++) {
            if (!getStack(slot).isEmpty()) {
                return false;
            }
        }

        return true;
    }

    @Override
    public ItemStack getStack(int slot) {
        if (isPocket(slot)) {
            return pockets.getStack(slot);
        }

        EquipmentSlot equipmentSlot = equipmentAt(slot);
        return equipmentSlot != null ? merchant.getEquippedStack(equipmentSlot) : ItemStack.EMPTY;
    }

    @Override
    public ItemStack removeStack(int slot, int amount) {
        if (isPocket(slot)) {
            return pockets.removeStack(slot, amount);
        }

        return isArmor(slot) ? unequip(equipmentAt(slot)) : ItemStack.EMPTY;
    }

    @Override
    public ItemStack removeStack(int slot) {
        if (isPocket(slot)) {
            return pockets.removeStack(slot);
        }

        return isArmor(slot) ? unequip(equipmentAt(slot)) : ItemStack.EMPTY;
    }

    @Override
    public void setStack(int slot, ItemStack stack) {
        if (isPocket(slot)) {
            pockets.setStack(slot, stack);
        } else if (isArmor(slot)) {
            equip(equipmentAt(slot), stack);
        }
    }

    @Override
    public void markDirty() {
        pockets.markDirty();
    }

    @Override
    public boolean canPlayerUse(PlayerEntity player) {
        return true;
    }

    @Override
    public void clear() {
        for (int slot = 0; slot < SIZE; slot++) {
            removeStack(slot);
        }
    }

    /// Same rule as the vanilla dispenser: given equipment always drops, and the mob becomes persistent.
    private void equip(EquipmentSlot slot, ItemStack stack) {
        merchant.equipStack(slot, stack);

        if (!stack.isEmpty()) {
            merchant.setEquipmentDropChance(slot, 2.0F);
            merchant.setPersistent();
        }
    }

    private ItemStack unequip(EquipmentSlot slot) {
        ItemStack stack = merchant.getEquippedStack(slot);
        merchant.equipStack(slot, ItemStack.EMPTY);
        return stack;
    }
}
