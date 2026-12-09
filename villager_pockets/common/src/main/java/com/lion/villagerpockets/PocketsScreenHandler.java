package com.lion.villagerpockets;

import com.lion.villagerpockets.config.VillagerPocketsConfig;
import net.minecraft.component.EnchantmentEffectComponentTypes;
import net.minecraft.enchantment.EnchantmentHelper;
import net.minecraft.entity.EquipmentSlot;
import net.minecraft.entity.mob.MobEntity;
import net.minecraft.entity.passive.MerchantEntity;
import net.minecraft.entity.player.PlayerEntity;
import net.minecraft.entity.player.PlayerInventory;
import net.minecraft.inventory.Inventory;
import net.minecraft.inventory.SimpleInventory;
import net.minecraft.item.ItemStack;
import net.minecraft.screen.GenericContainerScreenHandler;
import net.minecraft.screen.ScreenHandlerType;
import net.minecraft.screen.slot.Slot;

public class PocketsScreenHandler extends GenericContainerScreenHandler {
    private static final int ROWS = 2;

    private final MerchantEntity merchant;
    private final boolean editable;

    public PocketsScreenHandler(int syncId, PlayerInventory playerInventory, MerchantEntity merchant) {
        this(syncId, playerInventory, merchant, isEditable(merchant));
    }

    /// Like the vanilla dispenser, only a mob that can pick up loot takes items.
    private static boolean isEditable(MerchantEntity merchant) {
        return VillagerPocketsConfig.get().editablePockets && merchant.canPickUpLoot();
    }

    private PocketsScreenHandler(
            int syncId,
            PlayerInventory playerInventory,
            MerchantEntity merchant,
            boolean editable
    ) {
        super(ScreenHandlerType.GENERIC_9X2, syncId, playerInventory, editable ? new PocketsInventory(merchant) : snapshot(merchant), ROWS);
        this.merchant = merchant;
        this.editable = editable;
    }

    private static Inventory snapshot(MerchantEntity merchant) {
        PocketsInventory live = new PocketsInventory(merchant);
        SimpleInventory snapshot = new SimpleInventory(PocketsInventory.SIZE);
        for (int slot = 0; slot < PocketsInventory.SIZE; slot++) {
            snapshot.setStack(slot, live.getStack(slot).copy());
        }
        return snapshot;
    }

    @Override
    protected Slot addSlot(Slot slot) {
        if (slot.inventory instanceof PlayerInventory) {
            return super.addSlot(slot);
        }

        // Only the view-only window uses a snapshot instead of the live pockets.
        if (!(slot.inventory instanceof PocketsInventory pockets)) {
            return super.addSlot(new LockedSlot(slot.inventory, slot.getIndex(), slot.x, slot.y));
        }

        int index = slot.getIndex();

        if (PocketsInventory.isArmor(index)) {
            return super.addSlot(new ArmorSlot(pockets, index, slot.x, slot.y));
        }

        return super.addSlot(PocketsInventory.isPocket(index) ? slot : new LockedSlot(pockets, index, slot.x, slot.y));
    }

    @Override
    public ItemStack quickMove(PlayerEntity player, int slot) {
        // The vanilla merge step ignores canInsert, so a shift-click would stack into locked slots.
        if (!editable) {
            return ItemStack.EMPTY;
        }

        if (slot < PocketsInventory.SIZE) {
            return super.quickMove(player, slot);
        }

        Slot source = this.slots.get(slot);

        if (!source.hasStack()) {
            return ItemStack.EMPTY;
        }

        ItemStack stack = source.getStack();
        ItemStack original = stack.copy();
        int armorSlot = freeArmorSlotFor(stack);
        boolean moved = armorSlot >= 0
                ? this.insertItem(stack, armorSlot, armorSlot + 1, false)
                : this.insertItem(stack, 0, PocketsInventory.POCKETS, false);

        if (!moved) {
            return ItemStack.EMPTY;
        }

        if (stack.isEmpty()) {
            source.setStack(ItemStack.EMPTY);
        } else {
            source.markDirty();
        }

        // An empty result ends the vanilla shift-click loop, so the rest of the stack stays with the player.
        return armorSlot >= 0 ? ItemStack.EMPTY : original;
    }

    private int freeArmorSlotFor(ItemStack stack) {
        for (int slot = PocketsInventory.ROW; slot < PocketsInventory.ROW + PocketsInventory.ARMOR_COUNT; slot++) {
            Slot target = this.slots.get(slot);

            if (!target.hasStack() && target.canInsert(stack)) {
                return slot;
            }
        }

        return -1;
    }

    @Override
    public boolean canUse(PlayerEntity player) {
        return merchant.isAlive() && player.canInteractWithEntity(merchant, 4.0);
    }

    /// Follows the vanilla player armor slot: one item of the matching type, no removal with Curse of Binding.
    private static final class ArmorSlot extends Slot {
        private final EquipmentSlot equipmentSlot;
        private final MobEntity owner;

        private ArmorSlot(PocketsInventory inventory, int index, int x, int y) {
            super(inventory, index, x, y);
            this.equipmentSlot = PocketsInventory.equipmentAt(index);
            this.owner = inventory.merchant();
        }

        @Override
        public int getMaxItemCount() {
            return 1;
        }

        @Override
        public boolean canInsert(ItemStack stack) {
            return owner.getPreferredEquipmentSlot(stack) == equipmentSlot;
        }

        @Override
        public boolean canTakeItems(PlayerEntity player) {
            ItemStack stack = this.getStack();

            if (stack.isEmpty() || player.isCreative()) {
                return true;
            }

            return !EnchantmentHelper.hasAnyEnchantmentsWith(stack, EnchantmentEffectComponentTypes.PREVENT_ARMOR_CHANGE);
        }
    }

    private static final class LockedSlot extends Slot {
        private LockedSlot(Inventory inventory, int index, int x, int y) {
            super(inventory, index, x, y);
        }

        @Override
        public boolean canInsert(ItemStack stack) {
            return false;
        }

        @Override
        public boolean canTakeItems(PlayerEntity player) {
            return false;
        }
    }
}
