package com.moonlightc.limen.client.gui;

import com.moonlightc.limen.Limen;
import com.moonlightc.limen.inventory.CampfireBrewMenu;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.screens.inventory.AbstractContainerScreen;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.entity.player.Inventory;

/**
 * Plain floating GUI for the campfire brew option: a potion slot and an arrow slot feeding a result slot,
 * laid out like an anvil. Draws its own dark panel and slot boxes (no texture) to match the other campfire
 * sub-screens; its supplied texture contains the layout and recipe decoration.
 */
public class CampfireBrewScreen extends AbstractContainerScreen<CampfireBrewMenu> {
    private static final ResourceLocation BACKGROUND = Limen.id("textures/gui/container/campfire_brew.png");

    public CampfireBrewScreen(CampfireBrewMenu menu, Inventory playerInventory, Component title) {
        super(menu, playerInventory, title);
        this.imageWidth = 176;
        this.imageHeight = 166;
    }

    @Override
    protected void init() {
        super.init();
        this.addRenderableWidget(Button.builder(
                        Component.translatable("gui.limen.campfire_back"), b -> onBack())
                .bounds(this.leftPos + this.imageWidth - 50, this.topPos + 2, 44, 12)
                .build());
    }

    private void onBack() {
        if (this.minecraft != null && this.minecraft.gameMode != null) {
            this.minecraft.gameMode.handleInventoryButtonClick(this.menu.containerId, CampfireBrewMenu.BACK_BUTTON);
        }
    }

    @Override
    public void render(GuiGraphics graphics, int mouseX, int mouseY, float partialTick) {
        this.renderBackground(graphics);
        super.render(graphics, mouseX, mouseY, partialTick);
        this.renderTooltip(graphics, mouseX, mouseY);
    }

    @Override
    protected void renderBg(GuiGraphics graphics, float partialTick, int mouseX, int mouseY) {
        graphics.blit(BACKGROUND, this.leftPos, this.topPos,
                0, 0, this.imageWidth, this.imageHeight, 256, 256);
    }

    @Override
    protected void renderLabels(GuiGraphics graphics, int mouseX, int mouseY) {
        // The texture supplies the layout and recipe decoration; omit title and text overlays.
    }
}
