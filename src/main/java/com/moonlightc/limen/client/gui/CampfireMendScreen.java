package com.moonlightc.limen.client.gui;

import com.moonlightc.limen.Limen;
import com.moonlightc.limen.inventory.CampfireMendMenu;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.screens.inventory.AbstractContainerScreen;
import net.minecraft.client.gui.screens.inventory.InventoryScreen;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.entity.player.Inventory;

/**
 * Plain floating GUI for the campfire mend option: an item slot and an industrial-tape slot feeding a
 * result slot, laid out like an anvil, plus the player's armor column and offhand slot on the left so gear
 * can be stripped and fed in. The supplied texture contains the complete panel, slots and repair symbols;
 * the result is server-driven, so the screen only renders slots and navigation.
 */
public class CampfireMendScreen extends AbstractContainerScreen<CampfireMendMenu> {
    private static final ResourceLocation BACKGROUND = Limen.id("textures/gui/container/campfire_mend.png");

    public CampfireMendScreen(CampfireMendMenu menu, Inventory playerInventory, Component title) {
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
            this.minecraft.gameMode.handleInventoryButtonClick(this.menu.containerId, CampfireMendMenu.BACK_BUTTON);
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
        if (this.minecraft != null && this.minecraft.player != null) {
            InventoryScreen.renderEntityInInventoryFollowsMouse(
                    graphics,
                    this.leftPos + 48, this.topPos + 75,
                    30,
                    (float) (this.leftPos + 48 - mouseX),
                    (float) (this.topPos + 25 - mouseY),
                    this.minecraft.player);
        }
    }

    @Override
    protected void renderLabels(GuiGraphics graphics, int mouseX, int mouseY) {
        // The texture supplies the full layout; no workstation title or text overlays are needed.
    }
}
