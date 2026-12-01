package com.moonlightc.limen.inventory;

import com.moonlightc.limen.event.CampfireRestManager;
import com.moonlightc.limen.registry.ModMenuTypes;
import net.minecraft.core.BlockPos;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.AbstractContainerMenu;
import net.minecraft.world.inventory.ClickType;
import net.minecraft.world.inventory.ContainerLevelAccess;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.CampfireBlock;

/**
 * Options hub opened by holding a marshmallow over a lit campfire at night. Replaces the roasting
 * station: it owns no slots, only a 3x2 button grid handled server-side through {@link #clickMenuButton}.
 *
 * <p>Rest is a campfire use immediately; completed mend, enchant and brew actions count when their result
 * is taken. Other placeholder buttons do not count. An awake campfire user contributes a campfire vote and
 * is excluded from the bed-sleep percentage; entering a bed replaces that vote with a normal bed vote. If
 * every active Overworld player uses a campfire, the night skips.
 * Rest deliberately does <em>not</em> set the player's respawn point. It additionally grants Regeneration II
 * for five seconds and roasts the held marshmallow into its cooked counterpart.
 */
public class CampfireHubMenu extends AbstractContainerMenu implements CampfireScene {
    public static final int BUTTON_REST = 0;
    public static final int BUTTON_EXIT = 1;
    public static final int BUTTON_WEAVE = 2;
    public static final int BUTTON_MEND = 3;
    public static final int BUTTON_ENCHANT = 4;
    public static final int BUTTON_BREW = 5;
    public static final int BUTTON_COUNT = 6;

    /** Regeneration II for five seconds — the reward for resting by a campfire. */
    private static final int REGEN_TICKS = 100;
    private static final int REGEN_AMPLIFIER = 1;

    /**
     * Persistent flag recording the day-number on which the player last obtained a campfire craft (or rested).
     * Stored in the Forge-persisted sub-tag so it survives relog/death. One campfire use per night: a night is
     * the tail of a single day-number window, so comparing against the current day gates the whole night.
     */
    private static final String SPENT_DAY_KEY = "limen:campfire_spent_day";
    /** Prevents a completed campfire vote from firing again if commands set the same night a second time. */
    private static final String CONSUMED_VOTE_DAY_KEY = "limen:campfire_consumed_vote_day";
    /**
     * Absolute server game-time when the player's Nether/End campfire cooldown ends. Nether and End share
     * this one cooldown, but it is completely independent from the Overworld's nightly-use marker.
     */
    private static final String OTHER_REALM_COOLDOWN_END_KEY = "limen:campfire_other_realm_cooldown_end";
    private static final long DAY_LENGTH = 24000L;
    private static final long NIGHT_START = 12542L;

    private final ContainerLevelAccess access;
    private final BlockPos campfirePos;
    private final boolean enchantUnlocked;
    private final boolean brewUnlocked;

    /** Client-side constructor. The campfire position rides along in the open packet's buffer. */
    public CampfireHubMenu(int containerId, Inventory inventory, FriendlyByteBuf data) {
        this(containerId, inventory, ContainerLevelAccess.NULL, data.readBlockPos(), data.readBoolean(),
                data.readBoolean());
    }

    public CampfireHubMenu(int containerId, Inventory inventory, ContainerLevelAccess access, BlockPos campfirePos,
                           boolean enchantUnlocked, boolean brewUnlocked) {
        super(ModMenuTypes.CAMPFIRE_HUB.get(), containerId);
        this.access = access;
        this.campfirePos = campfirePos;
        this.enchantUnlocked = enchantUnlocked;
        this.brewUnlocked = brewUnlocked;
    }

    @Override
    public BlockPos getCampfirePos() {
        return this.campfirePos;
    }

    /** Whether the player has the vanilla Enchanter advancement — gates the hub's Enchant option. */
    public boolean isEnchantUnlocked() {
        return this.enchantUnlocked;
    }

    /** Whether the player has the vanilla Local Brewery advancement — gates the hub's Brew option. */
    public boolean isBrewUnlocked() {
        return this.brewUnlocked;
    }

    @Override
    public boolean clickMenuButton(Player player, int id) {
        if (id < 0 || id >= BUTTON_COUNT) {
            return false;
        }
        if (id == BUTTON_EXIT) {
            player.closeContainer();
            return true;
        }
        if (id == BUTTON_ENCHANT) {
            if (player instanceof ServerPlayer serverPlayer) {
                if (CampfireEnchantMenu.hasEnchanterAdvancement(serverPlayer)) {
                    openEnchantMenu(serverPlayer);
                } else {
                    serverPlayer.displayClientMessage(
                            net.minecraft.network.chat.Component.translatable("message.limen.enchant_locked"), true);
                    serverPlayer.closeContainer();
                }
            }
            return true;
        }
        if (id == BUTTON_BREW) {
            if (player instanceof ServerPlayer serverPlayer) {
                if (CampfireBrewMenu.hasBreweryAdvancement(serverPlayer)) {
                    openBrewMenu(serverPlayer);
                } else {
                    serverPlayer.displayClientMessage(
                            net.minecraft.network.chat.Component.translatable("message.limen.brew_locked"), true);
                    serverPlayer.closeContainer();
                }
            }
            return true;
        }
        if (id == BUTTON_MEND) {
            if (player instanceof ServerPlayer serverPlayer) {
                openMendMenu(serverPlayer);
            }
            return true;
        }
        if (player instanceof ServerPlayer serverPlayer) {
            if (id == BUTTON_REST) {
                // Rest immediately counts as this player's campfire use for the night.
                if (!grantRestReward(serverPlayer)) {
                    serverPlayer.displayClientMessage(
                            net.minecraft.network.chat.Component.translatable(
                                    "message.limen.campfire_already_used"), true);
                }
            }
        }
        player.closeContainer();
        return true;
    }

    /**
     * The full campfire-rest reward for pressing Rest: Regeneration II for five seconds on top of the shared
     * craft reward (roasted marshmallow + campfire use for the night).
     */
    public static boolean grantRestReward(ServerPlayer player) {
        if (!grantCraftReward(player)) {
            return false;
        }
        player.addEffect(new MobEffectInstance(MobEffects.REGENERATION, REGEN_TICKS, REGEN_AMPLIFIER));
        return true;
    }

    /**
     * The craft-completion reward shared by the mend, enchant and brew sub-screens: the held marshmallow roasted
     * into its cooked counterpart. Deliberately omits Regeneration — that is reserved for players who actually
     * choose Rest. Also marks the player as having used the campfire tonight ({@link #markSpentTonight}): one
     * craft per night, after which the sub-menus lock.
     */
    public static boolean grantCraftReward(ServerPlayer player) {
        if (!canClaimCampfireReward(player)) {
            return false;
        }
        for (InteractionHand hand : InteractionHand.values()) {
            Item roasted = CampfireMenu.roastResult(player.getItemInHand(hand));
            if (roasted != null) {
                player.setItemInHand(hand, new ItemStack(roasted));
                markSpentTonight(player);
                CampfireRestManager.onCampfireUsed(player);
                return true;
            }
        }
        return false;
    }

    /**
     * Server-authoritative output gate shared by Rest, Mend, Enchant and Brew. A player must still be
     * holding a raw roastable marshmallow, must not already hold either cooked counterpart, and must not
     * have claimed another campfire result during this night/cooldown window.
     */
    public static boolean canClaimCampfireReward(Player player) {
        if (player instanceof ServerPlayer serverPlayer && hasSpentTonight(serverPlayer)) {
            return false;
        }
        boolean hasRawMarshmallow = false;
        for (InteractionHand hand : InteractionHand.values()) {
            ItemStack held = player.getItemInHand(hand);
            if (isCookedMarshmallow(held)) {
                return false;
            }
            if (CampfireMenu.roastResult(held) != null) {
                hasRawMarshmallow = true;
            }
        }
        return hasRawMarshmallow;
    }

    private static boolean isCookedMarshmallow(ItemStack stack) {
        return stack.is(com.moonlightc.limen.registry.ModItems.COOKED_MARSHMALLOW_ONASTICK.get())
                || stack.is(com.moonlightc.limen.registry.ModItems.COOKED_MARSHMALLOW_ONABLAZEROD.get());
    }

    /**
     * Records a successful campfire use. In the Overworld this marks the current night; in the Nether or End
     * it starts a 24000-tick per-player cooldown measured against the Overworld's game time. Using a server-wide
     * clock means the cooldown keeps progressing while this player is offline, provided the server remains up.
     */
    public static void markSpentTonight(ServerPlayer player) {
        CompoundTag data = persistentData(player);
        if (player.level().dimension() == net.minecraft.world.level.Level.OVERWORLD) {
            data.putLong(SPENT_DAY_KEY, currentCampfireNight(player));
        } else if (usesOtherRealmCooldown(player)) {
            data.putLong(OTHER_REALM_COOLDOWN_END_KEY, serverGameTime(player) + DAY_LENGTH);
        }
    }

    /**
     * Dimension-aware use gate: current-night use in the Overworld, or an active shared Nether/End cooldown.
     */
    public static boolean hasSpentTonight(ServerPlayer player) {
        CompoundTag data = persistentData(player);
        if (player.level().dimension() == net.minecraft.world.level.Level.OVERWORLD) {
            return data.contains(SPENT_DAY_KEY)
                    && data.getLong(SPENT_DAY_KEY) == currentCampfireNight(player);
        }
        if (usesOtherRealmCooldown(player)) {
            return data.contains(OTHER_REALM_COOLDOWN_END_KEY)
                    && data.getLong(OTHER_REALM_COOLDOWN_END_KEY) > serverGameTime(player);
        }
        return false;
    }

    /** True when this player has an unused Overworld campfire vote for the current night. */
    public static boolean hasActiveCampfireSleepVote(ServerPlayer player) {
        if (player.level().dimension() != net.minecraft.world.level.Level.OVERWORLD || !hasSpentTonight(player)) {
            return false;
        }
        CompoundTag data = persistentData(player);
        long currentNight = currentCampfireNight(player);
        return !data.contains(CONSUMED_VOTE_DAY_KEY)
                || data.getLong(CONSUMED_VOTE_DAY_KEY) != currentNight;
    }

    /** Marks the current campfire vote consumed after vanilla has completed its sleep cycle. */
    public static void consumeCampfireSleepVote(ServerPlayer player) {
        if (player.level().dimension() == net.minecraft.world.level.Level.OVERWORLD) {
            persistentData(player).putLong(CONSUMED_VOTE_DAY_KEY, currentCampfireNight(player));
        }
    }

    private static boolean usesOtherRealmCooldown(ServerPlayer player) {
        return player.level().dimension() == net.minecraft.world.level.Level.NETHER
                || player.level().dimension() == net.minecraft.world.level.Level.END;
    }

    private static long serverGameTime(ServerPlayer player) {
        return player.getServer() != null
                ? player.getServer().overworld().getGameTime()
                : player.level().getGameTime();
    }

    private static long currentCampfireNight(ServerPlayer player) {
        long dayTime = player.level().getDayTime();
        long day = Math.floorDiv(dayTime, DAY_LENGTH);
        long timeOfDay = Math.floorMod(dayTime, DAY_LENGTH);
        // After a campfire skips the night to the following morning, keep that morning attached to the
        // night that just ended. The marker only changes when the next night's opening time is reached.
        return timeOfDay < NIGHT_START ? day - 1L : day;
    }

    private static CompoundTag persistentData(Player player) {
        CompoundTag root = player.getPersistentData();
        CompoundTag data = root.getCompound(Player.PERSISTED_NBT_TAG);
        root.put(Player.PERSISTED_NBT_TAG, data);
        return data;
    }

    /** Opens the enchant sub-screen tied to the same campfire, closing this hub in the process. */
    private void openEnchantMenu(ServerPlayer player) {
        BlockPos pos = this.campfirePos;
        ContainerLevelAccess menuAccess = this.access;
        net.minecraftforge.network.NetworkHooks.openScreen(player, new net.minecraft.world.SimpleMenuProvider(
                (containerId, inventory, ignored) -> new CampfireEnchantMenu(containerId, inventory, menuAccess, pos),
                net.minecraft.network.chat.Component.translatable("container.limen.campfire_enchant")),
                buffer -> buffer.writeBlockPos(pos));
    }

    /** Opens the brew sub-screen tied to the same campfire, closing this hub in the process. */
    private void openBrewMenu(ServerPlayer player) {
        BlockPos pos = this.campfirePos;
        ContainerLevelAccess menuAccess = this.access;
        net.minecraftforge.network.NetworkHooks.openScreen(player, new net.minecraft.world.SimpleMenuProvider(
                (containerId, inventory, ignored) -> new CampfireBrewMenu(containerId, inventory, menuAccess, pos),
                net.minecraft.network.chat.Component.translatable("container.limen.campfire_brew")),
                buffer -> buffer.writeBlockPos(pos));
    }

    /** Opens the mend sub-screen tied to the same campfire, closing this hub in the process. */
    private void openMendMenu(ServerPlayer player) {
        BlockPos pos = this.campfirePos;
        ContainerLevelAccess menuAccess = this.access;
        net.minecraftforge.network.NetworkHooks.openScreen(player, new net.minecraft.world.SimpleMenuProvider(
                (containerId, inventory, ignored) -> new CampfireMendMenu(containerId, inventory, menuAccess, pos),
                net.minecraft.network.chat.Component.translatable("container.limen.campfire_mend")),
                buffer -> buffer.writeBlockPos(pos));
    }

    /**
     * Reopens the options hub for this campfire, recomputing the enchant/brew advancement gates. Used by the
     * sub-screens' Back button so the player can bail out of a craft and pick a different option.
     */
    public static void openHub(ServerPlayer player, ContainerLevelAccess access, BlockPos pos) {
        boolean enchantUnlocked = CampfireEnchantMenu.hasEnchanterAdvancement(player);
        boolean brewUnlocked = CampfireBrewMenu.hasBreweryAdvancement(player);
        net.minecraft.network.chat.Component title = access.evaluate((level, ignored) ->
                level.getBlockState(pos).is(net.minecraft.world.level.block.Blocks.SOUL_CAMPFIRE)
                        ? net.minecraft.network.chat.Component.translatable("container.limen.soul_campfire")
                        : net.minecraft.network.chat.Component.translatable("container.limen.campfire"),
                net.minecraft.network.chat.Component.translatable("container.limen.campfire"));
        net.minecraftforge.network.NetworkHooks.openScreen(player, new net.minecraft.world.SimpleMenuProvider(
                (containerId, inventory, ignored) -> new CampfireHubMenu(containerId, inventory, access, pos,
                        enchantUnlocked, brewUnlocked),
                title), buffer -> {
                    buffer.writeBlockPos(pos);
                    buffer.writeBoolean(enchantUnlocked);
                    buffer.writeBoolean(brewUnlocked);
                });
    }

    @Override
    public boolean stillValid(Player player) {
        return this.access.evaluate((level, pos) -> CampfireBlock.isLitCampfire(level.getBlockState(pos))
                && player.distanceToSqr(pos.getX() + 0.5D, pos.getY() + 0.5D, pos.getZ() + 0.5D) <= 64.0D, true);
    }

    @Override
    public ItemStack quickMoveStack(Player player, int index) {
        return ItemStack.EMPTY;
    }

    @Override
    public void clicked(int slotId, int button, ClickType clickType, Player player) {
        if (!CampfireScene.blocksHotbarMarshmallowClick(this, player, slotId, button, clickType)) {
            super.clicked(slotId, button, clickType, player);
        }
    }
}
