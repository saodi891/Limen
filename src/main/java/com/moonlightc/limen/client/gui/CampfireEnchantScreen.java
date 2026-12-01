package com.moonlightc.limen.client.gui;

import com.moonlightc.limen.Limen;
import com.moonlightc.limen.inventory.CampfireEnchantMenu;
import com.moonlightc.limen.inventory.CampfireEnchantMenu.EnchantOffer;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.screens.inventory.AbstractContainerScreen;
import net.minecraft.client.resources.sounds.SimpleSoundInstance;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.util.Mth;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.item.ItemStack;

import java.util.List;

/**
 * Plain floating GUI for the campfire enchant option: an input slot for the weapon, a column of the
 * tier's random enchant offers (each showing its level and point cost), a reroll button, and the
 * inserted enchantment points. Offers are rebuilt whenever the input, tier or seed change;
 * clicking one sends its index as a menu button, and reroll sends {@link CampfireEnchantMenu#REROLL_BUTTON}.
 */
public class CampfireEnchantScreen extends AbstractContainerScreen<CampfireEnchantMenu> {
    private static final ResourceLocation BACKGROUND = Limen.id("textures/gui/container/campfire_enchant.png");
    private static final int OFFER_X = 60;
    private static final int OFFER_Y = 14;
    private static final int OFFER_WIDTH = 108;
    private static final int OFFER_AREA_HEIGHT = 57;
    private static final int VISIBLE_OFFER_COUNT = 3;
    private static final int OFFER_ROW_TEXTURE_X = 0;
    private static final int OFFER_ROW_TEXTURE_Y = 166;
    private static final int OFFER_ROW_TEXTURE_WIDTH = 108;
    private static final int OFFER_ROW_TEXTURE_HEIGHT = 19;
    private static final int OFFER_COST_ICON_X = OFFER_X;
    private static final int OFFER_COST_ICON_SIZE = 16;
    private static final int OFFER_COST_TEXTURE_X = 0;
    private static final int OFFER_COST_AFFORDABLE_TEXTURE_Y = 224;
    private static final int OFFER_COST_UNAFFORDABLE_TEXTURE_Y = 240;
    // These two 18x18 state sprites replace the disabled art already drawn into the background.
    // Keep them aligned with the background's original positions or parts of the disabled icons show through.
    private static final int REROLL_COST_X = 14;
    private static final int REROLL_X = 35;
    private static final int REROLL_Y = 44;
    private static final int REROLL_ICON_SIZE = 18;
    private static final int REROLL_COST = 1;
    private static final int REROLL_AVAILABLE_COST_U = 54;
    private static final int REROLL_AVAILABLE_BUTTON_U = 75;
    private static final int REROLL_HOVER_COST_U = 54;
    private static final int REROLL_HOVER_BUTTON_U = 96;
    private static final int REROLL_STATE_V = 224;

    private List<EnchantOffer> offers = List.of();
    private ItemStack lastInput = ItemStack.EMPTY;
    private int lastTier = Integer.MIN_VALUE;
    private int lastSeed = Integer.MIN_VALUE;
    private int hoveredOffer = -1;
    private int firstVisibleOffer;

    public CampfireEnchantScreen(CampfireEnchantMenu menu, Inventory playerInventory, Component title) {
        super(menu, playerInventory, title);
        this.imageWidth = 176;
        this.imageHeight = 166;
    }

    @Override
    protected void init() {
        super.init();
        this.addRenderableWidget(Button.builder(
                        Component.translatable("gui.limen.campfire_back"), b -> onClick(CampfireEnchantMenu.BACK_BUTTON))
                .bounds(this.leftPos + this.imageWidth - 50, this.topPos, 44, 12)
                .build());
        rebuildOffers();
    }

    @Override
    protected void containerTick() {
        super.containerTick();
        ItemStack input = this.menu.getInput();
        if (!ItemStack.isSameItemSameTags(input, this.lastInput)
                || this.menu.getTier() != this.lastTier
                || this.menu.getSeed() != this.lastSeed) {
            rebuildOffers();
        }
    }

    private void rebuildOffers() {
        ItemStack input = this.menu.getInput();
        this.lastInput = input.copy();
        this.lastTier = this.menu.getTier();
        this.lastSeed = this.menu.getSeed();
        this.offers = CampfireEnchantMenu.computeOffers(input, this.lastTier, this.lastSeed);
        this.hoveredOffer = -1;
        this.firstVisibleOffer = 0;
    }

    private void onClick(int id) {
        if (this.minecraft != null && this.minecraft.gameMode != null) {
            this.minecraft.gameMode.handleInventoryButtonClick(this.menu.containerId, id);
        }
    }

    /** Hand-drawn offer and reroll hitboxes are not vanilla Button widgets, so supply their normal UI click. */
    private void playButtonClick() {
        if (this.minecraft != null) {
            this.minecraft.getSoundManager().play(
                    SimpleSoundInstance.forUI(SoundEvents.UI_BUTTON_CLICK, 1.0F));
        }
    }

    private int offerAt(double mouseX, double mouseY) {
        double x = mouseX - this.leftPos;
        double y = mouseY - this.topPos;
        if (this.offers.isEmpty() || x < OFFER_X || x >= OFFER_X + OFFER_WIDTH
                || y < OFFER_Y || y >= OFFER_Y + OFFER_AREA_HEIGHT) {
            return -1;
        }
        int visibleRow = (int) ((y - OFFER_Y) / OFFER_ROW_TEXTURE_HEIGHT);
        int index = this.firstVisibleOffer + visibleRow;
        return visibleRow < VISIBLE_OFFER_COUNT && index < this.offers.size() ? index : -1;
    }

    @Override
    public boolean mouseScrolled(double mouseX, double mouseY, double scrollDelta) {
        double x = mouseX - this.leftPos;
        double y = mouseY - this.topPos;
        if (scrollDelta != 0 && x >= OFFER_X && x < OFFER_X + OFFER_WIDTH
                && y >= OFFER_Y && y < OFFER_Y + OFFER_AREA_HEIGHT
                && this.offers.size() > VISIBLE_OFFER_COUNT) {
            int maxFirst = this.offers.size() - VISIBLE_OFFER_COUNT;
            this.firstVisibleOffer = Mth.clamp(
                    this.firstVisibleOffer + (scrollDelta < 0 ? 1 : -1), 0, maxFirst);
            return true;
        }
        return super.mouseScrolled(mouseX, mouseY, scrollDelta);
    }

    @Override
    public boolean mouseClicked(double mouseX, double mouseY, int button) {
        if (button == 0) {
            int offer = offerAt(mouseX, mouseY);
            if (offer >= 0) {
                onClick(offer);
                return true;
            }
            double x = mouseX - this.leftPos;
            double y = mouseY - this.topPos;
            if (this.menu.getEnchantmentPoints() >= REROLL_COST
                    && x >= REROLL_X && x < REROLL_X + REROLL_ICON_SIZE
                    && y >= REROLL_Y && y < REROLL_Y + REROLL_ICON_SIZE) {
                playButtonClick();
                onClick(CampfireEnchantMenu.REROLL_BUTTON);
                return true;
            }
        }
        return super.mouseClicked(mouseX, mouseY, button);
    }

    @Override
    public void render(GuiGraphics graphics, int mouseX, int mouseY, float partialTick) {
        this.renderBackground(graphics);
        this.hoveredOffer = offerAt(mouseX, mouseY);
        super.render(graphics, mouseX, mouseY, partialTick);
        this.renderTooltip(graphics, mouseX, mouseY);
    }

    @Override
    protected void renderBg(GuiGraphics graphics, float partialTick, int mouseX, int mouseY) {
        // The actual interface occupies the top-left 176x166 region. The rest of the 256x256
        // image is a sprite sheet for offer rows and reroll states, not additional screen background.
        graphics.blit(BACKGROUND, this.leftPos, this.topPos,
                0, 0, this.imageWidth, this.imageHeight, 256, 256);

        boolean canReroll = this.menu.getEnchantmentPoints() >= REROLL_COST;
        boolean hoveringReroll = canReroll
                && mouseX >= this.leftPos + REROLL_X && mouseX < this.leftPos + REROLL_X + REROLL_ICON_SIZE
                && mouseY >= this.topPos + REROLL_Y && mouseY < this.topPos + REROLL_Y + REROLL_ICON_SIZE;
        if (canReroll) {
            int costU = hoveringReroll ? REROLL_HOVER_COST_U : REROLL_AVAILABLE_COST_U;
            int buttonU = hoveringReroll ? REROLL_HOVER_BUTTON_U : REROLL_AVAILABLE_BUTTON_U;
            graphics.blit(BACKGROUND, this.leftPos + REROLL_COST_X, this.topPos + REROLL_Y,
                    costU, REROLL_STATE_V, REROLL_ICON_SIZE, REROLL_ICON_SIZE, 256, 256);
            graphics.blit(BACKGROUND, this.leftPos + REROLL_X, this.topPos + REROLL_Y,
                    buttonU, REROLL_STATE_V, REROLL_ICON_SIZE, REROLL_ICON_SIZE, 256, 256);
        }

        for (int row = 0; row < VISIBLE_OFFER_COUNT; row++) {
            int i = this.firstVisibleOffer + row;
            if (i >= this.offers.size()) {
                break;
            }
            EnchantOffer offer = this.offers.get(i);
            boolean affordable = this.menu.getEnchantmentPoints() >= offer.cost();
            int stateRow = !affordable ? 1 : i == this.hoveredOffer ? 2 : 0;
            graphics.blit(BACKGROUND,
                    this.leftPos + OFFER_X, this.topPos + OFFER_Y + row * OFFER_ROW_TEXTURE_HEIGHT,
                    OFFER_ROW_TEXTURE_X, OFFER_ROW_TEXTURE_Y + stateRow * OFFER_ROW_TEXTURE_HEIGHT,
                    OFFER_WIDTH, OFFER_ROW_TEXTURE_HEIGHT, 256, 256);
        }
    }

    @Override
    protected void renderLabels(GuiGraphics graphics, int mouseX, int mouseY) {
        for (int row = 0; row < VISIBLE_OFFER_COUNT; row++) {
            int i = this.firstVisibleOffer + row;
            if (i >= this.offers.size()) {
                break;
            }
            EnchantOffer offer = this.offers.get(i);
            int y = OFFER_Y + row * OFFER_ROW_TEXTURE_HEIGHT;
            boolean affordable = this.menu.getEnchantmentPoints() >= offer.cost();
            int color = !affordable ? 0x332E25 : i == this.hoveredOffer ? 0xFCFC7E : 0x675D49;
            int costSprite = Mth.clamp(offer.cost(), 1, 3) - 1;
            int costTextureX = OFFER_COST_TEXTURE_X + costSprite * OFFER_COST_ICON_SIZE;
            int costTextureY = affordable
                    ? OFFER_COST_AFFORDABLE_TEXTURE_Y
                    : OFFER_COST_UNAFFORDABLE_TEXTURE_Y;
            graphics.blit(BACKGROUND,
                    OFFER_COST_ICON_X, y + 3,
                    costTextureX, costTextureY,
                    OFFER_COST_ICON_SIZE, OFFER_COST_ICON_SIZE,
                    256, 256);
            // The supplied atlas has sprites for costs 1–3. Keep larger costs legible rather
            // than silently presenting the three-point icon as their exact cost.
            if (offer.cost() > 3) {
                graphics.drawString(this.font, Integer.toString(offer.cost()),
                        OFFER_COST_ICON_X + 8, y + 9, 0xFFFFFF, true);
            }
            Component name = offer.enchantment().getFullname(offer.level());
            graphics.drawString(this.font, name, OFFER_X + 22, y + 5, color, false);
        }
    }
}
