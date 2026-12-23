package com.toin.piratesableseas.mixin;

import com.toin.piratesableseas.compat.aeronautics.HullColliders;
import com.toin.piratesableseas.SableSeasConfig;
import dev.ryanhcode.sable.api.sublevel.SubLevelContainer;
import dev.ryanhcode.sable.physics.impl.rapier.RapierPhysicsPipeline;
import dev.ryanhcode.sable.physics.impl.rapier.collider.RapierVoxelColliderBakery;
import net.minecraft.core.SectionPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.chunk.LevelChunkSection;
import org.spongepowered.asm.mixin.*;
import org.spongepowered.asm.mixin.injection.*;

@Pseudo
@Mixin(targets="dev.ryanhcode.sable.physics.impl.rapier.RapierPhysicsPipeline",remap=false)
public abstract class HullPipelineMixin {
    @Shadow @Final private ServerLevel level;
    @Shadow @Final private RapierVoxelColliderBakery colliderBakery;
    @Unique private HullColliders sableseas$hulls;
    @Unique private static final String SABLESEAS_BAKERY="Ldev/ryanhcode/sable/physics/impl/rapier/RapierPhysicsPipeline;colliderBakery:Ldev/ryanhcode/sable/physics/impl/rapier/collider/RapierVoxelColliderBakery;";
    @Unique private RapierVoxelColliderBakery sableseas$select(int x,int z){
        if(!SableSeasConfig.displacement.get() || SubLevelContainer.getContainer(level).getPlot(x,z)==null)
            return colliderBakery;
        if(sableseas$hulls==null)sableseas$hulls=new HullColliders(level);
        return sableseas$hulls;
    }
    @Redirect(method="handleChunkSectionAddition",at=@At(value="FIELD",target=SABLESEAS_BAKERY),require=1)
    private RapierVoxelColliderBakery sableseas$section(RapierPhysicsPipeline pipe,LevelChunkSection section,int x,int y,int z,boolean attach){
        return sableseas$select(x,z);
    }
    @Redirect(method="handleBlockChange",at=@At(value="FIELD",target=SABLESEAS_BAKERY),require=2)
    private RapierVoxelColliderBakery sableseas$edit(RapierPhysicsPipeline pipe,SectionPos pos,LevelChunkSection section,
            int x,int y,int z,BlockState oldState,BlockState newState){
        return sableseas$select(pos.x(),pos.z());
    }
}
