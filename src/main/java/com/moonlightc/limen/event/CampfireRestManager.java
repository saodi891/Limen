package com.moonlightc.limen.event;

import com.moonlightc.limen.inventory.CampfireHubMenu;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.stats.Stats;
import net.minecraft.util.Mth;
import net.minecraft.world.level.GameRules;
import net.minecraft.world.level.Level;

/**
 * Supplies campfire-use votes to the vanilla sleep decision. The vanilla ServerLevel remains responsible for
 * advancing time, waking bed sleepers, and applying the normal weather-cycle behavior.
 */
public final class CampfireRestManager {
    private CampfireRestManager() {
    }

    /** Reports campfire-use progress after a player rests or completes a campfire enhancement. */
    public static void onCampfireUsed(ServerPlayer player) {
        if (!(player.level() instanceof ServerLevel level) || level.dimension() != Level.OVERWORLD) {
            return;
        }

        int used = 0;
        int active = 0;
        for (ServerPlayer candidate : level.players()) {
            if (candidate.isSpectator()) {
                continue;
            }
            active++;
            if (CampfireHubMenu.hasSpentTonight(candidate)) {
                used++;
            }
        }
        if (used < active) {
            Component message = Component.translatable("message.limen.campfire_resting", used, active);
            for (ServerPlayer candidate : level.players()) {
                candidate.displayClientMessage(message, true);
            }
        }
    }

    /**
     * Used by the ServerLevel sleep-status mixin as the campfire-vote equivalent of vanilla's bed threshold.
     * A successful result only opens the native sleep-completion branch; it never edits world time itself.
     */
    public static boolean shouldSkipWithCampfireVotes(ServerLevel level, int sleepingPercentage) {
        if (level.dimension() != Level.OVERWORLD) {
            return false;
        }

        long timeOfDay = Math.floorMod(level.getDayTime(), 24000L);
        if (timeOfDay < CampfireRoastEvents.NIGHT_START || timeOfDay > CampfireRoastEvents.NIGHT_END) {
            return false;
        }

        int active = 0;
        int campfireVotes = 0;
        int bedEligible = 0;
        int bedSleepers = 0;
        for (ServerPlayer player : level.players()) {
            if (player.isSpectator()) {
                continue;
            }
            active++;
            boolean campfireVote = !player.isSleeping() && CampfireHubMenu.hasActiveCampfireSleepVote(player);
            if (campfireVote) {
                campfireVotes++;
                continue;
            }
            bedEligible++;
            if (player.isSleeping()) {
                bedSleepers++;
            }
        }
        if (active == 0 || campfireVotes == 0) {
            return false;
        }

        boolean everyoneUsedCampfire = campfireVotes == active;
        boolean enoughBedSleepers = bedEligible > 0
                && bedSleepers >= Math.max(1, Mth.ceil(bedEligible * sleepingPercentage / 100.0F));
        return everyoneUsedCampfire || enoughBedSleepers;
    }

    /** Called only from vanilla's wake-up path, after its sleep vote has actually succeeded. */
    public static void consumeCampfireSleepVotes(ServerLevel level) {
        if (level.dimension() != Level.OVERWORLD) {
            return;
        }
        for (ServerPlayer player : level.players()) {
            if (!player.isSpectator() && CampfireHubMenu.hasActiveCampfireSleepVote(player)) {
                CampfireHubMenu.consumeCampfireSleepVote(player);
                player.resetStat(Stats.CUSTOM.get(Stats.TIME_SINCE_REST));
            }
        }
    }
}
