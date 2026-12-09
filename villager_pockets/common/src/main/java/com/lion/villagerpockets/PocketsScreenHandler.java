package com.lion.villagerpockets;

import com.lion.villagerpockets.config.VillagerPocketsConfig;
import net.minecraft.world.Container;
import net.minecraft.world.SimpleContainer;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.npc.villager.AbstractVillager;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.ChestMenu;
import net.minecraft.world.inventory.MenuType;
import net.minecraft.world.inventory.Slot;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.enchantment.EnchantmentEffectComponents;
import net.minecraft.world.item.enchantment.EnchantmentHelper;

public class PocketsScreenHandler extends ChestMenu {
    private static final int ROWS = 2;

    private final AbstractVillager merchant;
    private final boolean editable;

    public PocketsScreenHandler(int syncId, Inventory playerInventory, AbstractVillager merchant) {
        this(syncId, playerInventory, merchant, isEditable(merchant));
    }

    /// Like the vanilla dispenser, only a mob that can pick up loot takes items.
    private static boolean isEditable(AbstractVillager merchant) {
        return VillagerPocketsConfig.get().editablePockets && merchant.canPickUpLoot();
    }

    private PocketsScreenHandler(int syncId, Inventory playerInventory, AbstractVillager merchant, boolean editable) {
        super(MenuType.GENERIC_9x2, syncId, playerInventory, editable ? new PocketsInventory(merchant) : snapshot(merchant), ROWS);
        this.merchant = merchant;
        this.editable = editable;
    }

    private static Container snapshot(AbstractVillager merchant) {
        PocketsInventory live = new PocketsInventory(merchant);
        SimpleContainer snapshot = new SimpleContainer(PocketsInventory.SIZE);
        for (int slot = 0; slot < PocketsInventory.SIZE; slot++) {
            snapshot.setItem(slot, live.getItem(slot).copy());
        }
        return snapshot;
    }

    @Override
    protected Slot addSlot(Slot slot) {
        if (slot.container instanceof Inventory) {
            return super.addSlot(slot);
        }

        // Only the view-only window uses a snapshot instead of the live pockets.
        if (!(slot.container instanceof PocketsInventory pockets)) {
            return super.addSlot(new LockedSlot(slot.container, slot.getContainerSlot(), slot.x, slot.y));
        }

        int index = slot.getContainerSlot();

        if (PocketsInventory.isArmor(index)) {
            return super.addSlot(new ArmorSlot(pockets, index, slot.x, slot.y));
        }

        return super.addSlot(PocketsInventory.isPocket(index) ? slot : new LockedSlot(pockets, index, slot.x, slot.y));
    }

    @Override
    public ItemStack quickMoveStack(Player player, int slot) {
        // The vanilla merge step ignores mayPlace, so a shift-click would stack into locked slots.
        if (!editable) {
            return ItemStack.EMPTY;
        }

        if (slot < PocketsInventory.SIZE) {
            return super.quickMoveStack(player, slot);
        }

        Slot source = this.slots.get(slot);

        if (!source.hasItem()) {
            return ItemStack.EMPTY;
        }

        ItemStack stack = source.getItem();
        ItemStack original = stack.copy();
        int armorSlot = freeArmorSlotFor(stack);
        boolean moved = armorSlot >= 0
                ? this.moveItemStackTo(stack, armorSlot, armorSlot + 1, false)
                : this.moveItemStackTo(stack, 0, PocketsInventory.POCKETS, false);

        if (!moved) {
            return ItemStack.EMPTY;
        }

        if (stack.isEmpty()) {
            source.setByPlayer(ItemStack.EMPTY);
        } else {
            source.setChanged();
        }

        // An empty result ends the vanilla shift-click loop, so the rest of the stack stays with the player.
        return armorSlot >= 0 ? ItemStack.EMPTY : original;
    }

    private int freeArmorSlotFor(ItemStack stack) {
        for (int slot = PocketsInventory.ROW; slot < PocketsInventory.ROW + PocketsInventory.ARMOR_COUNT; slot++) {
            Slot target = this.slots.get(slot);

            if (!target.hasItem() && target.mayPlace(stack)) {
                return slot;
            }
        }

        return -1;
    }

    @Override
    public boolean stillValid(Player player) {
        return merchant.isAlive() && player.isWithinEntityInteractionRange(merchant, 4.0);
    }

    /// Follows the vanilla player armor slot: one item of the matching type, no removal with Curse of Binding.
    private static final class ArmorSlot extends Slot {
        private final Mob owner;
        private final EquipmentSlot equipmentSlot;

        private ArmorSlot(PocketsInventory container, int index, int x, int y) {
            super(container, index, x, y);
            this.owner = container.merchant();
            this.equipmentSlot = PocketsInventory.equipmentAt(index);
        }

        @Override
        public int getMaxStackSize() {
            return 1;
        }

        @Override
        public boolean mayPlace(ItemStack stack) {
            return owner.isEquippableInSlot(stack, equipmentSlot);
        }

        @Override
        public boolean mayPickup(Player player) {
            ItemStack stack = this.getItem();

            if (stack.isEmpty() || player.isCreative()) {
                return true;
            }

            return !EnchantmentHelper.has(stack, EnchantmentEffectComponents.PREVENT_ARMOR_CHANGE);
        }
    }

    private static final class LockedSlot extends Slot {
        private LockedSlot(Container container, int index, int x, int y) {
            super(container, index, x, y);
        }

        @Override
        public boolean mayPlace(ItemStack stack) {
            return false;
        }

        @Override
        public boolean mayPickup(Player player) {
            return false;
        }
    }
}
