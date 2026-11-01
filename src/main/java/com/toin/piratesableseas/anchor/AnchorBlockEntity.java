package com.toin.piratesableseas.anchor;

import com.toin.piratesableseas.registry.ModBlockEntities;
import com.toin.piratesableseas.compat.aeronautics.SableSubLevelHandler;
import com.simibubi.create.foundation.blockEntity.SmartBlockEntity;
import com.simibubi.create.foundation.blockEntity.behaviour.BlockEntityBehaviour;
import dev.simulated_team.simulated.content.blocks.rope.RopeStrandHolderBehavior;
import dev.simulated_team.simulated.content.blocks.rope.RopeStrandHolderBlockEntity;
import dev.simulated_team.simulated.content.blocks.rope.strand.server.ServerRopeStrand;
import java.util.List;
import java.util.LinkedHashMap;
import java.util.Map;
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

public class AnchorBlockEntity extends SmartBlockEntity implements RopeStrandHolderBlockEntity {
    public enum State { RAISED, LOWERING, GROUNDED, RAISING }

    private State state = State.RAISED;
    private double ropeLength;
    private double maxRopeLength = 48.0;
    private double headWorldX, headWorldY, headWorldZ;
    private boolean powered;
    private UUID loweringPlayer;
    private RopeStrandHolderBehavior ropeHolder;
    private final Map<UUID, Operator> operators = new LinkedHashMap<>();
    private double reelDelta;
    private double visualRopeLength;
    private double previousVisualRopeLength;
    private boolean visualLengthInitialized;
    private boolean visualPacketReceived;

    private static final class Operator {
        final int slot;
        boolean approaching = true;
        double lastAngle;
        Operator(int slot) { this.slot = slot; }
    }

    public AnchorBlockEntity(BlockPos pos, BlockState state) {
        super(ModBlockEntities.ANCHOR.get(), pos, state);
    }

    @Override
    public void addBehaviours(List<BlockEntityBehaviour> behaviours) {
        behaviours.add(ropeHolder = new SteelRopeHolderBehavior(this));
    }

    @Override public RopeStrandHolderBehavior getBehavior() { return ropeHolder; }
    @Override public Vec3 getAttachmentPoint(BlockPos pos, BlockState state) {
        return Vec3.atBottomCenterOf(pos);
    }
    public boolean hasRope() { return ropeHolder != null && ropeHolder.isAttached(); }

    public State getAnchorState() { return state; }
    public double getRopeLength() { return ropeLength; }
    public double getReelDelta() { return reelDelta; }
    public double getVisualRopeLength(float partialTick) {
        if (!visualLengthInitialized) return ropeLength;
        return previousVisualRopeLength + (visualRopeLength - previousVisualRopeLength) * partialTick;
    }
    public Vec3 getHeadWorldPosition() { return new Vec3(headWorldX, headWorldY, headWorldZ); }

    public boolean toggle() {
        return toggle(null);
    }

    public boolean toggle(Player player) {
        boolean lowering = state == State.RAISED || state == State.RAISING;
        state = lowering ? State.LOWERING : State.RAISING;
        operators.clear();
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

    public void onRopeConnected() {
        ServerRopeStrand strand = ropeHolder.getOwnedStrand();
        if (strand != null) ropeLength = strand.getExtension() + Math.max(0, strand.getPoints().size() - 2);
        state = State.RAISED;
        loweringPlayer = null;
        operators.clear();
        reelDelta = 0.0;
        sync();
    }

    /** Releases a raised anchor, or assigns a free capstan handle for retrieval. */
    public String interact(ServerPlayer player) {
        if (!hasRope()) return "Connect the anchor head with Steel Rope first";
        if (state == State.RAISED) {
            state = State.LOWERING;
            loweringPlayer = player.getUUID();
            operators.clear();
            sync();
            return "Anchor released";
        }
        if (state != State.RAISING) {
            state = State.RAISING;
            operators.clear();
        }
        if (operators.remove(player.getUUID()) != null) {
            sync();
            return "Released capstan handle";
        }
        if (operators.size() >= CapstanMath.HANDLES) return "All four capstan handles are occupied";
        boolean[] occupied = new boolean[CapstanMath.HANDLES];
        for (Operator operator : operators.values()) occupied[operator.slot] = true;
        Vec3 playerLocal = localFromPlayer(player);
        double playerAngle = Math.atan2(playerLocal.z - (worldPosition.getZ() + 0.5),
                playerLocal.x - (worldPosition.getX() + 0.5));
        int slot = CapstanMath.nearestFreeSlot(occupied, ropeLength, playerAngle);
        operators.put(player.getUUID(), new Operator(slot));
        sync();
        return "Approaching capstan handle; walk around it to raise the anchor";
    }

    private void moveRope(ServerRopeStrand strand, double movement) {
        double desired = AnchorTetherMath.nextRopeLength(ropeLength, maxRopeLength, Math.abs(movement), movement > 0);
        double extension = strand.getExtension() + (desired - ropeLength);
        int count = strand.getPoints().size();
        if (count < 2) return;
        while (extension < 0.0 && strand.getPoints().size() > 2) {
            strand.removeFirstPoint();
            extension += 1.0;
        }
        while (extension > 1.0) {
            Vec3 local = getAttachmentPoint(worldPosition, getBlockState());
            Vector3d world = SableSubLevelHandler.localToWorld(level, local);
            if (world == null) world = new Vector3d(local.x, local.y, local.z);
            // Seed the new point below the mount; the physics solver determines its final path.
            world.add(0.0, -0.125, 0.0);
            strand.addPoint(world);
            extension -= 1.0;
        }
        if (strand.getPoints().size() == 2 && extension < 1.0) extension = 1.0;
        strand.updateFirstSegmentExtension(extension);
        double next = extension + Math.max(0, strand.getPoints().size() - 2);
        if (next != ropeLength) {
            reelDelta = next - ropeLength;
            ropeLength = next;
            sync();
        }
    }

    private Vec3 worldFromLocal(Vec3 local) {
        Vector3d world = SableSubLevelHandler.localToWorld(level, local);
        return world == null ? local : new Vec3(world.x, world.y, world.z);
    }

    private Vec3 localFromPlayer(ServerPlayer player) {
        Vec3 position = player.position();
        Vector3d projected = SableSubLevelHandler.localToWorld(level, position);
        Vec3 world = projected == null ? position : new Vec3(projected.x, projected.y, projected.z);
        Vector3d local = SableSubLevelHandler.worldToLocal(level, world, worldPosition);
        return local == null ? world : new Vec3(local.x, local.y, local.z);
    }

    private double collectOperatorWork(ServerLevel server) {
        double work = 0.0;
        var iterator = operators.entrySet().iterator();
        while (iterator.hasNext()) {
            Map.Entry<UUID, Operator> entry = iterator.next();
            ServerPlayer player = server.getServer().getPlayerList().getPlayer(entry.getKey());
            if (player == null || player.level() != server || !player.isAlive() || player.isSpectator() || player.isPassenger() || player.isShiftKeyDown()) {
                iterator.remove();
                continue;
            }
            Operator operator = entry.getValue();
            Vec3 local = localFromPlayer(player);
            double dx = local.x - (worldPosition.getX() + 0.5);
            double dz = local.z - (worldPosition.getZ() + 0.5);
            double radius = Math.sqrt(dx * dx + dz * dz);
            if (radius > 4.5 || Math.abs(local.y - worldPosition.getY()) > 3.0) {
                iterator.remove();
                continue;
            }
            if (operator.approaching) {
                double targetAngle = CapstanMath.handleAngle(ropeLength, operator.slot);
                double currentAngle = Math.atan2(dz, dx);
                double turn = CapstanMath.angleDifference(targetAngle, currentAngle);
                double targetRadius = 1.1;
                if (radius > 0.9 && Math.abs(turn) > Math.PI / 3.0) {
                    targetRadius = Math.max(radius, 1.1);
                }
                targetAngle = CapstanMath.approachAngle(currentAngle, targetAngle, radius);
                Vec3 targetLocal = new Vec3(worldPosition.getX() + 0.5 + Math.cos(targetAngle) * targetRadius,
                        local.y, worldPosition.getZ() + 0.5 + Math.sin(targetAngle) * targetRadius);
                Vec3 target = worldFromLocal(targetLocal);
                Vector3d targetInPlayerSublevel = SableSubLevelHandler.worldToLocal(level, target, player.blockPosition());
                Vec3 targetInPlayerSpace = targetInPlayerSublevel == null ? target
                        : new Vec3(targetInPlayerSublevel.x, targetInPlayerSublevel.y, targetInPlayerSublevel.z);
                Vec3 diff = targetInPlayerSpace.subtract(player.position());
                double distance = diff.length();
                if (distance <= 0.18 && Math.abs(turn) <= Math.PI / 3.0) {
                    operator.approaching = false;
                    operator.lastAngle = Math.atan2(dz, dx);
                } else {
                    Vec3 step = diff.scale(Math.min(0.10, distance) / distance);
                    if (!server.noCollision(player, player.getBoundingBox().move(step))) {
                        iterator.remove();
                        player.displayClientMessage(Component.literal("Cannot reach the capstan handle"), true);
                        continue;
                    }
                    player.connection.teleport(player.getX() + step.x, player.getY() + step.y, player.getZ() + step.z,
                            player.getYRot(), player.getXRot());
                }
                continue;
            }
            if (radius < 0.7 || radius > 2.1) {
                iterator.remove();
                continue;
            }
            double angle = Math.atan2(dz, dx);
            double playerWork = CapstanMath.forwardWork(operator.lastAngle, angle);
            operator.lastAngle = angle;
            work += playerWork;
        }
        return work;
    }

    private boolean groundHead() {
        Vec3 local = Vec3.atCenterOf(worldPosition);
        Vector3d start = SableSubLevelHandler.localToWorld(level, local);
        if (start == null) start = new Vector3d(local.x, local.y, local.z);
        BlockPos ground = BlockPos.containing(start.x, start.y - ropeLength - 0.5, start.z);
        double groundTop;
        if (ground.getY() < level.getMinBuildHeight()) {
            groundTop = level.getMinBuildHeight();
        } else {
            if (!level.hasChunkAt(ground)) return false;
            BlockState state = level.getBlockState(ground);
            if (state.blocksMotion()) {
                groundTop = ground.getY() + 1.0;
            } else if ((state.getFluidState().is(FluidTags.WATER) || state.getFluidState().is(FluidTags.LAVA))
                    && level.getBlockState(ground.below()).blocksMotion()) {
                groundTop = ground.getY();
            } else {
                return false;
            }
        }
        headWorldX = start.x;
        headWorldY = groundTop;
        headWorldZ = start.z;
        return true;
    }

    public static void tick(Level level, BlockPos pos, BlockState blockState, AnchorBlockEntity anchor) {
        anchor.tick();
        if (level.isClientSide) {
            if (!anchor.visualLengthInitialized) {
                anchor.visualRopeLength = anchor.ropeLength;
                anchor.visualLengthInitialized = true;
            }
            anchor.previousVisualRopeLength = anchor.visualRopeLength;
            anchor.visualRopeLength = CapstanMath.smoothVisualLength(anchor.visualRopeLength, anchor.ropeLength);
            return;
        }
        if (!anchor.hasRope()) return;
        ServerRopeStrand strand = anchor.ropeHolder.getOwnedStrand();
        if (strand == null) return;
        double previousLength = anchor.ropeLength;
        if (anchor.state == State.LOWERING) {
            if (anchor.ropeLength < anchor.maxRopeLength) anchor.moveRope(strand, 0.25);
            if (anchor.groundHead()) {
                anchor.state = State.GROUNDED;
                anchor.loweringPlayer = null;
                anchor.sync();
            }
            if (anchor.state == State.LOWERING && anchor.ropeLength >= anchor.maxRopeLength) {
                anchor.state = State.RAISING;
                if (anchor.loweringPlayer != null && level instanceof ServerLevel server) {
                    ServerPlayer player = server.getServer().getPlayerList().getPlayer(anchor.loweringPlayer);
                    if (player != null) player.displayClientMessage(Component.literal("Anchor cannot reach the seabed"), true);
                }
                anchor.loweringPlayer = null;
                anchor.sync();
            }
        } else if (anchor.state == State.RAISING && level instanceof ServerLevel server) {
            double work = anchor.collectOperatorWork(server);
            if (work > 0.0) anchor.moveRope(strand, -CapstanMath.ropeReeledForWork(work));
            if (anchor.ropeLength <= 1.0) {
                anchor.state = State.RAISED;
                anchor.operators.clear();
                anchor.sync();
            }
        }
        if (anchor.ropeLength == previousLength && anchor.reelDelta != 0.0) {
            anchor.reelDelta = 0.0;
            anchor.sync();
        }
    }

    private void sync() {
        setChanged();
        if (level != null && !level.isClientSide) level.sendBlockUpdated(worldPosition, getBlockState(), getBlockState(), 3);
    }

    @Override
    protected void write(CompoundTag tag, HolderLookup.Provider registries, boolean clientPacket) {
        super.write(tag, registries, clientPacket);
        tag.putString("State", state.name());
        tag.putDouble("RopeLength", ropeLength);
        tag.putDouble("MaxRopeLength", maxRopeLength);
        tag.putDouble("HeadWorldX", headWorldX);
        tag.putDouble("HeadWorldY", headWorldY);
        tag.putDouble("HeadWorldZ", headWorldZ);
        tag.putBoolean("Powered", powered);
        if (clientPacket) tag.putDouble("ReelDelta", reelDelta);
    }

    @Override
    protected void read(CompoundTag tag, HolderLookup.Provider registries, boolean clientPacket) {
        super.read(tag, registries, clientPacket);
        try { state = State.valueOf(tag.getString("State")); } catch (IllegalArgumentException e) { state = State.RAISED; }
        ropeLength = tag.getDouble("RopeLength");
        if (clientPacket && !visualPacketReceived) {
            visualRopeLength = ropeLength;
            previousVisualRopeLength = ropeLength;
            visualLengthInitialized = true;
            visualPacketReceived = true;
        }
        maxRopeLength = tag.contains("MaxRopeLength") ? tag.getDouble("MaxRopeLength") : 48.0;
        headWorldX = tag.getDouble("HeadWorldX");
        headWorldY = tag.getDouble("HeadWorldY");
        headWorldZ = tag.getDouble("HeadWorldZ");
        powered = tag.getBoolean("Powered");
        reelDelta = clientPacket ? tag.getDouble("ReelDelta") : 0.0;
    }

}
