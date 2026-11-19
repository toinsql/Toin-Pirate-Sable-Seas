package com.toin.piratesableseas.entity;

import com.toin.piratesableseas.registry.ModEntities;
import com.toin.piratesableseas.registry.ModItems;
import com.toin.piratesableseas.item.WoodenBucketItem;
import com.toin.piratesableseas.flood.BucketPourMath;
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
        return pour(player, event.getHand());
    }

    public static boolean pour(ServerPlayer player, InteractionHand hand) {
        if (player.isSpectator() || !player.isShiftKeyDown()) return false;
        ItemStack held = player.getItemInHand(hand);
        boolean wooden = held.is(ModItems.WOODEN_WATER_BUCKET.get());
        if (!wooden && !held.is(Items.WATER_BUCKET)) return false;
        if (player.getCooldowns().isOnCooldown(held.getItem())) return true;
        ServerLevel level = player.serverLevel();
        ThrownWaterEntity water = new ThrownWaterEntity(ModEntities.THROWN_WATER.get(), level);
        water.setOwner(player);
        var origin = player.getEyePosition().add(player.getLookAngle().scale(0.35)).add(0, -0.25, 0);
        try { origin = dev.ryanhcode.sable.Sable.HELPER.projectOutOfSubLevel(level, origin); } catch (Throwable ignored) {}
        water.setPos(origin.x, origin.y, origin.z);
        water.setFloodVolume(wooden ? WoodenBucketItem.volume(held) : 1);
        var look = player.getLookAngle();
        water.shoot(look.x, look.y, look.z, BucketPourMath.SPEED, 0.5f);
        if (!level.addFreshEntity(water)) return true;
        var motion = water.getDeltaMovement();
        var spray = new com.toin.piratesableseas.network.WaterSprayPayload("", water.getX(), water.getY(), water.getZ(), motion.x, motion.y, motion.z, false);
        for (ServerPlayer nearby : level.players()) if (nearby.distanceToSqr(player) < 128 * 128)
            net.neoforged.neoforge.network.PacketDistributor.sendToPlayer(nearby, spray);
        if (wooden) player.setItemInHand(hand, new ItemStack(ModItems.WOODEN_BUCKET.get()));
        else if (!player.hasInfiniteMaterials()) player.setItemInHand(hand, new ItemStack(Items.BUCKET));
        level.playSound(null, origin.x, origin.y, origin.z, SoundEvents.BUCKET_EMPTY,
                SoundSource.PLAYERS, 0.8f, 0.95f);
        player.getCooldowns().addCooldown(Items.WATER_BUCKET, 10);
        player.getCooldowns().addCooldown(ModItems.WOODEN_BUCKET.get(), 6);
        player.getCooldowns().addCooldown(ModItems.WOODEN_WATER_BUCKET.get(), 6);
        player.swing(hand, true);
        return true;
    }
}
