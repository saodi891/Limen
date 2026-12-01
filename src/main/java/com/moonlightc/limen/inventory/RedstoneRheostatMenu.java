package com.moonlightc.limen.inventory;

import com.moonlightc.limen.block.RedstoneRheostatBlock;
import com.moonlightc.limen.registry.ModBlocks;
import com.moonlightc.limen.registry.ModMenuTypes;
import net.minecraft.core.BlockPos;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.AbstractContainerMenu;
import net.minecraft.world.inventory.ContainerLevelAccess;
import net.minecraft.world.inventory.DataSlot;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.state.BlockState;

public final class RedstoneRheostatMenu extends AbstractContainerMenu {
    private final ContainerLevelAccess access;
    private final DataSlot level = DataSlot.standalone();
    private final DataSlot powered = DataSlot.standalone();

    public RedstoneRheostatMenu(int containerId, Inventory inventory, FriendlyByteBuf data) {
        this(containerId, inventory, ContainerLevelAccess.create(inventory.player.level(), data.readBlockPos()));
    }

    public RedstoneRheostatMenu(int containerId, Inventory inventory, ContainerLevelAccess access) {
        super(ModMenuTypes.REDSTONE_RHEOSTAT.get(), containerId);
        this.access = access;
        this.addDataSlot(this.level);
        this.addDataSlot(this.powered);
        this.refreshValues();
    }

    private void refreshValues() {
        this.access.evaluate((world, pos) -> {
            BlockState state = world.getBlockState(pos);
            if (state.is(ModBlocks.REDSTONE_RHEOSTAT.get())) {
                this.level.set(state.getValue(RedstoneRheostatBlock.LEVEL));
                this.powered.set(state.getValue(RedstoneRheostatBlock.POWERED) ? 1 : 0);
            }
            return 0;
        }, 0);
    }

    @Override
    public void broadcastChanges() {
        this.refreshValues();
        super.broadcastChanges();
    }

    public int getLevel() {
        return this.level.get();
    }

    public boolean isPowered() {
        return this.powered.get() != 0;
    }

    @Override
    public boolean clickMenuButton(Player player, int id) {
        if (id < 0 || id > 3 || !this.stillValid(player)) {
            return false;
        }
        final boolean[] changed = {false};
        this.access.execute((world, pos) -> {
            BlockState state = world.getBlockState(pos);
            if (!state.is(ModBlocks.REDSTONE_RHEOSTAT.get())) {
                return;
            }
            int bit = 1 << (3 - id);
            int newLevel = state.getValue(RedstoneRheostatBlock.LEVEL) ^ bit;
            world.setBlock(pos, state.setValue(RedstoneRheostatBlock.LEVEL, newLevel), 3);
            world.updateNeighborsAt(pos, state.getBlock());
            changed[0] = true;
        });
        this.refreshValues();
        this.broadcastChanges();
        return changed[0];
    }

    @Override
    public boolean stillValid(Player player) {
        return AbstractContainerMenu.stillValid(this.access, player, ModBlocks.REDSTONE_RHEOSTAT.get());
    }

    @Override
    public void removed(Player player) {
        super.removed(player);
        this.access.execute((level, pos) -> {
            BlockState state = level.getBlockState(pos);
            if (state.getBlock() instanceof RedstoneRheostatBlock rheostat) {
                rheostat.recheckInputAndOutput(level, pos);
            }
        });
    }

    @Override
    public ItemStack quickMoveStack(Player player, int index) {
        return ItemStack.EMPTY;
    }
}
