package com.toin.piratesableseas.client;

import com.toin.piratesableseas.surf.*;
import net.minecraft.client.Minecraft;
import net.minecraft.client.resources.sounds.SimpleSoundInstance;
import net.minecraft.client.resources.sounds.SoundInstance;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.RandomSource;

/** Every wave is heard where and when it falls, and again when it runs up the sand. */
final class SurfSounds {
    private static final double HEARD = 52, WASH_HEARD = 22, APART = 15;
    private static final int VOICES = 3;
    private static final RandomSource random = RandomSource.create();
    /** Where each wave in sight was already heard: wave number, count, then x and z. */
    private static final long[] wave = new long[SurfTrain.SLOTS];
    private static final int[] falls = new int[SurfTrain.SLOTS], washes = new int[SurfTrain.SLOTS];
    private static final double[] atX = new double[SurfTrain.SLOTS * VOICES], atZ = new double[atX.length];

    private SurfSounds() {}

    static void tick(Minecraft mc) {
        var mesh = SurfRenderer.MESHER;
        if (SurfWorld.level() == null || mesh.frames == 0 || mc.isPaused() || SurfConfig.volume() <= 0) return;
        var train = SurfRenderer.TRAIN;
        for (int slot = 0; slot < SurfTrain.SLOTS; slot++) {
            long number = train.newest - slot;
            int memory = (int) Math.floorMod(number, SurfTrain.SLOTS);
            if (wave[memory] != number) {
                wave[memory] = number;
                falls[memory] = washes[memory] = 0;
            }
            if (train.age[slot] > 1.2) break;
            int fall = -1, wash = -1;
            double nearFall = HEARD * HEARD, nearWash = WASH_HEARD * WASH_HEARD;
            for (int f = 0; f < mesh.frames; f++) {
                if (mesh.frameSlot[f] != slot || mesh.frameHeight[f] < 0.3f) continue;
                double x = mesh.frameX[f], z = mesh.frameZ[f], d = x * x + z * z;
                float pose = mesh.framePose[f];
                if (d < nearFall && pose > 2.6f && pose < 3.8f && falls[memory] < VOICES && !heard(memory, x, z)) {
                    nearFall = d;
                    fall = f;
                }
                if (d < nearWash && train.age[slot] > 0 && washes[memory] == 0) {
                    nearWash = d;
                    wash = f;
                }
            }
            if (fall >= 0) {
                int voice = memory * VOICES + falls[memory]++;
                atX[voice] = SurfRenderer.eyeX + mesh.frameX[fall];
                atZ[voice] = SurfRenderer.eyeZ + mesh.frameZ[fall];
                double height = mesh.frameHeight[fall];
                play(mc, SurfModule.BREAK.get(), fall, Math.min(1, 0.30 + 0.38 * height) * fade(nearFall, HEARD), 1.18 - 0.16 * Math.min(height, 2.4));
            }
            if (wash >= 0) {
                washes[memory] = 1;
                play(mc, SurfModule.WASH.get(), wash, 0.55 * fade(nearWash, WASH_HEARD), 1);
            }
        }
    }

    private static boolean heard(int memory, double x, double z) {
        for (int i = 0; i < falls[memory]; i++) {
            double dx = SurfRenderer.eyeX + x - atX[memory * VOICES + i], dz = SurfRenderer.eyeZ + z - atZ[memory * VOICES + i];
            if (dx * dx + dz * dz < APART * APART) return true;
        }
        return false;
    }

    private static double fade(double squared, double reach) {
        double left = 1 - Math.sqrt(squared) / reach;
        return left * left;
    }

    private static void play(Minecraft mc, SoundEvent sound, int frame, double gain, double pitch) {
        gain *= SurfConfig.volume();
        if (gain < 0.02) return;
        var mesh = SurfRenderer.MESHER;
        mc.getSoundManager().play(new SimpleSoundInstance(sound.getLocation(), SoundSource.AMBIENT, (float) gain,
                (float) (pitch * (0.94 + 0.12 * random.nextDouble())), random, false, 0, SoundInstance.Attenuation.NONE,
                SurfRenderer.eyeX + mesh.frameX[frame], SurfWorld.sea(), SurfRenderer.eyeZ + mesh.frameZ[frame], false));
    }
}
