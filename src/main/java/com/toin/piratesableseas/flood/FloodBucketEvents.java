package com.toin.piratesableseas.flood;

import com.toin.piratesableseas.compat.aeronautics.SableSubLevelHandler;
import com.toin.piratesableseas.hull.HullInteriorQuery;
import com.toin.piratesableseas.item.WoodenBucketItem;
import com.toin.piratesableseas.registry.ModItems;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;

/** Called only by the wooden bucket's own use path, never vanilla BucketItem. */
public final class FloodBucketEvents {
    private FloodBucketEvents() {}

    public static boolean scoop(ServerPlayer player, InteractionHand hand, BlockHitResult clicked) {
        if (player.isSpectator() || !player.getItemInHand(hand).is(ModItems.WOODEN_BUCKET.get())
                || player.getCooldowns().isOnCooldown(ModItems.WOODEN_BUCKET.get())) return false;
        ServerLevel level = player.serverLevel();
        Vec3 eye = world(level, player.getEyePosition());
        Vec3 feet = world(level, player.position().add(0, 0.1, 0));
        BlockHitResult hit = clicked != null ? clicked : level.clip(new ClipContext(eye,
                eye.add(player.getViewVector(1).scale(4.5)), ClipContext.Block.OUTLINE, ClipContext.Fluid.NONE, player));
        float removed = 0;
        if (hit.getType() == HitResult.Type.BLOCK) {
            String id = null;
            try {
                var ship = dev.ryanhcode.sable.Sable.HELPER.getContaining(level, hit.getBlockPos());
                if (ship != null) id = ship.getUniqueId().toString();
            } catch (Throwable ignored) {}
            // Sable's block hit and face are already in plot coordinates.
            removed = collect(level, id, hit.getBlockPos().relative(hit.getDirection()));
        }
        if (removed <= 0) {
            Object ship = null;
            String id = null;
            try {
                var tracking = dev.ryanhcode.sable.Sable.HELPER.getTrackingOrVehicleSubLevel(player);
                if (tracking != null) { ship = tracking; id = tracking.getUniqueId().toString(); }
            } catch (Throwable ignored) {}
            if (ship == null) {
                var found = HullInteriorQuery.findFloodShip(level, feet.x, feet.y, feet.z);
                if (found != null) { ship = found.sublevel(); id = found.shipId(); }
            }
            if (ship != null) {
                var local = SableSubLevelHandler.worldToLocal(ship, feet.x, feet.y, feet.z);
                if (local != null && local.isFinite()) removed = collect(level, id, BlockPos.containing(local.x, local.y, local.z));
            } else removed = collect(level, null, BlockPos.containing(feet));
        }
        if (removed <= 0) {
            player.displayClientMessage(Component.translatable("message.sableseas.no_flood_water"), true);
            return false;
        }
        // Even creative players see the filled container; partial scoops retain their exact volume.
        player.setItemInHand(hand, WoodenBucketItem.filled(removed));
        player.getCooldowns().addCooldown(ModItems.WOODEN_BUCKET.get(), 4);
        player.getCooldowns().addCooldown(ModItems.WOODEN_WATER_BUCKET.get(), 4);
        level.playSound(null, feet.x, feet.y, feet.z, SoundEvents.BUCKET_FILL, SoundSource.PLAYERS, 1, 1);
        player.swing(hand, true);
        return true;
    }

    private static float collect(ServerLevel level, String id, BlockPos cell) {
        float removed = id == null ? 0 : ShipFloodManager.scoopVolume(level, id, cell.getX(), cell.getY(), cell.getZ());
        return removed > 0 ? removed : SurfaceFloodData.scoopVolume(level, cell);
    }
    private static Vec3 world(ServerLevel level, Vec3 position) {
        try { return dev.ryanhcode.sable.Sable.HELPER.projectOutOfSubLevel(level, position); }
        catch (Throwable ignored) { return position; }
    }
}
