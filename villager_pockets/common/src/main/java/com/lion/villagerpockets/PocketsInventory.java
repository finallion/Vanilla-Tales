package com.lion.villagerpockets;

import net.minecraft.world.Container;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.npc.villager.AbstractVillager;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import org.jetbrains.annotations.Nullable;

/// Row one shows the merchant pockets, row two its equipment.
/// Slot 8 and the slots after the equipment have no backing slot and always stay empty.
/// The hand slots are read only, because vanilla puts and clears display items there.
final class PocketsInventory implements Container {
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

    private final AbstractVillager merchant;
    private final Container pockets;

    PocketsInventory(AbstractVillager merchant) {
        this.merchant = merchant;
        this.pockets = merchant.getInventory();
    }

    AbstractVillager merchant() {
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
    public int getContainerSize() {
        return SIZE;
    }

    @Override
    public boolean isEmpty() {
        for (int slot = 0; slot < SIZE; slot++) {
            if (!getItem(slot).isEmpty()) {
                return false;
            }
        }

        return true;
    }

    @Override
    public ItemStack getItem(int slot) {
        if (isPocket(slot)) {
            return pockets.getItem(slot);
        }

        EquipmentSlot equipmentSlot = equipmentAt(slot);
        return equipmentSlot != null ? merchant.getItemBySlot(equipmentSlot) : ItemStack.EMPTY;
    }

    @Override
    public ItemStack removeItem(int slot, int amount) {
        if (isPocket(slot)) {
            return pockets.removeItem(slot, amount);
        }

        return isArmor(slot) ? unequip(equipmentAt(slot)) : ItemStack.EMPTY;
    }

    @Override
    public ItemStack removeItemNoUpdate(int slot) {
        if (isPocket(slot)) {
            return pockets.removeItemNoUpdate(slot);
        }

        return isArmor(slot) ? unequip(equipmentAt(slot)) : ItemStack.EMPTY;
    }

    @Override
    public void setItem(int slot, ItemStack stack) {
        if (isPocket(slot)) {
            pockets.setItem(slot, stack);
        } else if (isArmor(slot)) {
            equip(equipmentAt(slot), stack);
        }
    }

    @Override
    public void setChanged() {
        pockets.setChanged();
    }

    @Override
    public boolean stillValid(Player player) {
        return true;
    }

    @Override
    public void clearContent() {
        for (int slot = 0; slot < SIZE; slot++) {
            removeItemNoUpdate(slot);
        }
    }

    private void equip(EquipmentSlot slot, ItemStack stack) {
        merchant.createEquipmentSlotContainer(slot).setItem(0, stack);
    }

    private ItemStack unequip(EquipmentSlot slot) {
        ItemStack stack = merchant.getItemBySlot(slot);
        merchant.setItemSlot(slot, ItemStack.EMPTY);
        return stack;
    }
}
