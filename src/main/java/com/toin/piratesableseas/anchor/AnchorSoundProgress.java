package com.toin.piratesableseas.anchor;

/** Counts full blocks reeled across ticks, retaining fractional travel through pauses. */
public final class AnchorSoundProgress {
    private double remainder;

    public int reel(double previousLength, double currentLength) {
        remainder += Math.max(0.0, previousLength - currentLength);
        int clicks = (int) Math.floor(remainder + 1.0e-9);
        remainder = Math.max(0.0, remainder - clicks);
        return clicks;
    }

    public void reset() { remainder = 0.0; }
}
