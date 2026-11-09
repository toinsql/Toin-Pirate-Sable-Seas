package com.toin.piratesableseas.client;

import com.toin.piratesableseas.anchor.AnchorBlockEntity;
import com.toin.piratesableseas.compat.aeronautics.SableSubLevelHandler;
import com.toin.piratesableseas.registry.ModSounds;
import java.util.Map;
import java.util.WeakHashMap;
import java.lang.ref.WeakReference;
import net.minecraft.client.Minecraft;
import net.minecraft.client.resources.sounds.AbstractTickableSoundInstance;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.Mth;
import net.minecraft.util.RandomSource;
import net.minecraft.world.phys.Vec3;

/** Each client follows synchronized rope travel, including anchors operated by other players. */
public final class AnchorSounds {
    private static final Map<AnchorBlockEntity, WeakReference<MovementSound>> MOVING = new WeakHashMap<>();

    private AnchorSounds() {}

    public static void tick(AnchorBlockEntity anchor, double travel) {
        WeakReference<MovementSound> reference = MOVING.get(anchor);
        MovementSound sound = reference == null ? null : reference.get();
        boolean raising = anchor.getAnchorState() == AnchorBlockEntity.State.RAISING;
        if (sound != null && sound.raising != raising) {
            sound.setTravel(0.0, false);
        }
        if (sound != null && sound.isStopped()) {
            MOVING.remove(anchor);
            sound = null;
        }
        boolean movingState = anchor.getAnchorState() == AnchorBlockEntity.State.LOWERING
                || (anchor.getAnchorState() == AnchorBlockEntity.State.RAISING && anchor.getReelDelta() < -0.0001);
        if (movingState && travel > 0.0001 && sound == null) {
            sound = new MovementSound(anchor, raising);
            MOVING.put(anchor, new WeakReference<>(sound));
            Minecraft.getInstance().getSoundManager().play(sound);
        }
        if (sound != null) sound.setTravel(movingState ? travel : 0.0, movingState);
    }

    private static final class MovementSound extends AbstractTickableSoundInstance {
        private final AnchorBlockEntity anchor;
        private final boolean raising;
        private double speed;
        private boolean movingState = true;
        private int idleTicks;

        MovementSound(AnchorBlockEntity anchor, boolean raising) {
            super(raising ? ModSounds.ANCORA_SUBINDO.get() : ModSounds.DROP_ANCORA.get(), SoundSource.BLOCKS, RandomSource.create());
            this.anchor = anchor;
            this.raising = raising;
            looping = true;
            delay = 0;
            volume = 1.0F;
            pitch = 1.0F;
            updatePosition();
        }

        void setTravel(double travel, boolean movingState) {
            speed = travel * 20.0; // Actual synchronized rope travel in blocks per second.
            this.movingState = movingState;
            if (!movingState) {
                stop();
                Minecraft.getInstance().getSoundManager().stop(this);
            }
        }

        private void updatePosition() {
            Vec3 local = Vec3.atBottomCenterOf(anchor.getBlockPos());
            var world = SableSubLevelHandler.localToWorld(anchor.getLevel(), local);
            x = world == null ? local.x : world.x;
            y = world == null ? local.y : world.y;
            z = world == null ? local.z : world.z;
        }

        @Override public void tick() {
            if (anchor.isRemoved() || anchor.getLevel() != Minecraft.getInstance().level || !anchor.hasRope() || !movingState) {
                stop();
                return;
            }
            idleTicks = speed < 0.002 ? idleTicks + 1 : 0;
            if (idleTicks >= 4) {
                stop();
                return;
            }
            // Pitch changes playback speed; one block/second corresponds to the recording's normal speed.
            pitch = Mth.lerp(0.3F, pitch, Mth.clamp((float) speed, 0.5F, 2.0F));
            volume = Mth.lerp(0.3F, volume, speed < 0.002 ? 0.0F : 1.0F);
            updatePosition();
        }
    }
}
