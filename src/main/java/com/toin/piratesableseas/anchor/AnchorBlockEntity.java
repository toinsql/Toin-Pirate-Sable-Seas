package com.toin.piratesableseas.anchor;

import com.toin.piratesableseas.registry.ModBlockEntities;
import net.minecraft.core.BlockPos;
import net.minecraft.core.HolderLookup;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.protocol.game.ClientboundBlockEntityDataPacket;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;

public class AnchorBlockEntity extends BlockEntity {
    public enum State { RAISED, LOWERING, GROUNDED, RAISING }

    private State state = State.RAISED;
    private double ropeLength;
    private double maxRopeLength = 48.0;
    private double headWorldX, headWorldY, headWorldZ;
    private boolean powered;

    public AnchorBlockEntity(BlockPos pos, BlockState state) {
        super(ModBlockEntities.ANCHOR.get(), pos, state);
    }

    public boolean toggle() {
        boolean lowering = state == State.RAISED || state == State.RAISING;
        state = lowering ? State.LOWERING : State.RAISING;
        sync();
        return lowering;
    }

    public void updatePower(boolean power) {
        if (power && !powered) toggle();
        if (powered != power) { powered = power; sync(); }
    }

    public void adjustRope(boolean shorten) {
        ropeLength = AnchorTetherMath.nextRopeLength(ropeLength, maxRopeLength, 1.0, !shorten);
        sync();
    }

    public static void tick(Level level, BlockPos pos, BlockState blockState, AnchorBlockEntity anchor) {
        if (anchor.state == State.LOWERING) {
            double next = AnchorTetherMath.nextRopeLength(anchor.ropeLength, anchor.maxRopeLength, 0.25, true);
            if (next != anchor.ropeLength) { anchor.ropeLength = next; anchor.setChanged(); }
        } else if (anchor.state == State.RAISING) {
            anchor.ropeLength = AnchorTetherMath.nextRopeLength(anchor.ropeLength, anchor.maxRopeLength, 0.25, false);
            if (anchor.ropeLength == 0.0) { anchor.state = State.RAISED; anchor.sync(); }
            else anchor.setChanged();
        }
    }

    private void sync() {
        setChanged();
        if (level != null && !level.isClientSide) level.sendBlockUpdated(worldPosition, getBlockState(), getBlockState(), 3);
    }

    @Override
    protected void saveAdditional(CompoundTag tag, HolderLookup.Provider registries) {
        super.saveAdditional(tag, registries);
        tag.putString("State", state.name());
        tag.putDouble("RopeLength", ropeLength);
        tag.putDouble("MaxRopeLength", maxRopeLength);
        tag.putDouble("HeadWorldX", headWorldX);
        tag.putDouble("HeadWorldY", headWorldY);
        tag.putDouble("HeadWorldZ", headWorldZ);
        tag.putBoolean("Powered", powered);
    }

    @Override
    protected void loadAdditional(CompoundTag tag, HolderLookup.Provider registries) {
        super.loadAdditional(tag, registries);
        try { state = State.valueOf(tag.getString("State")); } catch (IllegalArgumentException e) { state = State.RAISED; }
        ropeLength = tag.getDouble("RopeLength");
        maxRopeLength = tag.contains("MaxRopeLength") ? tag.getDouble("MaxRopeLength") : 48.0;
        headWorldX = tag.getDouble("HeadWorldX");
        headWorldY = tag.getDouble("HeadWorldY");
        headWorldZ = tag.getDouble("HeadWorldZ");
        powered = tag.getBoolean("Powered");
    }

    @Override
    public CompoundTag getUpdateTag(HolderLookup.Provider registries) {
        return saveWithoutMetadata(registries);
    }

    @Override
    public ClientboundBlockEntityDataPacket getUpdatePacket() {
        return ClientboundBlockEntityDataPacket.create(this);
    }
}
