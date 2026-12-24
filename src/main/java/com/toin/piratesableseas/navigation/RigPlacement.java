package com.toin.piratesableseas.navigation;

import java.util.function.Predicate;
import net.createmod.catnip.placement.*;
import net.minecraft.core.*;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.BlockHitResult;
import static net.minecraft.world.level.block.state.properties.BlockStateProperties.HORIZONTAL_FACING;

record RigPlacement(RigBlock block) implements IPlacementHelper {
    Direction.Axis axis(Direction facing) {
        return switch (block.kind) {
            case MAST, MAST_HOOP, MAST_BAND, RUDDER, RATLINES -> Direction.Axis.Y;
            case YARD, BOOM -> facing.getClockWise().getAxis();
            case KEEL, BOWSPRIT, BEAKHEAD -> facing.getAxis();
            case CUTWATER -> Direction.Axis.Y;
            default -> null;
        };
    }
    public Predicate<ItemStack> getItemPredicate() { return stack->stack.is(block.asItem()); }
    public Predicate<BlockState> getStatePredicate() {
        return state->state.is(block) || block.kind.mast() && state.getBlock() instanceof RigBlock base && base.kind.mast();
    }
    public PlacementOffset getOffset(Player player, Level level, BlockState state, BlockPos pos, BlockHitResult hit) {
        var facing=state.getValue(HORIZONTAL_FACING);
        var axis=axis(facing);
        if (axis==null || player==null || player.isShiftKeyDown()) return PlacementOffset.fail();
        if (block.kind==Rig.RUDDER) {
            var along=facing.getAxis();
            var offset=hit.getLocation().subtract(pos.getCenter());
            if (hit.getDirection().getAxis()==along || (hit.getDirection().getAxis().isHorizontal()
                    && Math.abs(offset.get(along))>Math.abs(offset.y))) axis=along;
        }
        for (var d:IPlacementHelper.orderedByDistanceOnlyAxis(pos,hit.getLocation(),axis)) {
            if(state.is(Rig.MAST_BASE.block.get()) && d==Direction.DOWN) continue;
            for(int i=1;i<=6;i++) {
                var next=pos.relative(d,i);
                if (!level.hasChunkAt(next) || level.isOutsideBuildHeight(next) || !level.mayInteract(player,next)) break;
                var target=level.getBlockState(next);
                if (target.canBeReplaced()) return PlacementOffset.success(next,s->s.setValue(HORIZONTAL_FACING,facing));
                if (!getStatePredicate().test(target) || (block.kind==Rig.RUDDER ? target.getValue(HORIZONTAL_FACING).getAxis()!=facing.getAxis() : axis(target.getValue(HORIZONTAL_FACING))!=axis)) break;
            }
        }
        return PlacementOffset.fail();
    }
}
