package com.toin.piratesableseas.crew;

import com.toin.piratesableseas.registry.*;
import dev.ryanhcode.sable.api.block.BlockSubLevelCollisionShape;
import net.minecraft.core.*;
import net.minecraft.network.chat.Component;
import net.minecraft.world.*;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.*;
import net.minecraft.world.level.block.*;
import net.minecraft.world.level.block.entity.*;
import net.minecraft.world.level.block.state.*;
import net.minecraft.world.level.block.state.properties.IntegerProperty;
import net.minecraft.world.level.storage.loot.*;
import net.minecraft.world.level.storage.loot.parameters.LootContextParams;
import net.minecraft.world.phys.*;
import net.minecraft.world.phys.shapes.*;
import net.neoforged.neoforge.registries.*;

/**
 * Stands in for one block of a machine while the crew works it. Every cell keeps the block it replaced,
 * with its shape, hardness and drops, and the whole machine is put back as soon as nobody holds it.
 */
public final class Fixture extends Block implements EntityBlock, BlockSubLevelCollisionShape {
    /** Sable reads mass from the block state, so the replaced block's mass travels as a step of this scale. */
    static final double[] MASS={0,.25,.5,1,2,3,4,8};
    static final IntegerProperty WEIGHT=IntegerProperty.create("weight",0,MASS.length-1);
    public static final DeferredBlock<Fixture> BLOCK=ModBlocks.BLOCKS.register("crew_fixture",()->new Fixture(
            BlockBehaviour.Properties.of().strength(3,6).noOcclusion().dynamicShape().noLootTable()
                    .isValidSpawn((s,l,p,t)->false).isSuffocating((s,l,p)->false).isViewBlocking((s,l,p)->false)
                    .pushReaction(net.minecraft.world.level.material.PushReaction.BLOCK)));
    public static final DeferredHolder<BlockEntityType<?>,BlockEntityType<FixtureEntity>> TYPE=
            ModBlockEntities.BLOCK_ENTITIES.register("crew_fixture",()->BlockEntityType.Builder.of(FixtureEntity::new,BLOCK.get()).build(null));
    static void init() {}

    private Fixture(Properties properties) {
        super(properties);
        registerDefaultState(defaultBlockState().setValue(WEIGHT,3));
    }
    static BlockState weighing(double mass) {
        int best=0;
        for(int i=1;i<MASS.length;i++) if(Math.abs(MASS[i]-mass)<Math.abs(MASS[best]-mass)) best=i;
        return BLOCK.get().defaultBlockState().setValue(WEIGHT,best);
    }
    @Override protected void createBlockStateDefinition(StateDefinition.Builder<Block,BlockState> builder) { builder.add(WEIGHT); }
    @Override public BlockEntity newBlockEntity(BlockPos pos,BlockState state) { return new FixtureEntity(pos,state); }
    @Override public <T extends BlockEntity> BlockEntityTicker<T> getTicker(Level level,BlockState state,BlockEntityType<T> type) {
        return type!=TYPE.get()?null:(l,p,s,entity)->((FixtureEntity)entity).tick();
    }
    @Override protected RenderShape getRenderShape(BlockState state) { return RenderShape.INVISIBLE; }

    private static BlockState held(BlockGetter level,BlockPos pos) {
        return level.getBlockEntity(pos) instanceof FixtureEntity cell && !cell.held.isAir()?cell.held:null;
    }
    @Override protected VoxelShape getShape(BlockState state,BlockGetter level,BlockPos pos,CollisionContext context) {
        var real=held(level,pos);
        return real==null?Shapes.block():real.getShape(level,pos,context);
    }
    @Override protected VoxelShape getCollisionShape(BlockState state,BlockGetter level,BlockPos pos,CollisionContext context) {
        var real=held(level,pos);
        return real==null?Shapes.block():real.getCollisionShape(level,pos,context);
    }
    /** Baked once per state, away from any position. */
    @Override public VoxelShape getSubLevelCollisionShape(BlockGetter level,BlockState state) {
        return state.getValue(WEIGHT)==0?Shapes.empty():box(2,0,2,14,14,14);
    }
    @Override protected float getDestroyProgress(BlockState state,Player player,BlockGetter level,BlockPos pos) {
        var real=held(level,pos);
        return real==null?super.getDestroyProgress(state,player,level,pos):real.getDestroyProgress(player,level,pos);
    }
    @Override public float getExplosionResistance(BlockState state,BlockGetter level,BlockPos pos,Explosion explosion) {
        var real=held(level,pos);
        return real==null?super.getExplosionResistance(state,level,pos,explosion):real.getExplosionResistance(level,pos,explosion);
    }
    @Override public SoundType getSoundType(BlockState state,LevelReader level,BlockPos pos,Entity entity) {
        var real=held(level,pos);
        return real==null?SoundType.WOOD:real.getSoundType(level,pos,entity);
    }
    @Override public ItemStack getCloneItemStack(BlockState state,HitResult target,LevelReader level,BlockPos pos,Player player) {
        var real=held(level,pos);
        return real==null?ItemStack.EMPTY:real.getCloneItemStack(target,level,pos,player);
    }
    @Override protected java.util.List<ItemStack> getDrops(BlockState state,LootParams.Builder params) {
        return params.getOptionalParameter(LootContextParams.BLOCK_ENTITY) instanceof FixtureEntity cell && !cell.held.isAir()
                ?cell.held.getDrops(params):java.util.List.of();
    }
    @Override protected InteractionResult useWithoutItem(BlockState state,Level level,BlockPos pos,Player player,BlockHitResult hit) {
        if(!level.isClientSide) player.displayClientMessage(Component.translatable("message.sableseas.crew.busy"),true);
        return InteractionResult.sidedSuccess(level.isClientSide);
    }
    @Override protected void onRemove(BlockState state,Level level,BlockPos pos,BlockState next,boolean moved) {
        FixtureEntity cell=!next.is(this) && !level.isClientSide && !FixtureEntity.swapping
                && level.getBlockEntity(pos) instanceof FixtureEntity f?f:null;
        var core=cell==null?null:cell.core();
        super.onRemove(state,level,pos,next,moved);
        // One cell was shot or mined away. The rest of the machine becomes real at once.
        if(core!=null) core.restore(pos);
    }
}
