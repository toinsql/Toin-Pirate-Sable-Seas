package com.toin.piratesableseas.entity;

import com.toin.piratesableseas.registry.ModEntities;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.neoforged.neoforge.event.entity.player.PlayerInteractEvent;

public final class ThrowWaterEvents {
    private ThrowWaterEvents() {}

    public static void onRightClickItem(PlayerInteractEvent.RightClickItem event) {
        if (tryThrow(event)) {
            event.setCancellationResult(InteractionResult.SUCCESS);
            event.setCanceled(true);
        }
    }

    public static void onRightClickBlock(PlayerInteractEvent.RightClickBlock event) {
        if (tryThrow(event)) {
            event.setCancellationResult(InteractionResult.SUCCESS);
            event.setCanceled(true);
        }
    }

    private static boolean tryThrow(PlayerInteractEvent event) {
        if (!(event.getEntity() instanceof ServerPlayer player) || player.isSpectator() || !player.isShiftKeyDown()
                || !player.getItemInHand(event.getHand()).is(Items.WATER_BUCKET)) return false;
        if (player.getCooldowns().isOnCooldown(Items.WATER_BUCKET)) return true;
        ServerLevel level = player.serverLevel();
        ThrownWaterEntity water = new ThrownWaterEntity(ModEntities.THROWN_WATER.get(), level);
        water.setOwner(player);
        water.setPos(player.getX(), player.getEyeY(), player.getZ());
        water.shootFromRotation(player, player.getXRot(), player.getYRot(), 0.0f, 1.2f, 1.0f);
        if (!level.addFreshEntity(water)) return true;
        var motion = water.getDeltaMovement();
        var spray = new com.toin.piratesableseas.network.WaterSprayPayload("", water.getX(), water.getY(), water.getZ(), motion.x, motion.y, motion.z, false);
        for (ServerPlayer nearby : level.players()) if (nearby.distanceToSqr(player) < 128 * 128)
            net.neoforged.neoforge.network.PacketDistributor.sendToPlayer(nearby, spray);
        InteractionHand hand = event.getHand();
        if (!player.hasInfiniteMaterials()) player.setItemInHand(hand, new ItemStack(Items.BUCKET));
        level.playSound(null, player.getX(), player.getY(), player.getZ(), SoundEvents.SPLASH_POTION_THROW,
                SoundSource.PLAYERS, 1.0f, 1.0f);
        player.getCooldowns().addCooldown(Items.WATER_BUCKET, 10);
        player.swing(hand, true);
        return true;
    }
}
