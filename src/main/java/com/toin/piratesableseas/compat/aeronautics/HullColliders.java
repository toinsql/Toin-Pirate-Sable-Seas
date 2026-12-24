package com.toin.piratesableseas.compat.aeronautics;

import com.toin.piratesableseas.anchor.AnchorBlock;
import dev.ryanhcode.sable.physics.impl.rapier.collider.RapierVoxelColliderBakery;
import dev.ryanhcode.sable.physics.impl.rapier.collider.RapierVoxelColliderData;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.block.state.BlockState;

/** Separate memoization from terrain. Geometry, collision callbacks, mass and friction are unchanged. */
public final class HullColliders extends RapierVoxelColliderBakery {
    public HullColliders(BlockGetter level){super(level);}

    /**
     * The cable leaves through the capstan's foot. Sable only ignores the contact between a rope and the body it hangs from
     * when the rope was the younger of the two in memory, and otherwise the cable end pushes the bow down until she capsizes.
     */
    @Override
    public RapierVoxelColliderData getPhysicsDataForBlock(BlockState state){
        return state.getBlock() instanceof AnchorBlock ? RapierVoxelColliderData.EMPTY : super.getPhysicsDataForBlock(state);
    }
}
