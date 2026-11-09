package com.toin.piratesableseas.anchor;

import net.minecraft.world.phys.AABB;

/** Anchor sizes and their exclusive ship block-count limits. */
public enum AnchorSize {
    SMALL(600, 14.0),
    MEDIUM(2500, 29.5),
    LARGE(6000, 66.0);

    private final int shipBlockLimit;
    private final double eyeHeightPixels;

    AnchorSize(int shipBlockLimit, double eyeHeightPixels) {
        this.shipBlockLimit = shipBlockLimit;
        this.eyeHeightPixels = eyeHeightPixels;
    }

    public int shipBlockLimit() {
        return shipBlockLimit;
    }

    public boolean canHoldShip(int blockCount) {
        return blockCount >= 0 && blockCount < shipBlockLimit;
    }

    public double eyeHeight() { return eyeHeightPixels / 16.0; }

    /** Conservative local bounds for placement and clearance. */
    public AABB modelBounds() {
        return switch (this) {
            case SMALL -> new AABB(0.0625, 0.0625, 0.0625, 0.9375, 0.875, 0.9375);
            case MEDIUM -> new AABB(-0.25, 0.125, 0.375, 1.25, 1.875, 0.625);
            case LARGE -> new AABB(-1.15, 0.275, -0.2, 2.15, 4.125, 1.2);
        };
    }
}
