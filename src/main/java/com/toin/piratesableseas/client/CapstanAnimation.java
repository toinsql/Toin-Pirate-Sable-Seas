package com.toin.piratesableseas.client;

import com.toin.piratesableseas.network.CapstanControlPayload;
import net.minecraft.client.Minecraft;
import net.minecraft.util.Mth;

/** Tick-based animation state, interpolated independently of the frame rate. */
public final class CapstanAnimation {
    public static final float LEG_ANIMATION_SPEED = 0.5F;
    /** Horizontal camera offset in degrees while pushing the capstan. */
    public static final float CAMERA_YAW_OFFSET_DEGREES = -25.0F;
    public static float bodyYaw, previousBodyYaw, grip, previousGrip, gait, previousGait, phase, previousPhase;
    private static boolean active;
    private static double lastX, lastZ;

    private CapstanAnimation() {}

    public static void tick(Minecraft mc) {
        previousBodyYaw = bodyYaw;
        previousGrip = grip;
        previousGait = gait;
        previousPhase = phase;
        if (mc.player == null || !CapstanControlPayload.clientActive) {
            active = false;
            grip = gait = 0;
            return;
        }
        if (!active) {
            bodyYaw = previousBodyYaw = mc.player.yBodyRot;
            lastX = mc.player.getX();
            lastZ = mc.player.getZ();
            active = true;
        }
        bodyYaw = Mth.rotLerp(0.35F, bodyYaw, CapstanControlPayload.clientBodyYaw);
        if (!CapstanControlPayload.clientApproaching && mc.screen == null && mc.options.keyUp.isDown()) {
            mc.player.setYRot(Mth.rotLerp(0.35F, mc.player.getYRot(), bodyYaw + CAMERA_YAW_OFFSET_DEGREES));
            mc.player.setXRot(Mth.lerp(0.25F, mc.player.getXRot(), 10.0F));
        }
        mc.player.yBodyRotO = previousBodyYaw;
        mc.player.yBodyRot = bodyYaw;
        double distance = Math.hypot(mc.player.getX() - lastX, mc.player.getZ() - lastZ);
        lastX = mc.player.getX();
        lastZ = mc.player.getZ();
        boolean walking = CapstanControlPayload.clientApproaching || (mc.screen == null && mc.options.keyUp.isDown() && distance > 0.001);
        gait = Mth.lerp(0.35F, gait, walking ? 1 : 0);
        grip = Mth.lerp(0.3F, grip, CapstanControlPayload.clientApproaching ? 0 : 1);
        phase += Math.min(0.7F, (float) distance * 5.0F) * gait * LEG_ANIMATION_SPEED;
    }
}
