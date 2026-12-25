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
import dev.ryanhcode.sable.api.physics.constraint.FixedConstraintConfiguration;
import dev.ryanhcode.sable.api.physics.constraint.PhysicsConstraintHandle;
import dev.ryanhcode.sable.api.physics.handle.RigidBodyHandle;
import dev.ryanhcode.sable.api.sublevel.SubLevelContainer;
import dev.ryanhcode.sable.companion.math.BoundingBox3d;
import dev.ryanhcode.sable.sublevel.ServerSubLevel;
import dev.ryanhcode.sable.sublevel.SubLevel;
import dev.ryanhcode.sable.sublevel.system.SubLevelPhysicsSystem;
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
    public enum State { RAISED, LOWERING, DRAGGING, GROUNDED, HANGING, RAISING }

    private State state = State.RAISED;
    private double ropeLength;
    private double maxRopeLength = 48.0;
    private double headWorldX, headWorldY, headWorldZ;
    /** Underside of the falling head at the last check, and when that was. */
    private double fallFeet;
    private long fallTick = -10;
    private boolean powered;
    private UUID loweringPlayer;
    private RopeStrandHolderBehavior ropeHolder;
    private PhysicsConstraintHandle groundConstraint;
    private boolean headGroundLocked;
    private boolean hasGroundLocalContact;
    private boolean headGroundedInWater;
    private BlockState dragGroundState;
    private int dragTicks;
    private UUID countedShip;
    private long shipCountTick = Long.MIN_VALUE;
    private int shipBlockCount = -1;
    private int shipCountLimit;
    private double groundLocalX, groundLocalY, groundLocalZ;
    private final Map<UUID, Operator> operators = new LinkedHashMap<>();
    private double reelDelta;
    /** Push of hands that do not belong to a player, collected until the next tick. */
    private double crewWork;
    /** A crew walks the chain in without its physics: only the drum turns, and this head comes back under the outlet. */
    private AnchorHeadBlock hauled;
    private int slackTicks;
    private double visualRopeLength;
    private double previousVisualRopeLength;
    private boolean visualLengthInitialized;
    private boolean visualPacketReceived;
    private int connectionRevision;
    private final AnchorSoundProgress soundProgress = new AnchorSoundProgress();
    private CableGuideMath.Route guideRoute;
    private double guidedLength;
    private boolean guideRouteBlocked;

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
        CableGuideMath.Point exit = getGuideRoute().outlet();
        return new Vec3(exit.x(), exit.y(), exit.z());
    }
    public CableGuideMath.Route getGuideRoute() {
        if (guideRoute == null) guideRoute = scanGuideRoute();
        return guideRoute;
    }
    public double getGuidedLength() { return guidedLength; }
    public double getMinimumRopeLength() { return CableGuideMath.minimumLength(guidedLength); }

    private CableGuideMath.Route scanGuideRoute() {
        CableGuideMath.Cell mount = new CableGuideMath.Cell(worldPosition.getX(), worldPosition.getY(), worldPosition.getZ());
        return CableGuideMath.trace(mount, maxRopeLength, cell -> {
            if (level == null) return null;
            BlockPos guidePos = new BlockPos(cell.x(), cell.y(), cell.z());
            if (!level.hasChunkAt(guidePos)) return new CableGuideMath.Ports(null, null);
            BlockState state = level.getBlockState(guidePos);
            return state.getBlock() instanceof CableGuideBlock guide ? guide.ports(state) : null;
        });
    }

    private void refreshGuideRoute() {
        CableGuideMath.Route next = scanGuideRoute();
        double nextLength = next.length();
        guideRouteBlocked = !next.valid() || hasRope() && ropeLength + 1.0e-6 < CableGuideMath.minimumLength(nextLength);
        if (guideRouteBlocked) return;
        if (next.equals(guideRoute) && Math.abs(nextLength - guidedLength) < 1.0e-6) return;
        guideRoute = next;
        if (!level.isClientSide && ropeHolder != null) {
            ServerRopeStrand strand = ropeHolder.getOwnedStrand();
            if (strand != null) {
                resizeFreeRope(strand, CableGuideMath.freeLength(ropeLength, nextLength));
                SubLevel mount = Sable.HELPER.getContaining(level, worldPosition);
                strand.setAttachment(dev.ryanhcode.sable.api.physics.object.rope.RopeHandle.AttachmentPoint.START,
                        new Vector3d(next.outlet().x(), next.outlet().y(), next.outlet().z()),
                        mount instanceof ServerSubLevel body ? body : null);
            }
        }
        guidedLength = nextLength;
        if (!level.isClientSide && hasRope() && state == State.RAISED && ropeLength > getMinimumRopeLength() + 1.0e-6) state = State.HANGING;
        if (!level.isClientSide) sync();
    }
    public boolean hasRope() { return ropeHolder != null && ropeHolder.isAttached(); }

    public State getAnchorState() { return state; }
    /** False while the ship's chunk sleeps: physics may still run then, and a cable tied to the falling head would tow the hull down. */
    public boolean isPayingOut(long now) { return state == State.LOWERING && now - fallTick <= 1; }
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
        if (lowering) {
            releaseGroundConstraint();
            headGroundLocked = false;
            hasGroundLocalContact = false;
        }
        state = lowering ? State.LOWERING : State.RAISING;
        if (lowering) startDrop();
        releaseOperators();
        loweringPlayer = lowering && player != null ? player.getUUID() : null;
        sync();
        return lowering;
    }

    /** For a ship's crew: lets a raised anchor go. */
    public boolean drop() {
        if (state != State.RAISED || !hasRope() || guideRouteBlocked) return false;
        toggle();
        return true;
    }
    /** For a ship's crew: one tick of somebody leaning on a handle. */
    public void lean(double share) {
        if (hauled == null && (state == State.RAISED || !hasRope() || !(level instanceof ServerLevel server) || !stow(server))) return;
        crewWork += CapstanMath.WORK_PER_TICK * share;
    }
    public boolean hauling() { return hauled != null; }
    /** Heaving a light ship short over a held anchor drags her bow under the next wave, so nothing pulls on her any more. */
    private boolean stow(ServerLevel server) {
        ServerRopeStrand strand = ropeHolder.getOwnedStrand();
        RopeAttachment end = strand == null ? null : strand.getAttachment(RopeAttachmentPoint.END);
        if (end == null || !(server.getBlockState(end.blockAttachment()).getBlock() instanceof AnchorHeadBlock head)
                || !(Sable.HELPER.getContaining(server, end.blockAttachment()) instanceof ServerSubLevel body)) return false;
        double length = ropeLength;
        releaseGroundConstraint();
        releaseOperators();
        headGroundLocked = false;
        hasGroundLocalContact = false;
        ropeHolder.destroyRope(null, null, false);
        // Between ticks and in one piece: whoever stands on the head would meet a body the physics no longer has.
        var host = server.getServer();
        host.tell(new net.minecraft.server.TickTask(host.getTickCount(), () -> {
            var container = dev.ryanhcode.sable.api.sublevel.SubLevelContainer.getContainer(server);
            if (container != null && !body.isRemoved() && container.getSubLevel(body.getUniqueId()) == body)
                container.removeSubLevel(body, dev.ryanhcode.sable.sublevel.storage.SubLevelRemovalReason.REMOVED);
        }));
        hauled = head;
        slackTicks = 0;
        ropeLength = length;
        state = State.RAISING;
        sync();
        return true;
    }
    private void haul(ServerLevel server) {
        double previous = ropeLength;
        // Whoever was at it is gone: do not leave the ship without an anchor.
        slackTicks = crewWork > 0 ? 0 : slackTicks + 1;
        ropeLength = slackTicks > 100 ? getMinimumRopeLength()
                : Math.max(getMinimumRopeLength(), ropeLength - CapstanMath.ropeReeledForWork(crewWork));
        crewWork = 0;
        reelDelta = ropeLength - previous;
        int clicks = soundProgress.reel(previous, ropeLength);
        for (int i = 0; i < clicks; i++) playAnchorSound(com.toin.piratesableseas.registry.ModSounds.CLICK_SUBINDO.get(), false);
        if (ropeLength <= getMinimumRopeLength() + 1.0e-6) {
            AnchorHeadBlock head = hauled;
            hauled = null;
            state = State.RAISED;
            reelDelta = 0;
            soundProgress.reset();
            AnchorAutoConnection.rig(server, this, head);
            sync();
        } else if (ropeLength != previous) sync();
    }
    /** For a ship's crew: hangs the first anchor that can hold her under a capstan that has none. */
    public boolean rig(ServerLevel server, AnchorHeadBlock... heads) {
        if (hasRope()) return true;
        SubLevel ship = Sable.HELPER.getContaining(server, worldPosition);
        for (AnchorHeadBlock head : heads) {
            int limit = head.getAnchorSize().shipBlockLimit();
            if (ship != null && !head.getAnchorSize().canHoldShip(AnchorShipBlockCounter.countUpTo(ship, limit))) continue;
            return AnchorAutoConnection.rig(server, this, head);
        }
        return false;
    }
    /** Where the person on that handle walks, in the ship's own grid. */
    public Vec3 handle(int slot, double radius) {
        double angle = CapstanMath.operatorAngle(ropeLength, slot);
        return new Vec3(worldPosition.getX() + 0.5 + Math.cos(angle) * radius, worldPosition.getY(), worldPosition.getZ() + 0.5 + Math.sin(angle) * radius);
    }

    public void updatePower(boolean power) {
        if (power && !powered) toggle();
        if (powered != power) { powered = power; sync(); }
    }

    public void adjustRope(boolean shorten) {
        ropeLength = Math.max(getMinimumRopeLength(), AnchorTetherMath.nextRopeLength(ropeLength, maxRopeLength, 1.0, !shorten));
        sync();
    }

    public void onRopeConnected() {
        connectionRevision++;
        releaseGroundConstraint();
        headGroundLocked = false;
        hasGroundLocalContact = false;
        ServerRopeStrand strand = ropeHolder.getOwnedStrand();
        guideRoute = scanGuideRoute();
        guidedLength = guideRoute.length();
        if (strand != null) ropeLength = guidedLength + strand.getExtension() + Math.max(0, strand.getPoints().size() - 2);
        state = State.RAISED;
        loweringPlayer = null;
        releaseOperators();
        reelDelta = 0.0;
        sync();
        playAnchorSound(com.toin.piratesableseas.registry.ModSounds.ANCORA_CONECTANDO.get(), false);
        playAnchorSound(com.toin.piratesableseas.registry.ModSounds.FINAL_SUBINDO.get(), false);
    }

    /** Releases a raised anchor, or assigns a free capstan handle for retrieval. */
    public String interact(ServerPlayer player) {
        refreshGuideRoute();
        if (guideRouteBlocked) return "Align the guide openings; if the rope is too short, remove the new guides and lower the anchor first";
        if (hauled != null) return "The crew is bringing the anchor in";
        if (!hasRope()) return "Connect the anchor head with Steel Rope first";
        if (state == State.RAISED) {
            state = State.LOWERING;
            startDrop();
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

    private void startDrop() {
        if (!(level instanceof ServerLevel server) || ropeHolder == null) return;
        RUNNING.add(this);
        ServerRopeStrand strand = ropeHolder.getOwnedStrand();
        if (strand == null) return;
        // Give the head room to fall before the rope's first constraint can catch it.
        moveRope(strand, Math.min(2.0, Math.max(0.0, maxRopeLength - ropeLength)));
        RopeAttachment end = strand.getAttachment(RopeAttachmentPoint.END);
        if (end == null) return;
        SubLevel body = Sable.HELPER.getContaining(server, end.blockAttachment());
        if (!(body instanceof ServerSubLevel headBody)) return;
        RigidBodyHandle handle = RigidBodyHandle.of(headBody);
        if (!handle.isValid()) return;
        double verticalSpeed = handle.getLinearVelocity().y();
        if (verticalSpeed > -1.5) handle.addLinearAndAngularVelocity(
                new Vector3d(0.0, -1.5 - verticalSpeed, 0.0), new Vector3d());
        SubLevelPhysicsSystem.require(server).getPipeline().wakeUp(headBody);
    }

    private void releaseOperator(ServerPlayer player) {
        releaseOperator(player, true);
    }

    private void releaseOperator(ServerPlayer player, boolean playReleaseSound) {
        CapstanInputPayload.clear(player);
        if (playReleaseSound) {
            playAnchorSound(com.toin.piratesableseas.registry.ModSounds.FINAL_SUBINDO.get(), false);
        }
        PacketDistributor.sendToPlayersTrackingEntity(player, new com.toin.piratesableseas.network.CapstanAnimationPayload(player.getId(), false, false, false, 0));
        PacketDistributor.sendToPlayer(player, new CapstanControlPayload(false));
    }

    private void releaseOperators() {
        if (level instanceof ServerLevel server) {
            for (UUID id : operators.keySet()) {
                ServerPlayer player = server.getServer().getPlayerList().getPlayer(id);
                if (player != null) releaseOperator(player, false);
            }
        }
        operators.clear();
    }

    @Override
    public void invalidate() {
        releaseGroundConstraint();
        releaseOperators();
        super.invalidate();
    }

    private void releaseGroundConstraint() {
        if (groundConstraint != null) {
            if (groundConstraint.isValid()) groundConstraint.remove();
            groundConstraint = null;
        }
    }

    private boolean fixHeadToGround(ServerLevel server, BlockPos headPos, SubLevel body) {
        if (groundConstraint != null && groundConstraint.isValid()) return true;
        if (!(body instanceof ServerSubLevel headBody) || headBody.isRemoved()) return false;
        Vec3 worldContact = getHeadWorldPosition();
        Vector3d localContact = hasGroundLocalContact
                ? new Vector3d(groundLocalX, groundLocalY, groundLocalZ)
                : SableSubLevelHandler.worldToLocal(server, worldContact, headPos);
        if (localContact == null || !headBody.getPlot().contains(localContact)) return false;
        groundConstraint = SubLevelPhysicsSystem.require(server).getPipeline().addConstraint(null, headBody,
                new FixedConstraintConfiguration(new Vector3d(worldContact.x, worldContact.y, worldContact.z),
                        localContact, headBody.logicalPose().orientation()));
        boolean valid = groundConstraint != null && groundConstraint.isValid();
        if (valid && !hasGroundLocalContact) {
            groundLocalX = localContact.x;
            groundLocalY = localContact.y;
            groundLocalZ = localContact.z;
            hasGroundLocalContact = true;
        }
        return valid;
    }

    /** A large ship can drag an undersized anchor rather than pinning it to the seabed. */
    private boolean anchorCanHoldShip(ServerLevel server, BlockPos headPos) {
        if (!(server.getBlockEntity(headPos) instanceof AnchorHeadBlockEntity head)) return false;
        SubLevel ship = Sable.HELPER.getContaining(server, worldPosition);
        if (ship == null) return true;
        int limit = head.getAnchorSize().shipBlockLimit();
        long now = server.getGameTime();
        if (!ship.getUniqueId().equals(countedShip) || shipCountLimit != limit
                || now < shipCountTick || now - shipCountTick >= 20) {
            countedShip = ship.getUniqueId();
            shipCountTick = now;
            shipCountLimit = limit;
            shipBlockCount = AnchorShipBlockCounter.countUpTo(ship, limit);
        }
        return head.getAnchorSize().canHoldShip(shipBlockCount);
    }

    private boolean groundHeadForShip(ServerLevel server, BlockPos headPos, SubLevel body) {
        if (!groundHead(server, headPos, body)) return false;
        boolean canHold = anchorCanHoldShip(server, headPos);
        ServerRopeStrand strand = ropeHolder.getOwnedStrand();
        Vector3d rope = strand == null ? null : tether(server, strand);
        double depth = rope == null ? 0 : Math.abs(rope.y), max = maxRopeLength - guidedLength;
        if (canHold && AnchorGroundMaterial.canGrip(dragGroundState) && depth + 0.25 <= max) {
            if (!fixHeadToGround(server, headPos, body)) return false;
            if (rope != null) {
                double free = ropeLength - guidedLength;
                double scope = AnchorTetherMath.scope(depth, free, max);
                if (scope > free) moveRope(strand, scope - free);
            }
            headGroundLocked = true;
            dragTicks = 0;
            state = State.DRAGGING;
        } else {
            releaseGroundConstraint();
            headGroundLocked = false;
            hasGroundLocalContact = false;
            state = State.HANGING;
        }
        loweringPlayer = null;
        sync();
        return true;
    }

    /** Vector from the rope outlet to the head, in world space. */
    private Vector3d tether(ServerLevel server, ServerRopeStrand strand) {
        RopeAttachment end = strand.getAttachment(RopeAttachmentPoint.END);
        if (end == null || !(server.getBlockEntity(end.blockAttachment()) instanceof AnchorHeadBlockEntity head)) return null;
        SubLevel body = Sable.HELPER.getContaining(server, end.blockAttachment());
        if (body == null) return null;
        Vec3 eye = head.getAttachmentPoint(end.blockAttachment(), head.getBlockState());
        Vec3 start = worldFromLocal(getAttachmentPoint(worldPosition, getBlockState()));
        return body.logicalPose().transformPosition(new Vector3d(eye.x, eye.y, eye.z)).sub(start.x, start.y, start.z);
    }

    /**
     * A grounded head must hold the ship sideways only. Keep vertical slack for the waves and
     * return the hull to its swinging circle before a steep rope can pull it under.
     */
    private void easeTether(ServerLevel server, ServerRopeStrand strand) {
        Vector3d rope = tether(server, strand);
        if (rope == null) return;
        double depth = Math.abs(rope.y), free = ropeLength - guidedLength, max = maxRopeLength - guidedLength;
        if (depth + 0.25 > max) {
            // The seabed is out of reach. Let go instead of dragging the hull down to it.
            releaseGroundConstraint();
            headGroundLocked = false;
            hasGroundLocalContact = false;
            state = State.HANGING;
            sync();
            return;
        }
        double wanted = AnchorTetherMath.slackFor(depth, free, max);
        if (wanted > free) moveRope(strand, wanted - free);
        double horizontal = Math.hypot(rope.x, rope.z);
        if (!headGroundLocked || horizontal < 1.0e-3
                || !(Sable.HELPER.getContaining(server, worldPosition) instanceof ServerSubLevel ship)) return;
        RigidBodyHandle handle = RigidBodyHandle.of(ship);
        if (!handle.isValid()) return;
        double nx = rope.x / horizontal, nz = rope.z / horizontal;
        var velocity = handle.getLinearVelocity(new Vector3d());
        double pull = AnchorTetherMath.restrain(horizontal, depth, ropeLength - guidedLength, -(velocity.x * nx + velocity.z * nz));
        if (pull > 0) handle.addLinearAndAngularVelocity(new Vector3d(nx * pull, 0, nz * pull), new Vector3d());
    }

    private void dragHead(ServerLevel server, ServerRopeStrand strand) {
        RopeAttachment end = strand.getAttachment(RopeAttachmentPoint.END);
        if (end == null) { releaseGroundConstraint(); state = State.HANGING; sync(); return; }
        BlockPos headPos = end.blockAttachment();
        SubLevel body = Sable.HELPER.getContaining(server, headPos);
        if (!(body instanceof ServerSubLevel headBody) || !headGroundLocked) {
            releaseGroundConstraint();
            state = State.HANGING;
            dragTicks = 0;
            sync();
            return;
        }
        if (!anchorCanHoldShip(server, headPos)) {
            releaseGroundConstraint();
            headGroundLocked = false;
            hasGroundLocalContact = false;
            state = State.HANGING;
            sync();
            return;
        }
        Vec3 point = worldFromLocal(Vec3.atBottomCenterOf(worldPosition));
        Vector3d velocity = SableSubLevelHandler.getVelocityAtWorldPoint(server, worldPosition,
                new Vector3d(point.x, point.y, point.z));
        if (velocity != null) {
            double remaining = Math.max(0.0, (100.0 - dragTicks) / 100.0);
            double dx = velocity.x * remaining / 20.0;
            double dz = velocity.z * remaining / 20.0;
            // Dropped with way on, the head slides after the ship before it bites, and spares the bow a sudden pull down.
            Vector3d rope = tether(server, strand);
            double out = rope == null ? 0 : Math.hypot(rope.x, rope.z);
            if (out > 1.0e-3) {
                double slip = remaining * AnchorTetherMath.slip(out, rope.y, ropeLength - guidedLength);
                dx -= rope.x / out * slip;
                dz -= rope.z / out * slip;
            }
            if ((dragTicks & 3) == 0 && dragGroundState != null && Math.hypot(dx, dz) > 0.01) {
                server.sendParticles(new net.minecraft.core.particles.BlockParticleOption(
                        net.minecraft.core.particles.ParticleTypes.BLOCK, dragGroundState),
                        headWorldX, headWorldY + 0.08, headWorldZ, 8, 0.45, 0.08, 0.45, 0.06);
                if (!headGroundedInWater) server.sendParticles(net.minecraft.core.particles.ParticleTypes.CAMPFIRE_COSY_SMOKE,
                        headWorldX, headWorldY + 0.15, headWorldZ, 2, 0.28, 0.04, 0.28, 0.01);
            }
            if (Math.hypot(dx, dz) > 1.0e-5) {
                double step = AnchorTetherMath.step(footing(server, headPos, headBody, dx, dz));
                if (step == Double.NEGATIVE_INFINITY) { letGo(server, headBody); return; }
                RigidBodyHandle headHandle = RigidBodyHandle.of(headBody);
                // A bank higher than the head can climb stops it there, dug in.
                if (headHandle.isValid() && step < Double.POSITIVE_INFINITY) {
                    releaseGroundConstraint();
                    Vector3d moved = new Vector3d(headBody.logicalPose().position()).add(dx, step, dz);
                    headHandle.teleport(moved, headBody.logicalPose().orientation());
                    headBody.logicalPose().position().set(moved);
                    headBody.updateLastPose();
                    headWorldX += dx;
                    headWorldY += step;
                    headWorldZ += dz;
                    hasGroundLocalContact = false;
                    if (!fixHeadToGround(server, headPos, body)) {
                        headGroundLocked = false;
                        state = State.HANGING;
                        sync();
                        return;
                    }
                }
            }
            SubLevel ship = Sable.HELPER.getContaining(server, worldPosition);
            if (ship instanceof ServerSubLevel serverShip) {
                RigidBodyHandle handle = RigidBodyHandle.of(serverShip);
                if (handle.isValid()) {
                    // Exponential braking reaches near rest over five seconds without a sudden stop.
                    double strength = 1.0 - Math.exp(-4.6 / 100.0);
                    handle.addLinearAndAngularVelocity(new Vector3d(-velocity.x * strength, 0, -velocity.z * strength),
                            new Vector3d());
                }
            }
        }
        dragTicks++;
        if (dragTicks >= 100) {
            state = State.GROUNDED;
            sync();
        }
    }

    /** The seabed is gone from under the head: let it fall and look for new ground. */
    private void letGo(ServerLevel server, ServerSubLevel headBody) {
        releaseGroundConstraint();
        headGroundLocked = false;
        hasGroundLocalContact = false;
        dragTicks = 0;
        state = State.HANGING;
        SubLevelPhysicsSystem.require(server).getPipeline().wakeUp(headBody);
        sync();
    }

    /** Height of the ground under the head after a sideways move, from its present feet. */
    private double footing(ServerLevel server, BlockPos headPos, SubLevel headBody, double dx, double dz) {
        var shape = server.getBlockState(headPos).getCollisionShape(server, headPos);
        if (shape.isEmpty()) return 0;
        BoundingBox3d head = new BoundingBox3d(shape.bounds().move(headPos)).transform(headBody.logicalPose());
        AABB sweep = new AABB(head.minX + dx + 0.02, head.minY - 1.05, head.minZ + dz + 0.02,
                head.maxX + dx - 0.02, head.maxY, head.maxZ + dz - 0.02);
        double top = Double.NEGATIVE_INFINITY;
        for (BlockPos block : BlockPos.betweenClosed(BlockPos.containing(sweep.minX, sweep.minY, sweep.minZ),
                BlockPos.containing(sweep.maxX, sweep.maxY, sweep.maxZ))) {
            if (!server.hasChunkAt(block)) return 0;
            if (Sable.HELPER.getContaining(server, block) != null) continue;
            for (AABB box : server.getBlockState(block).getCollisionShape(server, block).toAabbs()) {
                AABB solid = box.move(block);
                if (solid.intersects(sweep)) top = Math.max(top, solid.maxY - head.minY);
            }
        }
        return top;
    }

    private boolean reelCanLiftHead(ServerLevel server, ServerRopeStrand strand, double amount) {
        RopeAttachment end = strand.getAttachment(RopeAttachmentPoint.END);
        if (end == null || groundConstraint == null || !groundConstraint.isValid()) return false;
        SubLevel body = Sable.HELPER.getContaining(server, end.blockAttachment());
        if (body == null) return false;
        Vector3d linearImpulse = new Vector3d();
        groundConstraint.getJointImpulses(linearImpulse, new Vector3d());
        // The fixed joint reports impulses in its first frame, aligned with the head.
        body.logicalPose().orientation().transform(linearImpulse);
        return AnchorTetherMath.canLiftGroundedHead(linearImpulse.y, ropeLength - guidedLength, maxRopeLength - guidedLength, amount);
    }

    private boolean restoreGroundConstraint(ServerLevel server, ServerRopeStrand strand) {
        RopeAttachment end = strand.getAttachment(RopeAttachmentPoint.END);
        if (end == null) return false;
        SubLevel body = Sable.HELPER.getContaining(server, end.blockAttachment());
        return body != null && fixHeadToGround(server, end.blockAttachment(), body);
    }

    private void moveRope(ServerRopeStrand strand, double movement) {
        double desired = Math.max(getMinimumRopeLength(), AnchorTetherMath.nextRopeLength(ropeLength, maxRopeLength, Math.abs(movement), movement > 0));
        resizeFreeRope(strand, desired - guidedLength);
        double next = guidedLength + strand.getExtension() + Math.max(0, strand.getPoints().size() - 2);
        if (next != ropeLength) {
            reelDelta = next - ropeLength;
            ropeLength = next;
            sync();
        }
    }

    private void resizeFreeRope(ServerRopeStrand strand, double freeLength) {
        double extension = freeLength - Math.max(0, strand.getPoints().size() - 2);
        int count = strand.getPoints().size();
        if (count < 2) return;
        // Recycle before a segment collapses: near-zero constraints amplify solver error.
        while (extension < 0.25 && strand.getPoints().size() > 2) {
            strand.removeFirstPoint();
            extension += 1.0;
        }
        while (extension > 1.25) {
            Vec3 local = getAttachmentPoint(worldPosition, getBlockState());
            boolean guided = !getGuideRoute().guides().isEmpty();
            if (guided) {
                var exit = getGuideRoute().exit();
                local = local.add(exit.x * 0.125, exit.y * 0.125, exit.z * 0.125);
            }
            Vector3d world = SableSubLevelHandler.localToWorld(level, local);
            if (world == null) world = new Vector3d(local.x, local.y, local.z);
            // Seed outside the guide bore; an unguided rope continues to pay out downwards.
            if (!guided) world.add(0.0, -0.125, 0.0);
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

    private void moveOperator(ServerPlayer player, Vec3 target, float yaw, float pitch, boolean approaching) {
        PacketDistributor.sendToPlayersTrackingEntity(player, new com.toin.piratesableseas.network.CapstanAnimationPayload(player.getId(), true, approaching, CapstanInputPayload.isForward(player), yaw));
        SubLevel mount = Sable.HELPER.getContaining(level, worldPosition);
        Vec3 localTarget = mount == null ? target : mount.logicalPose().transformPositionInverse(target);
        player.setPos(target);
        if (approaching) player.setYRot(yaw);
        PacketDistributor.sendToPlayer(player, new CapstanControlPayload(true, true,
                localTarget.x, localTarget.y, localTarget.z, yaw, pitch, approaching));
    }

    private double operatorRadius(ServerPlayer player) {
        var shape = getBlockState().getCollisionShape(level, worldPosition);
        if (shape.isEmpty()) return CapstanMath.HANDLE_RADIUS;
        var bounds = shape.bounds();
        double extent = Math.max(Math.max(Math.abs(bounds.minX - 0.5), Math.abs(bounds.maxX - 0.5)),
                Math.max(Math.abs(bounds.minZ - 0.5), Math.abs(bounds.maxZ - 0.5)));
        // Keep the player's square collision box clear even at diagonal handle angles.
        return Math.max(CapstanMath.HANDLE_RADIUS, Math.sqrt(2.0) * (extent + player.getBbWidth() * 0.5) + 0.01);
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
                double targetRadius = operatorRadius(player);
                if (radius > 0.9 && Math.abs(turn) > Math.PI / 3.0) {
                    targetRadius = Math.max(radius, targetRadius);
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
                    playAnchorSound(com.toin.piratesableseas.registry.ModSounds.ATRACAR.get(), false);
                } else {
                    Vec3 step = diff.scale(Math.min(0.10, distance) / distance);
                    if (!server.noCollision(player, player.getBoundingBox().move(step))) {
                        iterator.remove();
                        releaseOperator(player);
                        player.displayClientMessage(Component.literal("Cannot reach the capstan handle"), true);
                        continue;
                    }
                    moveOperator(player, player.position().add(step), (float) Math.toDegrees(Math.atan2(-step.x, step.z)), player.getXRot(), true);
                }
                continue;
            }
            if (radius < 0.7 || radius > 2.1) {
                iterator.remove();
                releaseOperator(player);
                continue;
            }
            double handleAngle = CapstanMath.operatorAngle(ropeLength, operator.slot);
            double targetRadius = operatorRadius(player);
            Vec3 targetLocal = new Vec3(worldPosition.getX() + 0.5 + Math.cos(handleAngle) * targetRadius,
                    local.y, worldPosition.getZ() + 0.5 + Math.sin(handleAngle) * targetRadius);
            Vec3 target = worldFromLocal(targetLocal);
            Vector3d projected = SableSubLevelHandler.worldToLocal(level, target, player.blockPosition());
            Vec3 playerTarget = projected == null ? target : new Vec3(projected.x, projected.y, projected.z);
            Vec3 step = playerTarget.subtract(player.position());
            {
                if (!server.noCollision(player, player.getBoundingBox().move(step))) {
                    iterator.remove();
                    releaseOperator(player);
                    player.displayClientMessage(Component.literal("Capstan handle is obstructed"), true);
                    continue;
                }
                Vec3 facing = worldFromLocal(targetLocal.add(Math.sin(handleAngle - Math.toRadians(CapstanMath.OPERATOR_LOOK_INWARD_DEGREES)), 0.0, -Math.cos(handleAngle - Math.toRadians(CapstanMath.OPERATOR_LOOK_INWARD_DEGREES)))).subtract(target);
                float yaw = (float) Math.toDegrees(Math.atan2(-facing.x, facing.z));
                moveOperator(player, playerTarget,
                        yaw,
                        player.getXRot(), false);
            }
            if (CapstanInputPayload.isForward(player)) work += CapstanMath.WORK_PER_TICK;
        }
        return work;
    }

    private boolean groundHead(ServerLevel server, BlockPos headPos, SubLevel headBody) {
        var shape = server.getBlockState(headPos).getCollisionShape(server, headPos);
        if (shape.isEmpty()) return false;
        AABB local = shape.bounds().move(headPos);
        BoundingBox3d bounds = new BoundingBox3d(local).transform(headBody.logicalPose());
        // Sable 2.0.5 predicts contacts within 0.005 blocks; include that boundary.
        AABB feet = new AABB(bounds.minX + 0.01, bounds.minY - 0.006, bounds.minZ + 0.01,
                bounds.maxX - 0.01, bounds.minY + 0.005, bounds.maxZ - 0.01);
        // A heavy head can cross the seabed between two ticks. Look for ground all the way down from its last place.
        long now = server.getGameTime();
        double from = now - fallTick <= 2 ? Math.max(fallFeet, bounds.minY) : bounds.minY;
        fallTick = now;
        fallFeet = bounds.minY;
        AABB path = feet.setMaxY(from + 0.005);
        if (!server.hasChunkAt(BlockPos.containing(feet.minX, feet.minY, feet.minZ))
                || !server.hasChunkAt(BlockPos.containing(feet.maxX, feet.minY, feet.maxZ))) return false;
        double groundTop = feet.minY < server.getMinBuildHeight() ? server.getMinBuildHeight() : Double.NEGATIVE_INFINITY;
        boolean touching = Double.isFinite(groundTop);
        boolean touchingWater = false;
        BlockState contactState = null;
        // Query world blocks explicitly: Sable's collision query can include the
        // head's own moving collider and incorrectly report contact in midair.
        // SubLevel block positions are local coordinates, not world seabed.
        for (BlockPos block : BlockPos.betweenClosed(BlockPos.containing(path.minX, path.minY, path.minZ),
                BlockPos.containing(path.maxX, path.maxY, path.maxZ))) {
            if (Sable.HELPER.getContaining(server, block) != null) continue;
            var groundShape = server.getBlockState(block).getCollisionShape(server, block);
            for (AABB box : groundShape.toAabbs()) {
                AABB worldBox = box.move(block);
                if (worldBox.intersects(path) && worldBox.maxY <= from + 0.1) {
                    touching = true;
                    if (worldBox.maxY >= groundTop) {
                        groundTop = worldBox.maxY;
                        contactState = server.getBlockState(block);
                    }
                    BlockPos fluidPos = BlockPos.containing((worldBox.minX + worldBox.maxX) * 0.5,
                            worldBox.maxY + 0.01, (worldBox.minZ + worldBox.maxZ) * 0.5);
                    touchingWater |= server.getFluidState(fluidPos).is(net.minecraft.tags.FluidTags.WATER);
                }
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
        fallTick = -10;
        headGroundedInWater = touchingWater;
        dragGroundState = contactState;
        if (Double.isFinite(groundTop)) {
            if (!(headBody instanceof ServerSubLevel serverBody)) return false;
            RigidBodyHandle handle = RigidBodyHandle.of(serverBody);
            if (!handle.isValid()) return false;
            double correction = groundTop - bounds.minY;
            if (Math.abs(correction) > 1.0e-6) {
                Vector3d position = new Vector3d(serverBody.logicalPose().position()).add(0.0, correction, 0.0);
                handle.teleport(position, serverBody.logicalPose().orientation());
                serverBody.logicalPose().position().set(position);
                serverBody.updateLastPose();
            }
        }
        headWorldX = (bounds.minX + bounds.maxX) * 0.5;
        headWorldY = Double.isFinite(groundTop) ? groundTop : bounds.minY;
        headWorldZ = (bounds.minZ + bounds.maxZ) * 0.5;
        return true;
    }

    /**
     * Chains on their way down. The blocks of a ship sleep while nobody is near, but its physics goes on, and a chain that
     * stops running out drags the hull under with the anchor.
     */
    private static final java.util.Set<AnchorBlockEntity> RUNNING = java.util.Collections.newSetFromMap(new java.util.WeakHashMap<>());
    private long minded = Long.MIN_VALUE;

    /** Runs after the blocks of the level had their turn. */
    public static void mind(ServerLevel level) {
        if (RUNNING.isEmpty()) return;
        long now = level.getGameTime();
        for (AnchorBlockEntity anchor : java.util.List.copyOf(RUNNING)) {
            if (anchor.isRemoved() || anchor.state != State.LOWERING && anchor.state != State.DRAGGING) { RUNNING.remove(anchor); continue; }
            if (anchor.level != level || anchor.minded == now) continue;
            tick(level, anchor.worldPosition, anchor.getBlockState(), anchor);
        }
    }

    public static void tick(Level level, BlockPos pos, BlockState blockState, AnchorBlockEntity anchor) {
        if (!level.isClientSide) {
            anchor.minded = level.getGameTime();
            if (anchor.state == State.LOWERING || anchor.state == State.DRAGGING) RUNNING.add(anchor);
        }
        anchor.refreshGuideRoute();
        anchor.tick();
        if (level.isClientSide) {
            if (!anchor.visualLengthInitialized) {
                anchor.visualRopeLength = anchor.ropeLength;
                anchor.visualLengthInitialized = true;
            }
            anchor.previousVisualRopeLength = anchor.visualRopeLength;
            anchor.visualRopeLength = CapstanMath.smoothVisualLength(anchor.visualRopeLength, anchor.ropeLength);
            com.toin.piratesableseas.client.AnchorSounds.tick(anchor,
                    Math.abs(anchor.visualRopeLength - anchor.previousVisualRopeLength));
            return;
        }
        if (anchor.hauled != null && level instanceof ServerLevel server) { anchor.haul(server); return; }
        if (!anchor.hasRope()) {
            anchor.releaseGroundConstraint();
            anchor.headGroundLocked = false;
            anchor.hasGroundLocalContact = false;
            if (!anchor.operators.isEmpty()) anchor.releaseOperators();
            return;
        }
        ServerRopeStrand strand = anchor.ropeHolder.getOwnedStrand();
        if (strand == null) {
            anchor.releaseGroundConstraint();
            if (!anchor.operators.isEmpty()) anchor.releaseOperators();
            return;
        }
        if (anchor.guideRouteBlocked) {
            if (!anchor.operators.isEmpty()) anchor.releaseOperators();
            if (anchor.reelDelta != 0.0) { anchor.reelDelta = 0.0; anchor.sync(); }
            return;
        }
        double previousLength = anchor.ropeLength;
        State previousState = anchor.state;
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
            if (!anchor.groundHeadForShip(server, headPos, body)) {
                double wanted = anchor.guidedLength + AnchorTetherMath.freeFallLength(anchor.ropeLength - anchor.guidedLength,
                        anchor.maxRopeLength - anchor.guidedLength, distance, outwardSpeed);
                if (wanted > anchor.ropeLength) anchor.moveRope(strand, wanted - anchor.ropeLength);
            }
            if (anchor.state == State.LOWERING && anchor.ropeLength >= anchor.maxRopeLength
                    && distance >= anchor.maxRopeLength - anchor.guidedLength - 0.1) {
                anchor.state = State.HANGING;
                anchor.loweringPlayer = null;
                anchor.sync();
            }
        } else if (anchor.state == State.HANGING && level instanceof ServerLevel server) {
            RopeAttachment end = strand.getAttachment(RopeAttachmentPoint.END);
            if (end != null) {
                BlockPos headPos = end.blockAttachment();
                SubLevel body = Sable.HELPER.getContaining(server, headPos);
                if (body != null) anchor.groundHeadForShip(server, headPos, body);
            }
        } else if (anchor.state == State.DRAGGING && level instanceof ServerLevel server) {
            anchor.easeTether(server, strand);
            if (anchor.state == State.DRAGGING) anchor.dragHead(server, strand);
        } else if (anchor.state == State.GROUNDED && level instanceof ServerLevel server) {
            anchor.easeTether(server, strand);
            if (anchor.state != State.GROUNDED) return;
            RopeAttachment end = strand.getAttachment(RopeAttachmentPoint.END);
            if (end != null && anchor.anchorCanHoldShip(server, end.blockAttachment())) {
                SubLevel body = Sable.HELPER.getContaining(server, end.blockAttachment());
                // Somebody may have dug the seabed away. An anchor holds the ground, not the water.
                if (anchor.headGroundLocked && server.getGameTime() % 20 == 0 && body instanceof ServerSubLevel headBody
                        && anchor.footing(server, end.blockAttachment(), headBody, 0, 0) < -0.5) {
                    anchor.letGo(server, headBody);
                    return;
                }
                // An undersized head may have been dragged away from its original contact point.
                // Reacquire the current contact before fixing it again.
                boolean touching = anchor.headGroundLocked || body != null
                        && anchor.groundHead(server, end.blockAttachment(), body)
                        && AnchorGroundMaterial.canGrip(anchor.dragGroundState);
                if (touching && anchor.restoreGroundConstraint(server, strand) && !anchor.headGroundLocked) {
                    anchor.headGroundLocked = true;
                    anchor.sync();
                }
            } else if (anchor.headGroundLocked) {
                anchor.releaseGroundConstraint();
                anchor.headGroundLocked = false;
                anchor.hasGroundLocalContact = false;
                anchor.sync();
            }
        } else if (anchor.state == State.RAISING && level instanceof ServerLevel server) {
            double work = anchor.collectOperatorWork(server);
            RopeAttachment end = strand.getAttachment(RopeAttachmentPoint.END);
            if (anchor.headGroundLocked && (end == null || !anchor.anchorCanHoldShip(server, end.blockAttachment()))) {
                anchor.releaseGroundConstraint();
                anchor.headGroundLocked = false;
                anchor.hasGroundLocalContact = false;
                anchor.sync();
            }
            Vector3d rope = anchor.headGroundLocked ? anchor.tether(server, strand) : null;
            if (rope != null && Math.abs(rope.y) > anchor.ropeLength - anchor.guidedLength) {
                // Up and down: the ship's own lift breaks the head out of the seabed.
                anchor.releaseGroundConstraint();
                anchor.headGroundLocked = false;
                anchor.hasGroundLocalContact = false;
                anchor.sync();
            }
            if (anchor.headGroundLocked && !anchor.restoreGroundConstraint(server, strand)) return;
            if (work > 0.0) {
                double amount = CapstanMath.ropeReeledForWork(work);
                if (anchor.headGroundLocked && anchor.reelCanLiftHead(server, strand, amount)) {
                    anchor.releaseGroundConstraint();
                    anchor.headGroundLocked = false;
                    anchor.hasGroundLocalContact = false;
                }
                anchor.moveRope(strand, -amount);
            }
            if (anchor.ropeLength <= anchor.getMinimumRopeLength() + 1.0e-6 && !anchor.headGroundLocked) {
                anchor.state = State.RAISED;
                anchor.releaseOperators();
                anchor.sync();
            }
        }
        if (previousState == State.RAISING) {
            int clicks = anchor.soundProgress.reel(previousLength, anchor.ropeLength);
            for (int i = 0; i < clicks; i++) {
                anchor.playAnchorSound(com.toin.piratesableseas.registry.ModSounds.CLICK_SUBINDO.get(), false);
            }
        } else {
            anchor.soundProgress.reset();
        }
        if (anchor.state == State.DRAGGING && previousState != State.DRAGGING) {
            if (level instanceof ServerLevel server) {
                anchor.playAnchorSound(anchor.impactSound(server, strand), false);
                anchor.sendImpactShake(server, strand);
            }
        }
        if (anchor.state == State.HANGING && previousState == State.LOWERING) {
            anchor.playAnchorSound(com.toin.piratesableseas.registry.ModSounds.NADA.get(), false);
            anchor.playAnchorSound(com.toin.piratesableseas.registry.ModSounds.FINAL_SUBINDO.get(), false);
        }
        if (anchor.state == State.RAISED && previousState == State.RAISING) {
            anchor.playAnchorSound(com.toin.piratesableseas.registry.ModSounds.FINAL_SUBINDO.get(), false);
        }
        if (anchor.ropeLength == previousLength && anchor.reelDelta != 0.0) {
            anchor.reelDelta = 0.0;
            anchor.sync();
        }
    }

    private void playAnchorSound(net.minecraft.sounds.SoundEvent sound, boolean atHead) {
        Vec3 position = atHead ? getHeadWorldPosition() : worldFromLocal(Vec3.atBottomCenterOf(worldPosition));
        level.playSound(null, position.x, position.y, position.z, sound, net.minecraft.sounds.SoundSource.BLOCKS, 1.0F, 1.0F);
    }

    private net.minecraft.sounds.SoundEvent impactSound(ServerLevel server, ServerRopeStrand strand) {
        RopeAttachment end = strand.getAttachment(RopeAttachmentPoint.END);
        AnchorSize size = end != null && server.getBlockEntity(end.blockAttachment()) instanceof AnchorHeadBlockEntity head
                ? head.getAnchorSize() : AnchorSize.MEDIUM;
        return switch (size) {
            case SMALL -> headGroundedInWater
                    ? com.toin.piratesableseas.registry.ModSounds.DROP_FINAL_AGUA_PEQUENO.get()
                    : com.toin.piratesableseas.registry.ModSounds.DROP_CHAO_PEQUENO.get();
            case MEDIUM -> headGroundedInWater
                    ? com.toin.piratesableseas.registry.ModSounds.REAL_DROP_FINAL.get()
                    : com.toin.piratesableseas.registry.ModSounds.REAL_DROP_FINAL_TERRA.get();
            case LARGE -> headGroundedInWater
                    ? com.toin.piratesableseas.registry.ModSounds.DROP_FINAL_AGUA_PESADO.get()
                    : com.toin.piratesableseas.registry.ModSounds.DROP_CHAO_GRANDAO.get();
        };
    }

    private void sendImpactShake(ServerLevel server, ServerRopeStrand strand) {
        RopeAttachment end = strand.getAttachment(RopeAttachmentPoint.END);
        if (end == null || !(server.getBlockEntity(end.blockAttachment()) instanceof AnchorHeadBlockEntity head)) return;
        AnchorSize size = head.getAnchorSize();
        Vec3 impact = getHeadWorldPosition();
        for (ServerPlayer player : server.players()) {
            Vec3 playerWorld = Sable.HELPER.projectOutOfSubLevel(server, player.position());
            var shake = AnchorImpactMath.shake(size, headGroundedInWater, playerWorld.distanceTo(impact));
            if (shake.amplitude() > 0.0F) PacketDistributor.sendToPlayer(player,
                    new com.toin.piratesableseas.network.AnchorImpactPayload(shake.amplitude(), shake.durationTicks(),
                            headGroundedInWater ? 0.68F : 0.41F));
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
        tag.putInt("ConnectionRevision", connectionRevision);
        tag.putDouble("MaxRopeLength", maxRopeLength);
        tag.putDouble("GuidedLength", guidedLength);
        CableGuideMath.Route route = getGuideRoute();
        tag.putLongArray("CableGuides", route.guides().stream().mapToLong(cell -> BlockPos.asLong(cell.x(), cell.y(), cell.z())).toArray());
        tag.putDouble("GuideOutletX", route.outlet().x());
        tag.putDouble("GuideOutletY", route.outlet().y());
        tag.putDouble("GuideOutletZ", route.outlet().z());
        tag.putInt("GuideExit", route.exit().ordinal());
        tag.putDouble("HeadWorldX", headWorldX);
        tag.putDouble("HeadWorldY", headWorldY);
        tag.putDouble("HeadWorldZ", headWorldZ);
        tag.putBoolean("HeadGroundLocked", headGroundLocked);
        tag.putInt("DragTicks", dragTicks);
        tag.putBoolean("HasGroundLocalContact", hasGroundLocalContact);
        if (hasGroundLocalContact) {
            tag.putDouble("GroundLocalX", groundLocalX);
            tag.putDouble("GroundLocalY", groundLocalY);
            tag.putDouble("GroundLocalZ", groundLocalZ);
        }
        tag.putBoolean("Powered", powered);
        if (clientPacket) tag.putDouble("ReelDelta", reelDelta);
    }

    @Override
    protected void read(CompoundTag tag, HolderLookup.Provider registries, boolean clientPacket) {
        super.read(tag, registries, clientPacket);
        try { state = State.valueOf(tag.getString("State")); } catch (IllegalArgumentException e) { state = State.RAISED; }
        ropeLength = tag.getDouble("RopeLength");
        int incomingConnectionRevision = tag.getInt("ConnectionRevision");
        if (clientPacket && visualPacketReceived && incomingConnectionRevision != connectionRevision) {
            // Reuse the normal rope-length interpolation that drives the capstan rotor.
            visualRopeLength = 0.0;
            previousVisualRopeLength = 0.0;
        }
        connectionRevision = incomingConnectionRevision;
        if (clientPacket && !visualPacketReceived) {
            visualRopeLength = ropeLength;
            previousVisualRopeLength = ropeLength;
            visualLengthInitialized = true;
            visualPacketReceived = true;
        }
        maxRopeLength = tag.contains("MaxRopeLength") ? tag.getDouble("MaxRopeLength") : 48.0;
        guidedLength = tag.getDouble("GuidedLength");
        long[] guideBlocks = tag.getLongArray("CableGuides");
        if (guideBlocks.length > 0 && guideBlocks.length < 48) {
            var cells = new java.util.ArrayList<CableGuideMath.Cell>();
            var points = new java.util.ArrayList<CableGuideMath.Point>();
            points.add(new CableGuideMath.Point(worldPosition.getX() + 0.5, worldPosition.getY(), worldPosition.getZ() + 0.5));
            for (long packed : guideBlocks) {
                BlockPos guide = BlockPos.of(packed);
                cells.add(new CableGuideMath.Cell(guide.getX(), guide.getY(), guide.getZ()));
            }
            for (int i = 0; i < cells.size(); i++) {
                var center = cells.get(i).center();
                points.add(center);
                var next = i + 1 < cells.size() ? cells.get(i + 1).center() : null;
                points.add(next == null ? new CableGuideMath.Point(tag.getDouble("GuideOutletX"), tag.getDouble("GuideOutletY"), tag.getDouble("GuideOutletZ"))
                        : new CableGuideMath.Point((center.x() + next.x()) * 0.5, (center.y() + next.y()) * 0.5, (center.z() + next.z()) * 0.5));
            }
            int exit = Math.max(0, Math.min(5, tag.getInt("GuideExit")));
            guideRoute = new CableGuideMath.Route(List.copyOf(points), List.copyOf(cells), CableGuideMath.Face.values()[exit], true);
        } else {
            guideRoute = null;
        }
        headWorldX = tag.getDouble("HeadWorldX");
        headWorldY = tag.getDouble("HeadWorldY");
        headWorldZ = tag.getDouble("HeadWorldZ");
        headGroundLocked = tag.contains("HeadGroundLocked") ? tag.getBoolean("HeadGroundLocked") : state == State.GROUNDED;
        dragTicks = Math.max(0, Math.min(100, tag.getInt("DragTicks")));
        hasGroundLocalContact = tag.getBoolean("HasGroundLocalContact");
        groundLocalX = tag.getDouble("GroundLocalX");
        groundLocalY = tag.getDouble("GroundLocalY");
        groundLocalZ = tag.getDouble("GroundLocalZ");
        powered = tag.getBoolean("Powered");
        reelDelta = clientPacket ? tag.getDouble("ReelDelta") : 0.0;
    }

}

