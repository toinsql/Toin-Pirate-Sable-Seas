package com.toin.piratesableseas.mixin;

import com.toin.piratesableseas.ocean.GerstnerOcean;
import net.minecraft.core.BlockPos;
import net.minecraft.stats.Stats;
import net.minecraft.tags.FluidTags;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResultHolder;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.entity.vehicle.Boat;
import net.minecraft.world.entity.vehicle.ChestBoat;
import net.minecraft.world.item.BoatItem;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.gameevent.GameEvent;
import net.minecraft.world.phys.Vec3;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/**
 * Mixin for BoatItem to allow players to right-click directly on dynamic 3D ocean waves
 * to place/spawn boats, rather than only hitting flat sea-level water blocks.
 */
@Mixin(BoatItem.class)
public abstract class BoatItemWaveMixin extends Item {

    @Shadow private Boat.Type type;
    @Shadow private boolean hasChest;

    @Unique private static final double EQUILIBRIUM_DRAFT = -0.08;

    public BoatItemWaveMixin(Properties properties) {
        super(properties);
    }

    @Inject(method = "use", at = @At("HEAD"), cancellable = true)
    private void injectWaveBoatSpawnOnWaves(Level level, Player player, InteractionHand hand, CallbackInfoReturnable<InteractionResultHolder<ItemStack>> cir) {
        if (level == null || level.dimension() != Level.OVERWORLD) {
            return;
        }

        ItemStack itemstack = player.getItemInHand(hand);
        Vec3 eyePos = player.getEyePosition();
        Vec3 viewVec = player.getViewVector(1.0F);
        double maxDist = 5.5; // Reach distance

        long worldTime = level.getGameTime();
        float partialTick = level.isClientSide() ? GerstnerOcean.getCurrentPartialTick() : 0.0f;

        // Analytical raymarch against the 3D Gerstner wave surface
        double stepSize = 0.2;
        double hitS = -1.0;
        double prevDiff = eyePos.y - GerstnerOcean.getVisualSurfaceHeight(level, eyePos.x, eyePos.z, worldTime, partialTick);

        for (double s = stepSize; s <= maxDist; s += stepSize) {
            double rx = eyePos.x + viewVec.x * s;
            double ry = eyePos.y + viewVec.y * s;
            double rz = eyePos.z + viewVec.z * s;

            float waveY = GerstnerOcean.getVisualSurfaceHeight(level, rx, rz, worldTime, partialTick);
            double diff = ry - waveY;

            // Crossed from above to below the wave surface
            if (prevDiff > 0.0 && diff <= 0.0) {
                // Binary refinement (4 steps)
                double sMin = s - stepSize;
                double sMax = s;
                for (int i = 0; i < 4; i++) {
                    double sMid = (sMin + sMax) * 0.5;
                    double midX = eyePos.x + viewVec.x * sMid;
                    double midY = eyePos.y + viewVec.y * sMid;
                    double midZ = eyePos.z + viewVec.z * sMid;
                    float midWaveY = GerstnerOcean.getVisualSurfaceHeight(level, midX, midZ, worldTime, partialTick);
                    if (midY > midWaveY) {
                        sMin = sMid;
                    } else {
                        sMax = sMid;
                    }
                }
                hitS = (sMin + sMax) * 0.5;
                break;
            }
            prevDiff = diff;
        }

        if (hitS > 0.0) {
            double spawnX = eyePos.x + viewVec.x * hitS;
            double spawnZ = eyePos.z + viewVec.z * hitS;
            float waveSurfaceY = GerstnerOcean.getVisualSurfaceHeight(level, spawnX, spawnZ, worldTime, partialTick);
            double spawnY = waveSurfaceY - EQUILIBRIUM_DRAFT;

            // Verify water column exists below
            BlockPos checkPos = BlockPos.containing(spawnX, GerstnerOcean.getSeaLevel() - 1.0, spawnZ);
            if (!level.hasChunk(checkPos.getX() >> 4, checkPos.getZ() >> 4) || !level.getFluidState(checkPos).is(FluidTags.WATER)) {
                return; // Not in ocean, let vanilla handle it
            }

            // Create and position boat
            Boat boat = this.hasChest
                    ? new ChestBoat(level, spawnX, spawnY, spawnZ)
                    : new Boat(level, spawnX, spawnY, spawnZ);
            boat.setVariant(this.type);
            boat.setYRot(player.getYRot());

            if (!level.noCollision(boat, boat.getBoundingBox())) {
                cir.setReturnValue(InteractionResultHolder.fail(itemstack));
                return;
            }

            if (!level.isClientSide()) {
                level.addFreshEntity(boat);
                level.gameEvent(player, GameEvent.ENTITY_PLACE, new Vec3(spawnX, spawnY, spawnZ));
                itemstack.consume(1, player);
            }

            player.awardStat(Stats.ITEM_USED.get(this));
            cir.setReturnValue(InteractionResultHolder.sidedSuccess(itemstack, level.isClientSide()));
        }
    }
}
