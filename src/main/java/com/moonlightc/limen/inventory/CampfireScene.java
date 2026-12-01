package com.moonlightc.limen.inventory;

import com.moonlightc.limen.registry.ModItems;
import net.minecraft.core.BlockPos;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.AbstractContainerMenu;
import net.minecraft.world.inventory.ClickType;
import net.minecraft.world.inventory.Slot;
import net.minecraft.world.item.ItemStack;

/**
 * Marks a menu that drives the campfire "peace scene": while it is the open container the overhead
 * camera arms itself and nearby vanilla hostiles are pushed away. Both the roasting station and the
 * options hub expose the campfire they are tied to through this interface so the client camera and the
 * server-side flee/close logic can react to either without caring which menu is open.
 */
public interface CampfireScene {
    BlockPos getCampfirePos();

    /**
     * Keeps the raw marshmallow used to enter the campfire scene fixed in the player's hotbar.
     * This covers ordinary pickup/drop/shift-click operations, plus number-key swaps initiated
     * while the cursor is over a different menu slot.
     */
    static boolean blocksHotbarMarshmallowClick(AbstractContainerMenu menu, Player player,
                                                int slotId, int button, ClickType clickType) {
        if (slotId >= 0 && slotId < menu.slots.size()
                && isLockedHotbarSlot(menu.slots.get(slotId), player)) {
            return true;
        }

        if (clickType == ClickType.SWAP && button >= 0 && button < 9
                && isRawMarshmallow(player.getInventory().getItem(button))) {
            return true;
        }

        if (clickType == ClickType.PICKUP_ALL && isRawMarshmallow(menu.getCarried())) {
            ItemStack carried = menu.getCarried();
            for (int hotbarSlot = 0; hotbarSlot < 9; hotbarSlot++) {
                ItemStack hotbarStack = player.getInventory().getItem(hotbarSlot);
                if (isRawMarshmallow(hotbarStack)
                        && ItemStack.isSameItemSameTags(carried, hotbarStack)) {
                    return true;
                }
            }
        }

        return false;
    }

    private static boolean isLockedHotbarSlot(Slot slot, Player player) {
        int inventorySlot = slot.getContainerSlot();
        return slot.container == player.getInventory()
                && inventorySlot >= 0 && inventorySlot < 9
                && isRawMarshmallow(slot.getItem());
    }

    private static boolean isRawMarshmallow(ItemStack stack) {
        return stack.is(ModItems.MARSHMALLOW_ONASTICK.get())
                || stack.is(ModItems.MARSHMALLOW_ONABLAZEROD.get());
    }
}
