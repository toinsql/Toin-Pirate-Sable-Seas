package com.toin.piratesableseas.anchor;

import com.toin.piratesableseas.registry.ModBlockEntities;
import com.toin.piratesableseas.compat.aeronautics.SableSubLevelHandler;
import java.util.UUID;
import net.minecraft.core.BlockPos;
import net.minecraft.core.HolderLookup;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.protocol.game.ClientboundBlockEntityDataPacket;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.tags.FluidTags;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.Vec3;
import org.joml.Vector3d;

public class AnchorBlockEntity extends BlockEntity {
    public enum State { RAISED, LOWERING, GROUNDED, RAISING }

    private State state = State.RAISED;
    private double ropeLength;
    private double maxRopeLength = 48.0;
    private double headWorldX, headWorldY, headWorldZ;
    private boolean powered;
    private UUID loweringPlayer;

    public AnchorBlockEntity(BlockPos pos, BlockState state) {
        super(ModBlockEntities.ANCHOR.get(), pos, state);
    }

    public State getAnchorState() { return state; }
    public double getRopeLength() { return ropeLength; }
    public Vec3 getHeadWorldPosition() { return new Vec3(headWorldX, headWorldY, headWorldZ); }

    public boolean toggle() {
        return toggle(null);
    }

    public boolean toggle(Player player) {
        boolean lowering = state == State.RAISED || state == State.RAISING;
        state = lowering ? State.LOWERING : State.RAISING;
        loweringPlayer = lowering && player != null ? player.getUUID() : null;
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
            if (next != anchor.ropeLength) { anchor.ropeLength = next; anchor.sync(); }
            Vec3 localStart = Vec3.atCenterOf(pos);
            Vector3d start = SableSubLevelHandler.localToWorld(level, localStart);
            if (start == null) start = new Vector3d(localStart.x, localStart.y, localStart.z);
            double headY = start.y - anchor.ropeLength;
            BlockPos sample = BlockPos.containing(start.x, headY - 0.5, start.z);
            double groundY = Double.NaN;
            if (sample.getY() < level.getMinBuildHeight()) {
                groundY = level.getMinBuildHeight();
            } else if (level.hasChunkAt(sample) && !sample.equals(pos)) {
                BlockState sampleState = level.getBlockState(sample);
                if (sampleState.blocksMotion()) {
                    groundY = sample.getY() + 1.0;
                } else if ((sampleState.getFluidState().is(FluidTags.WATER) || sampleState.getFluidState().is(FluidTags.LAVA))
                        && sample.below().getY() >= level.getMinBuildHeight()
                        && level.getBlockState(sample.below()).blocksMotion()) {
                    groundY = sample.getY();
                }
            } else if (!level.hasChunkAt(sample)) {
                return;
            }
            if (!Double.isNaN(groundY)) {
                anchor.headWorldX = start.x;
                anchor.headWorldY = groundY;
                anchor.headWorldZ = start.z;
                anchor.state = State.GROUNDED;
                anchor.loweringPlayer = null;
                anchor.sync();
            } else if (anchor.ropeLength >= anchor.maxRopeLength) {
                anchor.state = State.RAISING;
                if (level instanceof ServerLevel server && anchor.loweringPlayer != null) {
                    ServerPlayer player = server.getServer().getPlayerList().getPlayer(anchor.loweringPlayer);
                    if (player != null) player.displayClientMessage(Component.literal("Anchor cannot reach the seabed"), true);
                }
                anchor.loweringPlayer = null;
                anchor.sync();
            }
        } else if (anchor.state == State.GROUNDED && level instanceof ServerLevel server) {
            double mass = SableSubLevelHandler.getSubLevelMass(server, pos);
            if (mass <= 0.0) return;
            Vector3d point = SableSubLevelHandler.localToWorld(level, Vec3.atCenterOf(pos));
            if (point == null || !point.isFinite()) return;
            Vector3d velocity = SableSubLevelHandler.getVelocityAtWorldPoint(server, pos, point);
            if (velocity == null) return;
            double[] force = AnchorTetherMath.tetherForce(anchor.headWorldX, anchor.headWorldY, anchor.headWorldZ,
                    point.x, point.y, point.z, velocity.x, velocity.y, velocity.z,
                    anchor.ropeLength, 4.0 * mass, 1.5 * mass);
            double distance = point.distance(anchor.headWorldX, anchor.headWorldY, anchor.headWorldZ);
            if (Math.abs(distance - anchor.ropeLength) <= 1.0) {
                double[] drag = AnchorTetherMath.horizontalDrag(velocity.x, velocity.z, 0.6 * mass);
                force[0] += drag[0];
                force[2] += drag[1];
            }
            Vector3d total = new Vector3d(force[0], force[1], force[2]);
            if (!total.isFinite()) return;
            double magnitude = total.length();
            double limit = 40.0 * mass;
            if (!Double.isFinite(magnitude) || !Double.isFinite(limit)) return;
            if (magnitude > limit) total.mul(limit / magnitude);
            SableSubLevelHandler.applyForceAtWorldPoint(server, pos, total.x, total.y, total.z,
                    point.x, point.y, point.z, 1.0 / 20.0);
        } else if (anchor.state == State.RAISING) {
            anchor.ropeLength = AnchorTetherMath.nextRopeLength(anchor.ropeLength, anchor.maxRopeLength, 0.25, false);
            if (anchor.ropeLength == 0.0) { anchor.state = State.RAISED; anchor.sync(); }
            else anchor.sync();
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
