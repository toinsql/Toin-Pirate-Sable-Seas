package com.toin.piratesableseas.compat.aeronautics;

import com.toin.piratesableseas.anchor.AnchorBlock;
import com.toin.piratesableseas.anchor.CableGuideBlock;
import dev.ryanhcode.sable.physics.impl.rapier.collider.RapierVoxelColliderBakery;
import dev.ryanhcode.sable.physics.impl.rapier.collider.RapierVoxelColliderData;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.block.state.BlockState;

/** Separate memoization from terrain. Geometry, collision callbacks, mass and friction are unchanged. */
public final class HullColliders extends RapierVoxelColliderBakery {
    public HullColliders(BlockGetter level){super(level);}

    /**
     * The cable leaves through the capstan's foot or through the last guide. Once a long rope has left the world, later ones
     * may touch the body they hang from: the cable end then pushed the bow down until she capsized, and a chain that ran out
     * inside its guide jammed there, so that the falling anchor took the ship along. Nothing solid may stand around it.
     */
    @Override
    public RapierVoxelColliderData getPhysicsDataForBlock(BlockState state){
        return state.getBlock() instanceof AnchorBlock || state.getBlock() instanceof CableGuideBlock
                ? RapierVoxelColliderData.EMPTY : super.getPhysicsDataForBlock(state);
    }
}
