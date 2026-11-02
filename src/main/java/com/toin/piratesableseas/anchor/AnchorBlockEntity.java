package com.toin.piratesableseas.anchor;

import com.toin.piratesableseas.registry.ModBlockEntities;
import com.toin.piratesableseas.compat.aeronautics.SableSubLevelHandler;
import com.toin.piratesableseas.network.CapstanControlPayload;
import com.toin.piratesableseas.network.CapstanInputPayload;
import com.simibubi.create.foundation.blockEntity.SmartBlockEntity;
import com.simibubi.create.foundation.blockEntity.behaviour.BlockEntityBehaviour;
import dev.simulated_team.simulated.content.blocks.rope.RopeStrandHolderBehavior;
import dev.simulated_team.simulated.content.blocks.rope.RopeStrandHolderBlockEntity;
import dev.simulated_team.simulated.content.blocks.rope.strand.server.ServerRopeStrand;
import dev.simulated_team.simulated.content.blocks.rope.strand.server.RopeAttachment;
import dev.simulated_team.simulated.content.blocks.rope.strand.server.RopeAttachmentPoint;
import dev.ryanhcode.sable.Sable;
import dev.ryanhcode.sable.api.sublevel.SubLevelContainer;
import dev.ryanhcode.sable.companion.math.BoundingBox3d;
import dev.ryanhcode.sable.sublevel.SubLevel;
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
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.Vec3;
import net.minecraft.world.phys.AABB;
import org.joml.Vector3d;
import net.neoforged.neoforge.network.PacketDistributor;

public class AnchorBlockEntity extends SmartBlockEntity implements RopeStrandHolderBlockEntity {
    public enum State { RAISED, LOWERING, GROUNDED, HANGING, RAISING }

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
        releaseOperators();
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
        releaseOperators();
        reelDelta = 0.0;
        sync();
    }

    /** Releases a raised anchor, or assigns a free capstan handle for retrieval. */
    public String interact(ServerPlayer player) {
        if (!hasRope()) return "Connect the anchor head with Steel Rope first";
        if (state == State.RAISED) {
            state = State.LOWERING;
            loweringPlayer = player.getUUID();
            releaseOperators();
            sync();
            return "Anchor released";
        }
        if (state != State.RAISING) {
            state = State.RAISING;
            releaseOperators();
        }
        if (operators.remove(player.getUUID()) != null) {
            releaseOperator(player);
            sync();
            return "Released capstan handle";
        }
        if (operators.size() >= CapstanMath.HANDLES) return "All four capstan handles are occupied";
        boolean[] occupied = new boolean[CapstanMath.HANDLES];
        for (Operator operator : operators.values()) occupied[operator.slot] = true;
        Vec3 playerLocal = localFromPlayer(player);
        double playerAngle = Math.atan2(playerLocal.z - (worldPosition.getZ() + 0.5),
                playerLocal.x - (worldPosition.getX() + 0.5));
        int slot = CapstanMath.nearestFreeSlot(occupied, ropeLength, playerAngle - CapstanMath.BEHIND_HANDLE_ANGLE);
        operators.put(player.getUUID(), new Operator(slot));
        CapstanInputPayload.clear(player);
        PacketDistributor.sendToPlayer(player, new CapstanControlPayload(true));
        sync();
        return "Approaching capstan handle; hold W to raise the anchor, Shift to release";
    }

    private void releaseOperator(ServerPlayer player) {
        CapstanInputPayload.clear(player);
        PacketDistributor.sendToPlayer(player, new CapstanControlPayload(false));
    }

    private void releaseOperators() {
        if (level instanceof ServerLevel server) {
            for (UUID id : operators.keySet()) {
                ServerPlayer player = server.getServer().getPlayerList().getPlayer(id);
                if (player != null) releaseOperator(player);
            }
        }
        operators.clear();
    }

    @Override
    public void invalidate() {
        releaseOperators();
        super.invalidate();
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
        strand.wakeUp();
        if (level instanceof ServerLevel server) {
            RopeAttachment end = strand.getAttachment(RopeAttachmentPoint.END);
            SubLevel body = end == null ? null : Sable.HELPER.getContaining(server, end.blockAttachment());
            if (body instanceof dev.ryanhcode.sable.sublevel.ServerSubLevel serverBody) {
                dev.ryanhcode.sable.sublevel.system.SubLevelPhysicsSystem.require(server)
                        .getPipeline().wakeUp(serverBody);
            }
        }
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
                if (player != null) releaseOperator(player);
                continue;
            }
            Operator operator = entry.getValue();
            Vec3 local = localFromPlayer(player);
            double dx = local.x - (worldPosition.getX() + 0.5);
            double dz = local.z - (worldPosition.getZ() + 0.5);
            double radius = Math.sqrt(dx * dx + dz * dz);
            if (radius > 4.5 || Math.abs(local.y - worldPosition.getY()) > 3.0) {
                iterator.remove();
                releaseOperator(player);
                continue;
            }
            if (operator.approaching) {
                double targetAngle = CapstanMath.operatorAngle(ropeLength, operator.slot);
                double currentAngle = Math.atan2(dz, dx);
                double turn = CapstanMath.angleDifference(targetAngle, currentAngle);
                double targetRadius = CapstanMath.HANDLE_RADIUS;
                if (radius > 0.9 && Math.abs(turn) > Math.PI / 3.0) {
                    targetRadius = Math.max(radius, CapstanMath.HANDLE_RADIUS);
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
                } else {
                    Vec3 step = diff.scale(Math.min(0.10, distance) / distance);
                    if (!server.noCollision(player, player.getBoundingBox().move(step))) {
                        iterator.remove();
                        releaseOperator(player);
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
                releaseOperator(player);
                continue;
            }
            double handleAngle = CapstanMath.operatorAngle(ropeLength, operator.slot);
            Vec3 targetLocal = new Vec3(worldPosition.getX() + 0.5 + Math.cos(handleAngle) * CapstanMath.HANDLE_RADIUS,
                    local.y, worldPosition.getZ() + 0.5 + Math.sin(handleAngle) * CapstanMath.HANDLE_RADIUS);
            Vec3 target = worldFromLocal(targetLocal);
            Vector3d projected = SableSubLevelHandler.worldToLocal(level, target, player.blockPosition());
            Vec3 playerTarget = projected == null ? target : new Vec3(projected.x, projected.y, projected.z);
            Vec3 step = playerTarget.subtract(player.position());
            if (step.lengthSqr() > 1.0e-6) {
                if (!server.noCollision(player, player.getBoundingBox().move(step))) {
                    iterator.remove();
                    releaseOperator(player);
                    player.displayClientMessage(Component.literal("Capstan handle is obstructed"), true);
                    continue;
                }
                Vec3 facing = worldFromLocal(targetLocal.add(Math.sin(handleAngle), 0.0, -Math.cos(handleAngle))).subtract(target);
                float yaw = (float) Math.toDegrees(Math.atan2(-facing.x, facing.z));
                player.connection.teleport(playerTarget.x, playerTarget.y, playerTarget.z,
                        net.minecraft.util.Mth.rotLerp(0.25F, player.getYRot(), yaw),
                        net.minecraft.util.Mth.lerp(0.25F, player.getXRot(), 10.0F));
            }
            if (CapstanInputPayload.isForward(player)) work += CapstanMath.WORK_PER_TICK;
        }
        return work;
    }

    private boolean groundHead(ServerLevel server, BlockPos headPos, SubLevel headBody, Vector3d headVelocity) {
        if (headVelocity == null || Math.abs(headVelocity.y) > 0.5) return false;
        var shape = server.getBlockState(headPos).getCollisionShape(server, headPos);
        if (shape.isEmpty()) return false;
        AABB local = shape.bounds().move(headPos);
        BoundingBox3d bounds = new BoundingBox3d(local).transform(headBody.logicalPose());
        AABB feet = new AABB(bounds.minX + 0.01, bounds.minY - 0.08, bounds.minZ + 0.01,
                bounds.maxX - 0.01, bounds.minY + 0.03, bounds.maxZ - 0.01);
        if (!server.hasChunkAt(BlockPos.containing(feet.minX, feet.minY, feet.minZ))
                || !server.hasChunkAt(BlockPos.containing(feet.maxX, feet.minY, feet.maxZ))) return false;
        boolean touching = feet.minY < server.getMinBuildHeight();
        // Query world blocks explicitly: Sable's collision query can include the
        // head's own moving collider and incorrectly report contact in midair.
        for (BlockPos block : BlockPos.betweenClosed(BlockPos.containing(feet.minX, feet.minY, feet.minZ),
                BlockPos.containing(feet.maxX, feet.maxY, feet.maxZ))) {
            var groundShape = server.getBlockState(block).getCollisionShape(server, block);
            for (AABB box : groundShape.toAabbs()) {
                if (box.move(block).intersects(feet)) touching = true;
            }
        }
        if (!touching) {
            var container = SubLevelContainer.getContainer(server);
            if (container != null) {
                for (SubLevel other : container.queryIntersecting(new BoundingBox3d(feet))) {
                    if (other == headBody || other.isRemoved()) continue;
                    BoundingBox3d localFeet = new BoundingBox3d(feet).transformInverse(other.logicalPose());
                    AABB localBox = new AABB(localFeet.minX, localFeet.minY, localFeet.minZ,
                            localFeet.maxX, localFeet.maxY, localFeet.maxZ);
                    if (other != Sable.HELPER.getContaining(server, worldPosition)
                            && server.getBlockCollisions(null, localBox).iterator().hasNext()) {
                        touching = true;
                        break;
                    }
                }
            }
        }
        if (!touching) return false;
        headWorldX = (bounds.minX + bounds.maxX) * 0.5;
        headWorldY = bounds.minY;
        headWorldZ = (bounds.minZ + bounds.maxZ) * 0.5;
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
        if (!anchor.hasRope()) {
            if (!anchor.operators.isEmpty()) anchor.releaseOperators();
            return;
        }
        ServerRopeStrand strand = anchor.ropeHolder.getOwnedStrand();
        if (strand == null) return;
        double previousLength = anchor.ropeLength;
        if (anchor.state == State.LOWERING && level instanceof ServerLevel server) {
            RopeAttachment end = strand.getAttachment(RopeAttachmentPoint.END);
            BlockPos headPos = end == null ? null : end.blockAttachment();
            SubLevel body = headPos == null ? null : Sable.HELPER.getContaining(level, headPos);
            if (body == null || !(level.getBlockEntity(headPos) instanceof AnchorHeadBlockEntity head)) return;
            strand.wakeUp();
            if (body instanceof dev.ryanhcode.sable.sublevel.ServerSubLevel serverBody) {
                dev.ryanhcode.sable.sublevel.system.SubLevelPhysicsSystem.require(server)
                        .getPipeline().wakeUp(serverBody);
            }
            Vec3 localEye = head.getAttachmentPoint(headPos, head.getBlockState());
            Vector3d eye = body.logicalPose().transformPosition(new Vector3d(localEye.x, localEye.y, localEye.z));
            Vec3 startPos = anchor.worldFromLocal(anchor.getAttachmentPoint(pos, blockState));
            Vector3d start = new Vector3d(startPos.x, startPos.y, startPos.z);
            Vector3d difference = new Vector3d(eye).sub(start);
            double distance = difference.length();
            Vector3d headVelocity = SableSubLevelHandler.getVelocityAtWorldPoint(server, headPos, eye);
            Vector3d mountVelocity = SableSubLevelHandler.getVelocityAtWorldPoint(server, pos, start);
            double outwardSpeed = 0.0;
            if (headVelocity != null && distance > 1.0e-6) {
                Vector3d relative = new Vector3d(headVelocity);
                if (mountVelocity != null) relative.sub(mountVelocity);
                outwardSpeed = relative.dot(difference) / distance;
            }
            double wanted = AnchorTetherMath.freeFallLength(anchor.ropeLength, anchor.maxRopeLength, distance, outwardSpeed);
            if (wanted > anchor.ropeLength) anchor.moveRope(strand, wanted - anchor.ropeLength);
            if (anchor.groundHead(server, headPos, body, headVelocity)) {
                anchor.state = State.GROUNDED;
                anchor.loweringPlayer = null;
                anchor.sync();
            }
            if (anchor.state == State.LOWERING && anchor.ropeLength >= anchor.maxRopeLength
                    && distance >= anchor.maxRopeLength - 0.1) {
                anchor.state = State.HANGING;
                anchor.loweringPlayer = null;
                anchor.sync();
            }
        } else if (anchor.state == State.GROUNDED && level instanceof ServerLevel server) {
            Vec3 localPoint = new Vec3(pos.getX() + 0.5, pos.getY() + 0.5, pos.getZ() + 0.5);
            Vec3 worldPoint = anchor.worldFromLocal(localPoint);
            Vector3d shipPoint = new Vector3d(worldPoint.x, worldPoint.y, worldPoint.z);
            Vector3d shipVelocity = SableSubLevelHandler.getVelocityAtWorldPoint(server, pos, shipPoint);
            double mass = SableSubLevelHandler.getSubLevelMass(server, pos);
            if (shipVelocity != null && mass > 0.0 && Double.isFinite(mass)) {
                Vec3 headPosition = anchor.getHeadWorldPosition();
                double[] force = AnchorTetherMath.tetherForce(
                        headPosition.x, headPosition.y, headPosition.z,
                        shipPoint.x, shipPoint.y, shipPoint.z,
                        shipVelocity.x, shipVelocity.y, shipVelocity.z,
                        anchor.ropeLength, 4.0 * mass, 1.5 * mass);
                double distance = headPosition.distanceTo(worldPoint);
                if (Math.abs(distance - anchor.ropeLength) <= 1.0) {
                    double[] drag = AnchorTetherMath.horizontalDrag(shipVelocity.x, shipVelocity.z, 0.6 * mass);
                    force[0] += drag[0];
                    force[2] += drag[1];
                }
                double magnitude = Math.sqrt(force[0] * force[0] + force[1] * force[1] + force[2] * force[2]);
                double maximum = 40.0 * mass;
                if (magnitude > maximum && magnitude > 0.0) {
                    double scale = maximum / magnitude;
                    force[0] *= scale;
                    force[1] *= scale;
                    force[2] *= scale;
                }
                SableSubLevelHandler.applyForceAtWorldPoint(server, pos,
                        force[0], force[1], force[2], shipPoint.x, shipPoint.y, shipPoint.z, 1.0 / 20.0);
            }
        } else if (anchor.state == State.RAISING && level instanceof ServerLevel server) {
            double work = anchor.collectOperatorWork(server);
            if (work > 0.0) anchor.moveRope(strand, -CapstanMath.ropeReeledForWork(work));
            if (anchor.ropeLength <= 1.0) {
                anchor.state = State.RAISED;
                anchor.releaseOperators();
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

