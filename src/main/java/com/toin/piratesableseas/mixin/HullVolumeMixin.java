package com.toin.piratesableseas.mixin;

import com.toin.piratesableseas.compat.aeronautics.HullColliders;
import org.spongepowered.asm.mixin.*;
import org.spongepowered.asm.mixin.injection.*;

@Pseudo
@Mixin(targets="dev.ryanhcode.sable.physics.impl.rapier.collider.RapierVoxelColliderBakery",remap=false)
public abstract class HullVolumeMixin {
    @ModifyArg(method="buildPhysicsDataForBlock",at=@At(value="INVOKE",
            target="Ldev/ryanhcode/sable/physics/impl/rapier/Rapier3D;createVoxelColliderEntry(DDDZLdev/ryanhcode/sable/api/physics/callback/BlockSubLevelCollisionCallback;)Ldev/ryanhcode/sable/physics/impl/rapier/collider/RapierVoxelColliderData;"),index=1,require=1)
    private double sableseas$displacedVolume(double nativeVolume){
        return (Object)this instanceof HullColliders ? 0 : nativeVolume;
    }
}
