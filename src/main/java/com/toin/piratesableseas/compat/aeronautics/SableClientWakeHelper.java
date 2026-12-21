package com.toin.piratesableseas.compat.aeronautics;

import com.leclowndu93150.wakes.config.WakesConfig;
import com.leclowndu93150.wakes.particle.ModParticles;
import com.leclowndu93150.wakes.simulation.WakeHandler;
import com.leclowndu93150.wakes.simulation.WakeNode;
import com.toin.piratesableseas.hull.HullInteriorQuery;
import com.toin.piratesableseas.ocean.GerstnerOcean;
import com.toin.piratesableseas.ocean.OceanEnvironment;
import dev.ryanhcode.sable.Sable;
import dev.ryanhcode.sable.companion.ClientSubLevelAccess;
import dev.ryanhcode.sable.companion.math.BoundingBox3dc;
import dev.ryanhcode.sable.companion.math.BoundingBox3i;
import dev.ryanhcode.sable.companion.math.BoundingBox3ic;
import dev.ryanhcode.sable.companion.math.Pose3dc;
import dev.ryanhcode.sable.sublevel.SubLevel;
import dev.ryanhcode.sable.sublevel.plot.LevelPlot;
import dev.ryanhcode.sable.sublevel.plot.PlotChunkHolder;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.particle.Particle;
import com.toin.piratesableseas.mixin.client.ParticleAccessor;
import net.minecraft.core.BlockPos;
import net.minecraft.tags.FluidTags;
import net.minecraft.util.RandomSource;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.chunk.LevelChunk;
import net.minecraft.world.level.material.FluidState;
import net.minecraft.world.phys.Vec3;

import java.util.*;
import java.util.concurrent.ConcurrentHashMap;

/**
 * High-precision waterline wake and bow spray integration for Sable SubLevels.
 * <p>
 * Bridges Wakes Reforged natively to 3D Gerstner ocean waves:
 * <ul>
 *   <li>Only perimeter hull wall blocks touching the dynamic 3D wave surface produce swept wake trails.</li>
 *   <li>Excludes interior floor and keel blocks so wakes are not generated across the entire hull volume.</li>
 *   <li>Airborne vessels flying above wave crests produce zero wakes and zero splash clouds.</li>
 * </ul>
 */
public final class SableClientWakeHelper {

    private static final double WATERLINE_TOLERANCE = 0.85;
    private static final double MIN_TRAIL_SPEED = 1.0e-3;
    private static final double MAX_TRAIL_DISTANCE_SQ = 400.0;
    private static final float HULL_WAKE_WIDTH = 1.35f;
    private static final int HULL_RESCAN_INTERVAL = 40;
    private static final int STATE_PRUNE_AGE = 200;

    private static final int[][] HORIZONTAL_NEIGHBORS = new int[][]{
            {1, 0},
            {-1, 0},
            {0, 1},
            {0, -1}
    };

    private static final Map<UUID, SubLevelWakeState> WAKE_STATES = new ConcurrentHashMap<>();

    private SableClientWakeHelper() {}

    private static class BowSplashFollower {
        final Particle particle;
        final Vec3 localPlotPos;
        final double heightOffset;
        double prevX, prevY, prevZ;
        int age;
        final int maxAge;

        BowSplashFollower(Particle particle, Vec3 localPlotPos, double heightOffset, double startX, double startY, double startZ, int maxAge) {
            this.particle = particle;
            this.localPlotPos = localPlotPos;
            this.heightOffset = heightOffset;
            this.prevX = startX;
            this.prevY = startY;
            this.prevZ = startZ;
            this.age = 0;
            this.maxAge = maxAge;
        }
    }

    private static class SubLevelWakeState {
        List<BlockPos> cachedHullBlocks = List.of();
        long shapeSignature = Long.MIN_VALUE;
        long nextHullScanTime = 0L;
        long lastTick = -1L;
        long lastSeenTime = -1L;
        boolean touchingWater = false;
        Vec3 lastCenterPos = null;
        Vec3 lastForwardDir = null;
        double smoothedSpeed = 0.0;
        Map<BlockPos, Vec3> prevWaterlinePositions = new HashMap<>();
        List<BowSplashFollower> activeFollowers = new ArrayList<>();
    }

    /**
     * Ticks client-side wake simulation and splash cloud generation for a single SubLevel.
     */
    public static void tickClientSubLevel(SubLevel subLevel, ClientLevel level, long gameTime) {
        if (subLevel == null || subLevel.isRemoved() || level == null || level.dimension() != Level.OVERWORLD) return;

        if (!net.neoforged.fml.ModList.get().isLoaded("wakes")) return;
        UUID id = subLevel.getUniqueId();
        if (id == null) return;

        SubLevelWakeState state = WAKE_STATES.computeIfAbsent(id, k -> new SubLevelWakeState());
        if (state.lastTick == gameTime) return; // Deduplication guard
        state.lastTick = gameTime;
        state.lastSeenTime = gameTime;

        if (gameTime % 100 == 0) {
            pruneStaleStates(gameTime);
        }

        // Quick AABB rejection: if vessel bounding box is completely out of ocean wave reach
        BoundingBox3dc bounds = subLevel.boundingBox();
        float seaLevel = (float) GerstnerOcean.getSeaLevel();
        if (bounds.minY() > seaLevel + 35.0 || bounds.maxY() < seaLevel - 35.0) {
            state.touchingWater = false;
            state.prevWaterlinePositions.clear();
            for (BowSplashFollower f : state.activeFollowers) {
                if (f.particle.isAlive()) f.particle.remove();
            }
            state.activeFollowers.clear();
            return;
        }

        // Refresh cached perimeter hull edge blocks if structure changed or interval elapsed
        long plotSignature = computeLoadedPlotSignature(subLevel);
        if (state.cachedHullBlocks.isEmpty() || gameTime >= state.nextHullScanTime || plotSignature != state.shapeSignature) {
            BoundingBox3i plotBounds = computeLoadedPlotBounds(subLevel);
            state.cachedHullBlocks = scanHullPerimeterBlocks(subLevel, plotBounds);
            state.shapeSignature = plotSignature;
            state.nextHullScanTime = gameTime + HULL_RESCAN_INTERVAL;
        }

        // Calculate motion & velocity
        Pose3dc pose = (subLevel instanceof ClientSubLevelAccess client) ? client.renderPose(1.0f) : subLevel.logicalPose();
        Vec3 subLevelCenter = new Vec3(
                (bounds.minX() + bounds.maxX()) * 0.5,
                (bounds.minY() + bounds.maxY()) * 0.5,
                (bounds.minZ() + bounds.maxZ()) * 0.5
        );
        Vec3 currentCenter = subLevelCenter;
        Vec3 prevCenter = state.lastCenterPos;
        double dt = 1.0 / 20.0;
        Vec3 velocity = Vec3.ZERO;
        if (prevCenter != null) {
            velocity = currentCenter.subtract(prevCenter).scale(1.0 / dt);
        }
        state.lastCenterPos = currentCenter;

        double horizSpeedSq = velocity.x * velocity.x + velocity.z * velocity.z;
        double horizSpeed = Math.sqrt(horizSpeedSq);
        state.smoothedSpeed = (state.smoothedSpeed <= 0.0)
                ? horizSpeed
                : (state.smoothedSpeed * 0.7 + horizSpeed * 0.3);

        double spanZ = bounds.maxZ() - bounds.minZ();
        double spanX = bounds.maxX() - bounds.minX();
        double halfLength = Math.max(1.5, Math.max(spanX, spanZ) * 0.5);
        double halfBeam = Math.max(1.0, Math.min(spanX, spanZ) * 0.5);

        // Determine vessel long (keel) axis from plot bounds (or world spans)
        BoundingBox3i plotBounds = computeLoadedPlotBounds(subLevel);
        int plotSpanX = (plotBounds != null && !isEmpty(plotBounds)) ? (plotBounds.maxX() - plotBounds.minX() + 1) : (int) Math.round(spanX);
        int plotSpanZ = (plotBounds != null && !isEmpty(plotBounds)) ? (plotBounds.maxZ() - plotBounds.minZ() + 1) : (int) Math.round(spanZ);
        boolean lengthIsZ = plotSpanZ >= plotSpanX;

        Vec3 localKeel = lengthIsZ ? new Vec3(0, 0, -1) : new Vec3(-1, 0, 0);
        Vec3 p0 = (pose != null) ? pose.transformPosition(Vec3.ZERO) : Vec3.ZERO;
        Vec3 pKeel = (pose != null) ? pose.transformPosition(localKeel) : localKeel;
        Vec3 worldKeel = pKeel.subtract(p0);
        double keelLen = Math.hypot(worldKeel.x, worldKeel.z);
        Vec3 shipKeelDir = (keelLen > 1e-4)
                ? new Vec3(worldKeel.x / keelLen, 0, worldKeel.z / keelLen)
                : (lengthIsZ ? new Vec3(0, 0, -1) : new Vec3(-1, 0, 0));

        Vec3 fwdWorld = state.lastForwardDir;
        if (horizSpeed >= 0.5) {
            // When moving at speed, velocity direction is the unambiguous forward direction of travel
            fwdWorld = new Vec3(velocity.x / horizSpeed, 0, velocity.z / horizSpeed);
            state.lastForwardDir = fwdWorld;
        } else if (fwdWorld == null) {
            fwdWorld = shipKeelDir;
            state.lastForwardDir = fwdWorld;
        }

        // 1. Update active bow splash particles so they continuously follow the SubLevel through waves
        Iterator<BowSplashFollower> it = state.activeFollowers.iterator();
        while (it.hasNext()) {
            BowSplashFollower follower = it.next();
            if (!follower.particle.isAlive()) {
                it.remove();
                continue;
            }

            // Follow the SubLevel using its transformation pose
            Vec3 currentWorld = (pose != null)
                    ? pose.transformPosition(follower.localPlotPos)
                    : follower.localPlotPos;

            float waveY = GerstnerOcean.getVisualSurfaceHeight((float) currentWorld.x, (float) currentWorld.z, gameTime, 1.0f);
            double currentY = waveY + follower.heightOffset;
            if (HullInteriorQuery.isDryInterior(level, currentWorld.x, currentY, currentWorld.z)) {
                follower.particle.remove();
                it.remove();
                continue;
            }

            if (follower.particle instanceof ParticleAccessor accessor) {
                accessor.setXo(follower.prevX);
                accessor.setYo(follower.prevY);
                accessor.setZo(follower.prevZ);
            }

            follower.particle.setPos(currentWorld.x, currentY, currentWorld.z);

            follower.prevX = currentWorld.x;
            follower.prevY = currentY;
            follower.prevZ = currentWorld.z;
        }

        WakeHandler wakeHandler = null;
        boolean wakesEnabled = false;
        try {
            wakeHandler = WakeHandler.getInstance(level).orElse(null);
            wakesEnabled = (wakeHandler != null && !WakesConfig.GENERAL.disableMod.get());
        } catch (Throwable ignored) {}

        Map<BlockPos, Vec3> currentWaterlinePositions = new HashMap<>();
        List<BlockPos> frontWaterlineBlocks = new ArrayList<>();
        List<Vec3> bowSplashPositions = new ArrayList<>();

        if (!state.cachedHullBlocks.isEmpty()) {
            double maxWaterlineFwdProj = -Double.MAX_VALUE;

            for (BlockPos plotBlock : state.cachedHullBlocks) {
                Vec3 localCenter = Vec3.atCenterOf(plotBlock);
                Vec3 worldPos = (pose != null) ? pose.transformPosition(localCenter) : Sable.HELPER.projectOutOfSubLevel(level, localCenter);

                if (worldPos.y - (float) GerstnerOcean.getRestSurfaceHeight() < -2.0) continue;
                float waveY = GerstnerOcean.getVisualSurfaceHeight(level, (float) worldPos.x, (float) worldPos.z, gameTime, 1.0f);
                double deltaY = worldPos.y - waveY;

                // Block is at the waterline touching / cutting the waves
                if (deltaY >= -2.0 && deltaY <= 1.8) {
                    float factor = OceanEnvironment.getWaveFactor(level, worldPos.x, worldPos.z);
                    if (factor <= 0.02f) {
                        BlockPos fluidPos = BlockPos.containing(worldPos.x, waveY, worldPos.z);
                        boolean hasWater = level.getFluidState(fluidPos).is(FluidTags.WATER) || level.getFluidState(BlockPos.containing(worldPos)).is(FluidTags.WATER);
                        if (!hasWater) {
                            continue;
                        }
                    }

                    currentWaterlinePositions.put(plotBlock, worldPos);

                    Vec3 toBlock = worldPos.subtract(subLevelCenter);
                    double fwdProj = toBlock.x * fwdWorld.x + toBlock.z * fwdWorld.z;
                    if (fwdProj > maxWaterlineFwdProj) {
                        maxWaterlineFwdProj = fwdProj;
                    }
                }
            }

            // Isolate front prow blocks among those touching the waves:
            // STRICT FRONT GUARD: Must be in the forward region of the vessel (fwdProj >= 0.0)
            // and within the foremost 1.2m of the prow cutwater. The back/stern is 100% excluded.
            if (maxWaterlineFwdProj > 0.0) {
                double minFrontCutoff = Math.max(0.0, maxWaterlineFwdProj - 1.2);
                for (Map.Entry<BlockPos, Vec3> entry : currentWaterlinePositions.entrySet()) {
                    Vec3 worldPos = entry.getValue();
                    Vec3 toBlock = worldPos.subtract(subLevelCenter);
                    double fwdProj = toBlock.x * fwdWorld.x + toBlock.z * fwdWorld.z;
                    if (fwdProj >= minFrontCutoff) {
                        frontWaterlineBlocks.add(entry.getKey());
                        bowSplashPositions.add(worldPos);
                    }
                }
            }
        } else {
            // Fallback: perimeter edge of bounding box projected to wave surface
            List<Vec3> perimeter = generateFallbackPerimeter(bounds);
            int idx = 0;
            double maxFallbackProj = -Double.MAX_VALUE;
            List<Vec3> fallbackWaterline = new ArrayList<>();

            for (Vec3 pt : perimeter) {
                float waveY = GerstnerOcean.getVisualSurfaceHeight(level, (float) pt.x, (float) pt.z, gameTime, 1.0f);
                float factor = OceanEnvironment.getWaveFactor(level, pt.x, pt.z);
                if (factor <= 0.02f) {
                    BlockPos fluidPos = BlockPos.containing(pt.x, waveY, pt.z);
                    boolean hasWater = level.getFluidState(fluidPos).is(FluidTags.WATER) || level.getFluidState(BlockPos.containing(pt)).is(FluidTags.WATER);
                    if (!hasWater) {
                        continue;
                    }
                }

                Vec3 wavePt = new Vec3(pt.x, waveY, pt.z);
                fallbackWaterline.add(wavePt);
                BlockPos fakePos = new BlockPos(idx++, 0, 0);
                currentWaterlinePositions.put(fakePos, wavePt);

                Vec3 toPt = wavePt.subtract(subLevelCenter);
                double fwdProj = toPt.x * fwdWorld.x + toPt.z * fwdWorld.z;
                if (fwdProj > maxFallbackProj) {
                    maxFallbackProj = fwdProj;
                }
            }

            if (maxFallbackProj > 0.0) {
                double minFallbackCutoff = Math.max(0.0, maxFallbackProj - 1.2);
                for (Vec3 pt : fallbackWaterline) {
                    Vec3 toPt = pt.subtract(subLevelCenter);
                    double fwdProj = toPt.x * fwdWorld.x + toPt.z * fwdWorld.z;
                    if (fwdProj >= minFallbackCutoff) {
                        bowSplashPositions.add(pt);
                    }
                }
            }
        }

        // If NO blocks touch the waves (e.g. vessel is airborne or flying above waves)
        if (currentWaterlinePositions.isEmpty() && bowSplashPositions.isEmpty()) {
            state.touchingWater = false;
            state.prevWaterlinePositions.clear();
            return;
        }

        state.touchingWater = true;

        // 2. Spawn Bow Splash Particles cutting wave crests
        if (wakesEnabled) spawnBowSplashClouds(
                level,
                gameTime,
                pose,
                fwdWorld,
                horizSpeed,
                bounds,
                frontWaterlineBlocks,
                bowSplashPositions,
                state
        );

        // 3. Emit swept wake trails into Wakes simulation for moving waterline perimeter blocks
        if (wakesEnabled && wakeHandler != null) {
            int simY = (int) Math.round(seaLevel);
            float strength = (float) WakesConfig.GENERAL.initialStrength.get();

            List<WakeNode.Factory.Trail> sweptTrails = new ArrayList<>();
            for (Map.Entry<BlockPos, Vec3> entry : currentWaterlinePositions.entrySet()) {
                BlockPos plotBlock = entry.getKey();
                Vec3 prev = state.prevWaterlinePositions.get(plotBlock);
                if (prev == null) continue;

                Vec3 curr = entry.getValue();
                double distSq = (curr.x - prev.x) * (curr.x - prev.x) + (curr.z - prev.z) * (curr.z - prev.z);
                if (distSq >= MIN_TRAIL_SPEED * MIN_TRAIL_SPEED && distSq <= MAX_TRAIL_DISTANCE_SQ) {
                    sweptTrails.add(new WakeNode.Factory.Trail(prev.x, prev.z, curr.x, curr.z));
                }
            }

            if (!sweptTrails.isEmpty()) {
                double speed = Math.max(0.1, horizSpeed);
                try {
                    for (WakeNode node : WakeNode.Factory.thickNodeTrails(sweptTrails, simY, strength, speed, HULL_WAKE_WIDTH)) {
                        if (!HullInteriorQuery.isDryInterior(level, node.x + 0.5, node.y + 0.5, node.z + 0.5)) {
                            wakeHandler.insert(node);
                        }
                    }
                } catch (Throwable ignored) {}
            }
        }

        // Store positions for displacement on next tick
        state.prevWaterlinePositions = currentWaterlinePositions;
    }

    /**
     * Spawns concentrated Splash Cloud particles directly in front of the hull blocks that are touching the waves.
     * Meets all user requirements:
     * <ul>
     *   <li>Appears strictly on the FRONT of the vessel along its true longitudinal keel axis.</li>
     *   <li>Spawns exactly on front of the hull blocks currently contacting the dynamic wave surface.</li>
     *   <li>Highly concentrated with tight clustering (no wild scattering).</li>
     *   <li>Lifetime of 2 seconds (40 ticks) with smooth alpha fading.</li>
     *   <li>Zero velocity ensures isFromPaddles=true: NOT affected by wind, gravity, or air resistance.</li>
     *   <li>Continuously follows the Sable SubLevel as it moves, turns, pitches, and rolls through waves.</li>
     * </ul>
     */
    private static void spawnBowSplashClouds(
            ClientLevel level,
            long gameTime,
            Pose3dc pose,
            Vec3 fwdWorld,
            double horizSpeed,
            BoundingBox3dc bounds,
            List<BlockPos> frontWaterlineBlocks,
            List<Vec3> bowSplashPositions,
            SubLevelWakeState state
    ) {
        // Splash clouds ONLY appear when speed is at least 1.5 m/s!
        // When speed drops below 1.5 m/s, do not spawn new particles, but allow existing particles to fade out naturally.
        double effectiveSpeed = Math.max(horizSpeed, state.smoothedSpeed);
        if (effectiveSpeed < 1.5) {
            return;
        }

        try {
            if (!WakesConfig.APPEARANCE.spawnParticles.get()) return;
        } catch (Throwable ignored) {}

        double seaLevel = GerstnerOcean.getSeaLevel();
        if (bounds.minY() > seaLevel + 35.0 || bounds.maxY() < seaLevel - 35.0) return;

        if (bowSplashPositions.isEmpty() && frontWaterlineBlocks.isEmpty()) return;

        var particleEngine = Minecraft.getInstance().particleEngine;
        if (particleEngine == null) return;

        // Clean dead followers and trim oldest if list grows too large without blocking new spawns
        state.activeFollowers.removeIf(f -> !f.particle.isAlive());
        while (state.activeFollowers.size() > 1000) {
            BowSplashFollower oldest = state.activeFollowers.remove(0);
            if (oldest.particle.isAlive()) {
                oldest.particle.remove();
            }
        }

        RandomSource rand = level.random;
        final int PARTICLE_LIFETIME = 40; // 2 seconds = 40 ticks

        // Lateral perpendicular vector for realistic bow spray fan
        Vec3 lateralDir = new Vec3(-fwdWorld.z, 0, fwdWorld.x);

        // Speed in excess of 1.5 m/s threshold
        double extraSpeed = Math.max(0.0, effectiveSpeed - 1.5);

        // Density scaling: Starts at 3 particles at 1.5 m/s, adding ~3 particles per additional 1 m/s
        int spawnCount = (int) Math.round(3 + extraSpeed * 3.0);
        spawnCount = Math.clamp(spawnCount, 3, 32);

        // Size scaling: Small at 1.5 m/s (~1.2 - 1.5m), growing +0.75m per 1 m/s of speed
        float baseScale = (float) (1.2f + Math.min(3.8f, extraSpeed * 0.75));

        for (int s = 0; s < spawnCount; s++) {
            Vec3 basePos;
            if (!frontWaterlineBlocks.isEmpty()) {
                BlockPos block = frontWaterlineBlocks.get(rand.nextInt(frontWaterlineBlocks.size()));
                basePos = (pose != null)
                        ? pose.transformPosition(Vec3.atCenterOf(block))
                        : Sable.HELPER.projectOutOfSubLevel(level, Vec3.atCenterOf(block));
            } else {
                basePos = bowSplashPositions.get(rand.nextInt(bowSplashPositions.size()));
            }

            // Moved forward away from hull blocks (0.85 to 1.30m forward from block center)
            double forwardOffset = 0.85 + rand.nextDouble() * 0.45;
            // Lateral spray fan expands slightly with speed
            double maxLateral = 0.25 + Math.min(0.75, extraSpeed * 0.12);
            double sideOffset = (rand.nextDouble() - 0.5) * maxLateral;
            Vec3 inFront = basePos.add(fwdWorld.scale(forwardOffset)).add(lateralDir.scale(sideOffset));

            float waveY = GerstnerOcean.getVisualSurfaceHeight((float) inFront.x, (float) inFront.z, gameTime, 1.0f);
            double heightOffset = 0.20 + rand.nextDouble() * 0.16;
            double spawnY = waveY + heightOffset;
            Vec3 pos = new Vec3(inFront.x, spawnY, inFront.z);
            if (HullInteriorQuery.isDryInterior(level, pos.x, pos.y, pos.z)) continue;

            boolean overWater = OceanEnvironment.getWaveFactor(level, pos.x, pos.z) > 0.02f
                    || level.getFluidState(BlockPos.containing(pos.x, pos.y, pos.z)).is(FluidTags.WATER)
                    || level.getFluidState(BlockPos.containing(pos.x, waveY, pos.z)).is(FluidTags.WATER);
            if (!overWater) {
                continue;
            }

            // Spawn with zero velocity (0.0, 0.0, 0.0):
            // In SplashCloudParticle, xd == 0.0 sets isFromPaddles = true.
            // This disables wind drift, drag, and gravity while applying smooth alpha fade over full lifetime.
            Particle p = particleEngine.createParticle(
                    ModParticles.SPLASH_CLOUD.get(),
                    pos.x, pos.y, pos.z,
                    0.0, 0.0, 0.0
            );

            if (p != null) {
                p.setLifetime(PARTICLE_LIFETIME);
                if (p instanceof net.minecraft.client.particle.SingleQuadParticle sqp) {
                    sqp.scale(baseScale + rand.nextFloat() * 0.35f);
                }

                Vec3 localPlotPos = (pose != null) ? pose.transformPositionInverse(pos) : pos;

                state.activeFollowers.add(new BowSplashFollower(
                        p,
                        localPlotPos,
                        heightOffset,
                        pos.x, pos.y, pos.z,
                        PARTICLE_LIFETIME
                ));
            }
        }
    }

    /**
     * Scans and caches only perimeter hull edge blocks from the SubLevel's plot chunks.
     * Excludes interior blocks and bottom floor blocks so wakes and bow spray only outline the vessel's hull perimeter.
     */
    private static List<BlockPos> scanHullPerimeterBlocks(SubLevel subLevel, BoundingBox3i bounds) {
        if (subLevel == null || bounds == null || isEmpty(bounds)) return List.of();

        int spanX = bounds.maxX() - bounds.minX() + 1;
        int spanY = bounds.maxY() - bounds.minY() + 1;
        int spanZ = bounds.maxZ() - bounds.minZ() + 1;

        if (spanX <= 0 || spanY <= 0 || spanZ <= 0 || spanX > 300 || spanY > 150 || spanZ > 300) {
            return List.of();
        }

        LevelPlot plot = subLevel.getPlot();
        if (plot == null) return List.of();

        Map<ChunkPos, LevelChunk> chunkMap = new HashMap<>();
        for (PlotChunkHolder holder : plot.getLoadedChunks()) {
            if (holder != null && holder.getChunk() != null) {
                chunkMap.put(holder.getPos(), holder.getChunk());
            }
        }
        if (chunkMap.isEmpty()) return List.of();

        List<BlockPos> perimeterBlocks = new ArrayList<>();
        BlockPos.MutableBlockPos mutable = new BlockPos.MutableBlockPos();
        BlockPos.MutableBlockPos neighborPos = new BlockPos.MutableBlockPos();

        for (int y = bounds.minY(); y <= bounds.maxY(); y++) {
            for (int x = bounds.minX(); x <= bounds.maxX(); x++) {
                for (int z = bounds.minZ(); z <= bounds.maxZ(); z++) {
                    mutable.set(x, y, z);
                    if (!isSolidPlotBlock(chunkMap, mutable)) continue;

                    // An edge block must have at least one non-solid HORIZONTAL direct neighbor
                    boolean hasHorizontalEdge = false;
                    for (int[] offset : HORIZONTAL_NEIGHBORS) {
                        neighborPos.set(x + offset[0], y, z + offset[1]);
                        if (!isSolidPlotBlock(chunkMap, neighborPos)) {
                            hasHorizontalEdge = true;
                            break;
                        }
                    }

                    if (hasHorizontalEdge) {
                        perimeterBlocks.add(new BlockPos(x, y, z));
                    }
                }
            }
        }

        return perimeterBlocks;
    }

    private static boolean isSolidPlotBlock(Map<ChunkPos, LevelChunk> chunkMap, BlockPos pos) {
        ChunkPos cp = new ChunkPos(pos.getX() >> 4, pos.getZ() >> 4);
        LevelChunk chunk = chunkMap.get(cp);
        if (chunk == null) return false;

        if (pos.getY() < chunk.getMinBuildHeight() || pos.getY() >= chunk.getMaxBuildHeight()) {
            return false;
        }

        FluidState fluidState = chunk.getFluidState(pos);
        if (!fluidState.isEmpty()) return false;

        BlockState blockState = chunk.getBlockState(pos);
        return !blockState.isAir() && !blockState.getCollisionShape(chunk, pos).isEmpty();
    }

    public static boolean isSolidHullBlock(Level level, BlockPos pos) {
        if (level == null) return false;
        FluidState fluidState = level.getFluidState(pos);
        if (!fluidState.isEmpty()) return false;

        BlockState blockState = level.getBlockState(pos);
        return !blockState.isAir() && !blockState.getCollisionShape(level, pos).isEmpty();
    }

    private static List<Vec3> generateFallbackPerimeter(BoundingBox3dc bounds) {
        double minX = bounds.minX(), maxX = bounds.maxX();
        double minZ = bounds.minZ(), maxZ = bounds.maxZ();
        double bottomY = bounds.minY();
        double spanX = maxX - minX;
        double spanZ = maxZ - minZ;
        if (spanX < 0.5 || spanZ < 0.5 || spanX > 500.0 || spanZ > 500.0) return List.of();

        int countX = Math.max(3, (int) Math.ceil(spanX / 1.5) + 1);
        int countZ = Math.max(3, (int) Math.ceil(spanZ / 1.5) + 1);
        List<Vec3> perimeter = new ArrayList<>(countX * 2 + countZ * 2);

        for (int ix = 0; ix < countX; ix++) {
            double fx = (double) ix / (countX - 1);
            double px = minX + fx * spanX;
            perimeter.add(new Vec3(px, bottomY, minZ));
            perimeter.add(new Vec3(px, bottomY, maxZ));
        }
        for (int iz = 1; iz < countZ - 1; iz++) {
            double fz = (double) iz / (countZ - 1);
            double pz = minZ + fz * spanZ;
            perimeter.add(new Vec3(minX, bottomY, pz));
            perimeter.add(new Vec3(maxX, bottomY, pz));
        }
        return perimeter;
    }

    private static boolean isEmpty(BoundingBox3ic bounds) {
        return bounds == null || bounds.minX() > bounds.maxX() || bounds.minY() > bounds.maxY() || bounds.minZ() > bounds.maxZ();
    }

    private static BoundingBox3i computeLoadedPlotBounds(SubLevel subLevel) {
        LevelPlot plot = subLevel.getPlot();
        if (plot == null) return null;

        BoundingBox3ic plotBounds = plot.getBoundingBox();
        if (!isEmpty(plotBounds)) {
            return new BoundingBox3i(plotBounds);
        }

        BoundingBox3i bounds = null;
        BoundingBox3i chunkBounds = new BoundingBox3i();
        for (PlotChunkHolder chunk : plot.getLoadedChunks()) {
            BoundingBox3ic chunkLocalBounds = chunk.getBoundingBox();
            if (chunkLocalBounds == null) continue;

            ChunkPos chunkPos = chunk.getPos();
            chunkLocalBounds.move(chunkPos.getMinBlockX(), 0, chunkPos.getMinBlockZ(), chunkBounds);
            if (bounds == null) {
                bounds = new BoundingBox3i(chunkBounds);
            } else {
                bounds.expandTo(chunkBounds, bounds);
            }
        }
        return bounds;
    }

    private static long computeLoadedPlotSignature(SubLevel subLevel) {
        long signature = 1125899906842597L;
        LevelPlot plot = subLevel.getPlot();
        if (plot == null) return signature;

        BoundingBox3ic plotBounds = plot.getBoundingBox();
        if (!isEmpty(plotBounds)) {
            signature = signature * 31L + plotBounds.minX();
            signature = signature * 31L + plotBounds.minY();
            signature = signature * 31L + plotBounds.minZ();
            signature = signature * 31L + plotBounds.maxX();
            signature = signature * 31L + plotBounds.maxY();
            signature = signature * 31L + plotBounds.maxZ();
        }

        for (PlotChunkHolder chunk : plot.getLoadedChunks()) {
            ChunkPos chunkPos = chunk.getPos();
            signature = signature * 31L + chunkPos.x;
            signature = signature * 31L + chunkPos.z;

            BoundingBox3ic bounds = chunk.getBoundingBox();
            if (bounds == null) {
                signature = signature * 31L - 1L;
                continue;
            }

            signature = signature * 31L + bounds.minX();
            signature = signature * 31L + bounds.minY();
            signature = signature * 31L + bounds.minZ();
            signature = signature * 31L + bounds.maxX();
            signature = signature * 31L + bounds.maxY();
            signature = signature * 31L + bounds.maxZ();
        }
        return signature;
    }

    private static void pruneStaleStates(long gameTime) {
        WAKE_STATES.values().removeIf(state -> gameTime - state.lastSeenTime > STATE_PRUNE_AGE);
    }
}
