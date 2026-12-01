package com.moonlightc.limen.client.gui;

import com.moonlightc.limen.inventory.RedstoneRheostatMenu;
import com.moonlightc.limen.Limen;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.screens.inventory.AbstractContainerScreen;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.world.entity.player.Inventory;

public final class RedstoneRheostatScreen extends AbstractContainerScreen<RedstoneRheostatMenu> {
    private static final ResourceLocation BACKGROUND = Limen.id("textures/gui/redstone_rheostat.png");
    private static final int[] BUTTON_X = {98, 116, 134, 152};

    public RedstoneRheostatScreen(RedstoneRheostatMenu menu, Inventory inventory, Component title) {
        super(menu, inventory, title);
        this.imageWidth = 176;
        this.imageHeight = 166;
    }

    @Override
    protected void renderBg(GuiGraphics graphics, float partialTick, int mouseX, int mouseY) {
        graphics.blit(BACKGROUND, this.leftPos, this.topPos, 0, 0, this.imageWidth, this.imageHeight);

        int value = this.menu.getLevel();
        boolean input = this.menu.isPowered();
        int tens = value / 10;
        int ones = value % 10;
        this.blitDigit(graphics, 20, 30, tens, input);
        this.blitDigit(graphics, 56, 30, ones, input);

        // Each bit independently draws the same 14x48 overlay at its own horizontal position.
        for (int i = 0; i < 4; i++) {
            if ((value & (1 << (3 - i))) != 0) {
                graphics.blit(BACKGROUND, this.leftPos + BUTTON_X[i], this.topPos + 23,
                        180, 23, 14, 48);
            }
        }
    }

    private void blitDigit(GuiGraphics graphics, int x, int y, int digit, boolean input) {
        int u = input ? 233 : 201;
        int v;
        if (digit <= 7) {
            v = digit * 30;
        } else {
            u = input ? 176 : 144;
            v = digit == 8 ? 180 : 210;
        }
        graphics.blit(BACKGROUND, this.leftPos + x, this.topPos + y, u, v, 20, 28);
    }

    @Override
    protected void renderLabels(GuiGraphics graphics, int mouseX, int mouseY) {
        graphics.drawString(this.font, this.title, 8, 6, 0x404040, false);
    }

    @Override
    public void render(GuiGraphics graphics, int mouseX, int mouseY, float partialTick) {
        this.renderBackground(graphics);
        super.render(graphics, mouseX, mouseY, partialTick);
        this.renderTooltip(graphics, mouseX, mouseY);
    }

    @Override
    public boolean mouseClicked(double mouseX, double mouseY, int button) {
        if (button == 0) {
            for (int i = 0; i < BUTTON_X.length; i++) {
                int x = this.leftPos + BUTTON_X[i];
                int y = this.topPos + 53;
                if (mouseX >= x && mouseX < x + 14 && mouseY >= y && mouseY < y + 18) {
                    this.minecraft.gameMode.handleInventoryButtonClick(this.menu.containerId, i);
                    this.minecraft.getSoundManager().play(
                            net.minecraft.client.resources.sounds.SimpleSoundInstance.forUI(
                                    SoundEvents.UI_BUTTON_CLICK, 1.0F));
                    return true;
                }
            }
        }
        return super.mouseClicked(mouseX, mouseY, button);
    }
}
