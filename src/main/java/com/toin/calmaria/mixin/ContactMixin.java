package com.toin.calmaria.mixin;

import com.llamalad7.mixinextras.injector.wrapoperation.*;
import com.toin.calmaria.Settings;
import com.toin.calmaria.crowd.*;
import dev.ryanhcode.sable.companion.math.BoundingBox3dc;
import dev.ryanhcode.sable.mixinterface.voxel_shape_iteration.FastVoxelShapeIterable;
import dev.ryanhcode.sable.sublevel.entity_collision.SubLevelEntityCollision;
import dev.ryanhcode.sable.util.LevelAccelerator;
import java.util.Iterator;
import net.minecraft.core.BlockPos;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.shapes.VoxelShape;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.*;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/** One check of a creature against a ship goes over the same few blocks again and again. Here each of them is read once. */
@Mixin(value=SubLevelEntityCollision.class,remap=false)
public abstract class ContactMixin {
    @Inject(method="collide",at=@At("HEAD"))
    private static void calmaria$begin(CallbackInfoReturnable<?> cir) { Around.begin(); }
    @WrapOperation(method="*",at=@At(value="INVOKE",target="Ldev/ryanhcode/sable/util/LevelAccelerator;getBlockState(Lnet/minecraft/core/BlockPos;)Lnet/minecraft/world/level/block/state/BlockState;"))
    private static BlockState calmaria$block(LevelAccelerator level,BlockPos at,Operation<BlockState> original) { return Settings.lightTouch()?Around.here().get(level,at):original.call(level,at); }
    @WrapOperation(method="*",at=@At(value="INVOKE",target="Ldev/ryanhcode/sable/mixinterface/voxel_shape_iteration/FastVoxelShapeIterable;sable$allBoxes()Ljava/util/Iterator;"))
    private static Iterator<BoundingBox3dc> calmaria$boxes(FastVoxelShapeIterable shape,Operation<Iterator<BoundingBox3dc>> original) { return Settings.lightTouch()?Shapes.of((VoxelShape)shape,()->original.call(shape)):original.call(shape); }
}
