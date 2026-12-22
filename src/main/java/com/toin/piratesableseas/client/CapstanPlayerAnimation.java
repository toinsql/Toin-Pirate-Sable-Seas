package com.toin.piratesableseas.client;

import com.toin.piratesableseas.network.CapstanControlPayload;
import dev.kosmx.playerAnim.api.TransformType;
import dev.kosmx.playerAnim.api.layered.IAnimation;
import dev.kosmx.playerAnim.core.util.Vec3f;
import dev.kosmx.playerAnim.minecraftApi.PlayerAnimationAccess;
import net.minecraft.client.Minecraft;
import net.minecraft.util.Mth;

/** Player Animator layer for holding and pushing the capstan handle. */
public final class CapstanPlayerAnimation implements IAnimation {
    public static void register() {
        PlayerAnimationAccess.REGISTER_ANIMATION_EVENT.register((player, stack) -> {
            stack.addAnimLayer(1000, new CapstanPlayerAnimation(player));
        });
    }
    private final net.minecraft.client.player.AbstractClientPlayer player;
    private CapstanPlayerAnimation(net.minecraft.client.player.AbstractClientPlayer player) { this.player = player; }
    private boolean atWheel() {
        var control=com.toin.piratesableseas.navigation.WheelControl.client;
        return player==Minecraft.getInstance().player && control!=null && control.command()==0;
    }
    @Override public boolean isActive() {
        if(atWheel()) return true;
        if (player == Minecraft.getInstance().player) return CapstanControlPayload.clientActive && !CapstanControlPayload.clientApproaching;
        var state = com.toin.piratesableseas.network.CapstanAnimationPayload.get(player);
        return state != null;
    }
    @Override public void setupAnim(float delta) {}
    @Override public Vec3f get3DTransform(String part, TransformType type, float delta, Vec3f original) {
        if(atWheel()) {
            if(type!=TransformType.ROTATION) return original;
            return switch(part) {
                case "leftArm","left_arm" -> new Vec3f(-1.34F,.17F,-.09F);
                case "rightArm","right_arm" -> new Vec3f(-1.34F,-.17F,.09F);
                default -> original;
            };
        }
        float grip = Mth.lerp(delta, CapstanAnimation.previousGrip, CapstanAnimation.grip);
        float gait = Mth.lerp(delta, CapstanAnimation.previousGait, CapstanAnimation.gait);
        float phase = Mth.lerp(delta, CapstanAnimation.previousPhase, CapstanAnimation.phase);
        boolean remoteApproaching = false;
        boolean remote = player != Minecraft.getInstance().player;
        if (remote) {
            var state = com.toin.piratesableseas.network.CapstanAnimationPayload.get(player);
            remoteApproaching = state != null && state.approaching();
            grip = 1.0F;
            gait = state != null && (state.approaching() || state.pushing()) ? 1.0F : 0.0F;
            phase = (player.tickCount + delta) * 0.45F * CapstanAnimation.LEG_ANIMATION_SPEED;
        }
        if (type == TransformType.POSITION) {
            if (remoteApproaching) return original;
            Vec3f positionTarget = switch (part) {
                case "torso", "head", "leftArm", "left_arm", "rightArm", "right_arm" -> new Vec3f(0.0F, 0.0F, -2.00F);
                default -> original;
            };
            return switch (part) {
                case "torso", "head", "leftArm", "left_arm", "rightArm", "right_arm" -> original.add(positionTarget.scale(grip));
                default -> original;
            };
        }
        if (type != TransformType.ROTATION) return original;
        float stride = (float) Math.sin(phase) * 0.45F * gait;
        Vec3f target = switch (part) {
            case "body" -> remoteApproaching ? original : new Vec3f(0.0F, 0.300F, 0.0F);
            case "torso" -> new Vec3f(0.18F + gait * 0.1F, 0, 0);
            case "leftArm", "left_arm" -> new Vec3f(-1.00F, 0.12F, -0.06F);
            case "rightArm", "right_arm" -> new Vec3f(-1.00F, -0.12F, 0.06F);
            case "leftLeg", "left_leg" -> new Vec3f(stride, 0, 0);
            case "rightLeg", "right_leg" -> new Vec3f(-stride, 0, 0);
            default -> original;
        };
        if (remoteApproaching && (part.equals("torso") || part.contains("Arm") || part.contains("arm"))) return original;
        return original.scale(1 - grip).add(target.scale(grip));
    }
}
