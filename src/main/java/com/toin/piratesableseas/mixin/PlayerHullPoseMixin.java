package com.toin.piratesableseas.mixin;

import com.toin.piratesableseas.hull.HullInteriorQuery;
import net.minecraft.world.entity.Pose;
import net.minecraft.world.entity.player.Player;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** Rechecks a dry player's crawl pose after vanilla has selected its dimensions. */
@Mixin(Player.class)
public abstract class PlayerHullPoseMixin {
    @Shadow protected abstract boolean canPlayerFitWithinBlocksAndEntitiesWhen(Pose pose);

    @Inject(method = "updatePlayerPose", at = @At("TAIL"))
    private void sableseas$restoreDryPose(CallbackInfo ci) {
        Player player = (Player) (Object) this;
        if (player.getForcedPose() != null || player.getPose() != Pose.SWIMMING
                || !HullInteriorQuery.isDryInterior(player.level(), player.getX(), player.getY() + 0.1, player.getZ())) return;
        player.setSwimming(false);
        Pose desired = player.isShiftKeyDown() ? Pose.CROUCHING : Pose.STANDING;
        if (canPlayerFitWithinBlocksAndEntitiesWhen(desired)) player.setPose(desired);
        else if (canPlayerFitWithinBlocksAndEntitiesWhen(Pose.CROUCHING)) player.setPose(Pose.CROUCHING);
    }
}
