package com.moonlightc.limen.mixin;

import com.moonlightc.limen.event.CampfireRestManager;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.players.SleepStatus;
import net.minecraft.server.level.ServerPlayer;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.Redirect;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

import java.util.List;

/**
 * Lets eligible campfire votes satisfy the vanilla sleep decision while keeping vanilla's time/weather/wakeup
 * completion path intact.
 */
@Mixin(ServerLevel.class)
public abstract class CampfireSleepMixin {
    @Redirect(
            method = "tick(Ljava/util/function/BooleanSupplier;)V",
            at = @At(
                    value = "INVOKE",
                    target = "Lnet/minecraft/server/players/SleepStatus;areEnoughSleeping(I)Z"))
    private boolean limen$includeCampfireVotesInSleepThreshold(SleepStatus sleepStatus, int sleepingPercentage) {
        boolean enoughBedSleepers = sleepStatus.areEnoughSleeping(sleepingPercentage);
        return enoughBedSleepers
                || CampfireRestManager.shouldSkipWithCampfireVotes(
                        (ServerLevel) (Object) this, sleepingPercentage);
    }

    @Redirect(
            method = "tick(Ljava/util/function/BooleanSupplier;)V",
            at = @At(
                    value = "INVOKE",
                    target = "Lnet/minecraft/server/players/SleepStatus;areEnoughDeepSleeping(ILjava/util/List;)Z"))
    private boolean limen$includeCampfireVotesInDeepSleepThreshold(
            SleepStatus sleepStatus, int sleepingPercentage, List<ServerPlayer> players) {
        boolean enoughBedSleepers = sleepStatus.areEnoughDeepSleeping(sleepingPercentage, players);
        return enoughBedSleepers
                || CampfireRestManager.shouldSkipWithCampfireVotes(
                        (ServerLevel) (Object) this, sleepingPercentage);
    }

    @Inject(method = "wakeUpAllPlayers()V", at = @At("HEAD"))
    private void limen$consumeCampfireVotesAfterSleepCompletes(CallbackInfo callbackInfo) {
        CampfireRestManager.consumeCampfireSleepVotes((ServerLevel) (Object) this);
    }
}
