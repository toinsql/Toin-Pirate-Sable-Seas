package com.toin.piratesableseas.compat.aeronautics;

import dev.ryanhcode.sable.physics.impl.rapier.collider.RapierVoxelColliderBakery;
import net.minecraft.world.level.BlockGetter;

/** Separate memoization from terrain. Geometry, collision callbacks, mass and friction are unchanged. */
public final class HullColliders extends RapierVoxelColliderBakery {
    public HullColliders(BlockGetter level){super(level);}
}
