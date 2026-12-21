package com.toin.piratesableseas.compat.aeronautics;

import com.mojang.logging.LogUtils;
import com.toin.piratesableseas.flood.FloodBuoyancyMath;
import com.toin.piratesableseas.flood.ShipFloodManager;
import com.toin.piratesableseas.hull.HullInteriorManager;
import com.toin.piratesableseas.hull.HullInteriorQuery;
import com.toin.piratesableseas.ocean.GerstnerOcean;
import com.toin.piratesableseas.ocean.OceanCurrents;
import com.toin.piratesableseas.ocean.OceanEnvironment;
import com.toin.piratesableseas.ocean.ReturnCurrentMath;
import com.toin.piratesableseas.ocean.WaveVec3;
import com.toin.piratesableseas.registry.ModBlocks;
import net.minecraft.core.BlockPos;
import net.minecraft.tags.FluidTags;
import net.minecraft.util.Mth;
import net.minecraft.world.level.material.FluidState;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.Vec3;
import org.joml.Quaterniond;
import org.joml.Matrix3dc;
import org.joml.Vector3d;
import org.joml.Vector3dc;
import org.slf4j.Logger;

import java.lang.reflect.Field;
import java.lang.reflect.Method;
import java.util.*;
import java.util.concurrent.ConcurrentHashMap;

/**
 * High-performance hydrodynamic simulation handler for Create: Aeronautics and Sable SubLevels.
 * <p>
 * Binds dynamically via reflection to Sable to ensure 100% compile-time decoupling while
 * providing realistic, crash-safe ship physics:
 * <ul>
 *   <li>Archimedean buoyant flotation balancing Rapier gravity at target waterline equilibrium.</li>
 *   <li>Symmetric, coordinate-aligned wave slope alignment for realistic ship pitching and rolling.</li>
 *   <li>Orbital wave flow drag pushing ships along sea swells (surge, sway, drift).</li>
 *   <li>Critical vertical heave and rotational damping eliminating trampoline launches or oscillations.</li>
 *   <li>Dissipative wave impact damping without upward catapulting.</li>
 *   <li>Thread-safe SubLevel collection access preventing server freeze or recursive ticking.</li>
 * </ul>
 */
public final class SableSubLevelHandler {

    private static final Logger LOGGER = LogUtils.getLogger();

    private static final double GRAVITY = 9.81;
    public static final double ASCENDING_DETACH_ANGLE_DEG = 75.0;  // Exception 2: Unclimbable vertical wave walls
    public static final double DESCENDING_DETACH_ANGLE_DEG = 30.0; // Exception 1: Steep descending slopes trigger ballistic detachment
    public static final double HIGH_SPEED_DESCENT_DETACH_THRESHOLD = 17.0; // Rule 3: Speed threshold (m/s) above which descent adherence is suppressed entirely

    private static boolean initialized = false;
    private static boolean sableAvailable = false;

    // Reflection classes
    private static Class<?> subLevelContainerClass = null;
    private static Class<?> serverSubLevelContainerClass = null;
    private static Class<?> serverSubLevelClass = null;
    private static Class<?> subLevelClass = null;
    private static Class<?> rigidBodyHandleClass = null;
    private static Class<?> physicsPipelineBodyClass = null;

    // Cached reflection methods
    private static java.lang.invoke.MethodHandle serverContainerMethod = null;
    private static Method clientContainerMethod = null;
    private static Method handleOfSubLevelMethod = null;
    private static Method handleOfLevelBodyMethod = null;
    private static Method handleIsValidMethod = null;
    private static Method handleApplyImpulseMethod = null;
    private static Method handleAddVelocityMethod = null;
    private static Method handleGetLinVelMethod = null;
    private static Method handleGetAngVelMethod = null;
    // Both sides override getAllSubLevels. A Method from one sibling cannot
    // be invoked on the other in an integrated game. Cache access, never membership.
    private static final ClassValue<Method> SUBLEVEL_LIST = new ClassValue<>() {
        @Override protected Method computeValue(Class<?> type) {
            for (String name : new String[]{"getAllSubLevels", "subLevels"}) {
                try {
                    return type.getMethod(name);
                } catch (NoSuchMethodException ignored) {}
            }
            return null;
        }
    };
    private static Method getLastNetworkedStoppedMethod = null;
    private static Method getQueuedForceGroupsMethod = null;
    private static Field subLevelsArrayField = null;
    private static Field activeTicketsField = null;
    private static Field allSubLevelsField = null;

    // Dynamics state per sublevel to track external forces and 2-second idle activation delay for ocean currents
    public static final class SubLevelDynamicsState {
        public Vector3d lastLinVel = null;
        public WaveVec3 lastWaveForce = null;
        public long lastOtherForceTick = -1L;
    }

    private static final Map<Object, SubLevelDynamicsState> dynamicsState = new ConcurrentHashMap<>();

    // Tracking set for logging active ships once
    private static final Set<Object> loggedShips = Collections.newSetFromMap(new WeakHashMap<>());

    // Cached hull contact points per sublevel
    private static final Map<Object, CachedHullData> hullCache = new ConcurrentHashMap<>();

    // Motion tracking and per-tick deduplication for client sublevel wakes
    private static final Map<Object, Vector3d> lastClientPositions = new WeakHashMap<>();
    private static final Map<Object, Long> lastProcessedClientTick = new WeakHashMap<>();


    public static class DynamicHullPoint {
        final double localX;
        final double localY;
        final double localZ;
        final double areaWeight;
        final double normLocalX;
        final double normLocalY;
        final double normLocalZ;
        final boolean isBowRegion;

        double lastWaveY = Double.NaN;
        long lastSampleTick = -1;
        double adherenceFactor = 1.0;
        boolean detached = false;
        double prevWorldX = Double.NaN;
        double prevWorldZ = Double.NaN;

        public DynamicHullPoint(
                double localX, double localY, double localZ, double areaWeight,
                double normLocalX, double normLocalY, double normLocalZ, boolean isBowRegion
        ) {
            this.localX = localX;
            this.localY = localY;
            this.localZ = localZ;
            this.areaWeight = areaWeight;
            this.normLocalX = normLocalX;
            this.normLocalY = normLocalY;
            this.normLocalZ = normLocalZ;
            this.isBowRegion = isBowRegion;
        }

        public DynamicHullPoint withWeight(double newAreaWeight) {
            DynamicHullPoint p = new DynamicHullPoint(
                    localX, localY, localZ, newAreaWeight,
                    normLocalX, normLocalY, normLocalZ, isBowRegion
            );
            p.lastWaveY = this.lastWaveY;
            p.lastSampleTick = this.lastSampleTick;
            p.adherenceFactor = this.adherenceFactor;
            p.detached = this.detached;
            p.prevWorldX = this.prevWorldX;
            p.prevWorldZ = this.prevWorldZ;
            return p;
        }
    }

    private record CachedHullData(
            List<DynamicHullPoint> points,
            double spanX,
            double spanY,
            double spanZ,
            double defaultDraft,
            Vector3d comPlot,
            double bMinX,
            double bMaxX,
            double bMinZ,
            double bMaxZ,
            boolean isFallback,
            long createdTick
    ) {
        boolean shouldRefresh(long currentTick) {
            return this.isFallback ? (currentTick - createdTick > 10) : (currentTick - createdTick > 60);
        }
    }

    private SableSubLevelHandler() {
    }

    /**
     * Initializes reflection bindings for Sable and Create: Aeronautics.
     */
    public static synchronized void init() {
        if (initialized) return;

        try {
            ClassLoader cl = SableSubLevelHandler.class.getClassLoader();
            subLevelContainerClass = Class.forName("dev.ryanhcode.sable.api.sublevel.SubLevelContainer", false, cl);
            try {
                serverSubLevelContainerClass = Class.forName("dev.ryanhcode.sable.api.sublevel.ServerSubLevelContainer", false, cl);
            } catch (Throwable ignored) {}
            serverSubLevelClass = Class.forName("dev.ryanhcode.sable.sublevel.ServerSubLevel", false, cl);
            subLevelClass = Class.forName("dev.ryanhcode.sable.sublevel.SubLevel", false, cl);
            rigidBodyHandleClass = Class.forName("dev.ryanhcode.sable.api.physics.handle.RigidBodyHandle", false, cl);
            try {
                physicsPipelineBodyClass = Class.forName("dev.ryanhcode.sable.api.physics.PhysicsPipelineBody", false, cl);
            } catch (Throwable ignored) {}

            // 1. Look for SubLevelContainer.getContainer(ServerLevel)
            // Class.getMethod resolves every overload, including ClientLevel on a dedicated server.
            Class<?> serverContainer = Class.forName("dev.ryanhcode.sable.api.sublevel.ServerSubLevelContainer", false, cl);
            serverContainerMethod = java.lang.invoke.MethodHandles.publicLookup().findStatic(subLevelContainerClass, "getContainer",
                    java.lang.invoke.MethodType.methodType(serverContainer, ServerLevel.class));

            // 2. Look for SubLevelContainer.getContainer(ClientLevel)
            if (net.neoforged.fml.loading.FMLEnvironment.dist == net.neoforged.api.distmarker.Dist.CLIENT) try {
                clientContainerMethod = subLevelContainerClass.getMethod("getContainer", net.minecraft.client.multiplayer.ClientLevel.class);
            } catch (Throwable t) {
                for (Method m : subLevelContainerClass.getMethods()) {
                    if (m.getName().equals("getContainer") && m.getParameterCount() == 1) {
                        Class<?> p = m.getParameterTypes()[0];
                        if (p.getName().contains("Client")) {
                            clientContainerMethod = m;
                            break;
                        }
                    }
                }
            }

            // 3. RigidBodyHandle.of(ServerSubLevel)
            try {
                handleOfSubLevelMethod = rigidBodyHandleClass.getMethod("of", serverSubLevelClass);
            } catch (Throwable t) {
                for (Method m : rigidBodyHandleClass.getMethods()) {
                    if (m.getName().equals("of") && m.getParameterCount() == 1) {
                        handleOfSubLevelMethod = m;
                        break;
                    }
                }
            }

            // 4. RigidBodyHandle.of(ServerLevel, PhysicsPipelineBody)
            if (physicsPipelineBodyClass != null) {
                try {
                    handleOfLevelBodyMethod = rigidBodyHandleClass.getMethod("of", ServerLevel.class, physicsPipelineBodyClass);
                } catch (Throwable ignored) {}
            }

            // 5. RigidBodyHandle operational methods
            for (Method m : rigidBodyHandleClass.getMethods()) {
                String name = m.getName();
                if (name.equals("isValid") && m.getParameterCount() == 0) {
                    handleIsValidMethod = m;
                } else if (name.equals("applyLinearAndAngularImpulse") && (m.getParameterCount() == 3 || (m.getParameterCount() == 2 && handleApplyImpulseMethod == null))) {
                    handleApplyImpulseMethod = m;
                } else if (name.equals("addLinearAndAngularVelocity") && m.getParameterCount() == 2) {
                    handleAddVelocityMethod = m;
                } else if (name.equals("getLinearVelocity") && m.getParameterCount() == 1) {
                    handleGetLinVelMethod = m;
                } else if (name.equals("getAngularVelocity") && m.getParameterCount() == 1) {
                    handleGetAngVelMethod = m;
                }
            }

            sableAvailable = true;
            initialized = true;
            LOGGER.info("[SableSeas] Successfully linked to Sable SubLevel physics subsystem! (serverContainer: {}, clientContainer: {}, handleOf: {}, addVelocity: {}, applyImpulse: {})",
                    serverContainerMethod != null ? "getContainer" : "null",
                    clientContainerMethod != null ? clientContainerMethod.getName() : "null",
                    handleOfSubLevelMethod != null ? handleOfSubLevelMethod.getName() : "null",
                    handleAddVelocityMethod != null ? handleAddVelocityMethod.getName() : "null",
                    handleApplyImpulseMethod != null ? handleApplyImpulseMethod.getName() : "null");
        } catch (ClassNotFoundException e) {
            // Sable is not installed
            sableAvailable = false;
            initialized = true;
            LOGGER.info("[SableSeas] Sable mod not detected; operating in standalone mode.");
        } catch (Throwable t) {
            LOGGER.warn("[SableSeas] Warning initializing Sable reflection hooks: {}", t.getMessage());
            sableAvailable = false;
            initialized = true;
        }
    }

    /**
     * Server level tick driver. Evaluates and applies hydrodynamics to all active sublevels.
     */
    public static void onServerLevelTick(ServerLevel level) {
        if (level != null && level.getGameTime() % 200 == 0) HullInteriorManager.cleanup(level);
        if (!initialized) {
            init();
        }
        if (level != null && sableAvailable) refreshInteriorQuery(level, serverContainerMethod);
        if (!sableAvailable || level == null || level.dimension() != Level.OVERWORLD) return;

        // Periodic cache eviction for removed sublevels
        if (level.getGameTime() % 100 == 0) {
            hullCache.keySet().removeIf(SableSubLevelHandler::isRemoved);
            dynamicsState.keySet().removeIf(SableSubLevelHandler::isRemoved);
        }

        try {
            processSubLevels(level, 1.0 / 20.0);
        } catch (Throwable t) {
            LOGGER.warn("[SableSeas] Error in processSubLevels: {}", t.getMessage());
        }
    }

    /**
     * Finds and iterates over all active SubLevels in the level's SubLevelContainer.
     */
    private static void processSubLevels(ServerLevel level, double deltaTime) {
        if (serverContainerMethod == null) return;

        try {
            Object container = serverContainerMethod.invoke(level);
            if (container == null) return;

            List<Object> subLevels = getAllSubLevels(container);
            if (subLevels.isEmpty()) return;

            long gameTime = level.getGameTime();

            for (Object subLevel : subLevels) {
                if (subLevel == null) continue;
                var hydrostatics = ShipFloodManager.tick(level, subLevel, gameTime);
                simulateSubLevelHydrodynamics(level, subLevel, gameTime, deltaTime, hydrostatics);
            }
        } catch (Throwable t) {
            LOGGER.warn("[SableSeas] Error in processSubLevels loop: {}", t.getMessage());
        }
    }

    /**
     * Direct per-sublevel client ticker called by Wakes' SubLevelTickMixin or Sable events.
     */
    @net.neoforged.api.distmarker.OnlyIn(net.neoforged.api.distmarker.Dist.CLIENT)
    public static void onSubLevelClientTick(Object subLevel) {
        if (!initialized) {
            init();
        }
        if (!sableAvailable || subLevel == null) return;
        net.minecraft.client.Minecraft mc = net.minecraft.client.Minecraft.getInstance();
        if (mc.level != null) {
            if (subLevel instanceof dev.ryanhcode.sable.sublevel.SubLevel sl) {
                SableClientWakeHelper.tickClientSubLevel(sl, mc.level, mc.level.getGameTime());
            } else {
                processClientSubLevel(subLevel, mc.level, mc.level.getGameTime());
            }
        }
    }

    /**
     * Client level tick driver. Keeps ship wakes, foam, and water deformation smoothly synchronized on the client.
     */
    @net.neoforged.api.distmarker.OnlyIn(net.neoforged.api.distmarker.Dist.CLIENT)
    public static void onClientTick(net.minecraft.client.multiplayer.ClientLevel level) {
        if (level != null && level.getGameTime() % 200 == 0) HullInteriorManager.cleanup(level);
        if (!initialized) {
            init();
        }
        if (level != null && sableAvailable) refreshInteriorQuery(level, clientContainerMethod);
        if (!sableAvailable || level == null || level.dimension() != Level.OVERWORLD) return;
        if (clientContainerMethod == null) return;

        try {
            Object container = clientContainerMethod.invoke(null, level);
            if (container == null) return;

            List<Object> subLevels = getAllSubLevels(container);
            if (subLevels.isEmpty()) return;

            long gameTime = level.getGameTime();

            for (Object subLevel : subLevels) {
                if (subLevel instanceof dev.ryanhcode.sable.sublevel.SubLevel sl) {
                    SableClientWakeHelper.tickClientSubLevel(sl, level, gameTime);
                } else {
                    processClientSubLevel(subLevel, level, gameTime);
                }
            }
        } catch (Throwable t) {
            LOGGER.warn("[SableSeas] Error in onClientTick: {}", t.getMessage());
        }
    }

    /** Active client sublevels, using the same container lookup as the wake renderer. */
    @net.neoforged.api.distmarker.OnlyIn(net.neoforged.api.distmarker.Dist.CLIENT)
    public static List<Object> getClientSubLevels(net.minecraft.client.multiplayer.ClientLevel level) {
        if (!initialized) init();
        if (!sableAvailable || level == null || clientContainerMethod == null) return Collections.emptyList();
        try {
            return getAllSubLevels(clientContainerMethod.invoke(null, level));
        } catch (Throwable ignored) {
            return Collections.emptyList();
        }
    }

    /**
     * Processes client hydrodynamics, visual wakes, splash particles, and Wakes mod node injection for a single SubLevel.
     */
    @net.neoforged.api.distmarker.OnlyIn(net.neoforged.api.distmarker.Dist.CLIENT)
    public static void processClientSubLevel(Object subLevel, net.minecraft.client.multiplayer.ClientLevel level, long gameTime) {
        if (subLevel == null || isRemoved(subLevel) || level == null || level.dimension() != Level.OVERWORLD) return;

        if (subLevel instanceof dev.ryanhcode.sable.sublevel.SubLevel sl) {
            SableClientWakeHelper.tickClientSubLevel(sl, level, gameTime);
            return;
        }

        // Deduplication guard: ensure each sublevel is only processed once per client tick
        Long lastTick = lastProcessedClientTick.get(subLevel);
        if (lastTick != null && lastTick == gameTime) {
            return;
        }
        lastProcessedClientTick.put(subLevel, gameTime);

        if (!isNearWater(subLevel, level, level.getSeaLevel())) {
            return;
        }

        Object pose = getPose(subLevel);
        if (pose == null) return;

        Vector3d pos = getPositionFromPose(pose);
        Quaterniond rot = getOrientationFromPose(pose);
        if (pos == null || rot == null) return;

        CachedHullData hullData = hullCache.get(subLevel);
        if (hullData == null || hullData.shouldRefresh(gameTime)) {
            hullData = generateHullData(subLevel, hullData, gameTime);
            hullCache.put(subLevel, hullData);
        }
        if (hullData == null) return;

        Vector3d linVel = new Vector3d();
        Vector3d angVel = new Vector3d();
        readSubLevelVelocities(subLevel, linVel, angVel);

        // Derive velocity from position delta across consecutive client ticks for 100% reliable motion detection
        Vector3d prevClientPos = lastClientPositions.get(subLevel);
        if (prevClientPos != null) {
            double dt = 1.0 / 20.0;
            double vx = (pos.x - prevClientPos.x) / dt;
            double vy = (pos.y - prevClientPos.y) / dt;
            double vz = (pos.z - prevClientPos.z) / dt;
            double speedFromPosSq = vx * vx + vz * vz;
            if (speedFromPosSq > (linVel.x * linVel.x + linVel.z * linVel.z)) {
                linVel.set(vx, vy, vz);
            }
        }
        lastClientPositions.put(subLevel, new Vector3d(pos));

        double[][] rMat = quaternionToMatrix(rot);
        boolean lengthIsZ = hullData.spanZ() >= hullData.spanX();
        double hl = Math.max(1.5, (lengthIsZ ? hullData.spanZ() : hullData.spanX()) * 0.5);
        double hb = Math.max(1.0, (lengthIsZ ? hullData.spanX() : hullData.spanZ()) * 0.5);

        WaveVec3 localHeading = lengthIsZ ? new WaveVec3(0.0, 0.0, 1.0) : new WaveVec3(1.0, 0.0, 0.0);
        WaveVec3 shipHeading = transformVector(rMat, localHeading);

        double horizSpeedSq = linVel.x * linVel.x + linVel.z * linVel.z;
        if (horizSpeedSq > 0.002) {
            double dot = linVel.x * shipHeading.x() + linVel.z * shipHeading.z();
            if (dot < 0.0) {
                shipHeading = shipHeading.scale(-1.0);
            }
        }

        double hLen = Math.hypot(shipHeading.x(), shipHeading.z());
        double hx = (hLen > 1e-4) ? (shipHeading.x() / hLen) : 0.0;
        double hz = (hLen > 1e-4) ? (shipHeading.z() / hLen) : 1.0;
        // Non-Sable sublevels: clean position tracking
        for (DynamicHullPoint hp : hullData.points()) {
            WaveVec3 rLocal = new WaveVec3(hp.localX, hp.localY, hp.localZ);
            WaveVec3 rWorld = transformVector(rMat, rLocal);
            WaveVec3 worldPoint = new WaveVec3(pos.x, pos.y, pos.z).add(rWorld);

            float waveY = GerstnerOcean.getVisualSurfaceHeight(level, worldPoint.x(), worldPoint.z(), gameTime, 0.0f);
            double immersion = waveY - worldPoint.y();
            if (Math.abs(immersion) <= 0.85) {
                hp.prevWorldX = worldPoint.x();
                hp.prevWorldZ = worldPoint.z();
            } else {
                hp.prevWorldX = Double.NaN;
                hp.prevWorldZ = Double.NaN;
            }
        }
    }

    /**
     * Robustly collects all active sub-levels from SubLevelContainer without dangerous method invocations.
     * Uses direct fast path and scans declared fields across class hierarchy (Maps, Collections, Arrays).
     */
    static List<Object> getAllSubLevels(Object container) {
        List<Object> result = new ArrayList<>();
        if (container == null) return result;

        // 1. Direct lock-free query: SubLevelContainer.getAllSubLevels() / subLevels()
        try {
            Method list = SUBLEVEL_LIST.get(container.getClass());
            if (list != null) {
                Object directVal = list.invoke(container);
                if (directVal instanceof Collection<?> col) {
                    if (col.isEmpty()) return result;
                    for (Object elem : col.toArray()) {
                        if (elem != null && isSubLevelInstance(elem)) {
                            result.add(elem);
                        }
                    }
                    if (!result.isEmpty()) return result;
                } else if (directVal instanceof Object[] elements) {
                    if (elements.length == 0) return result;
                    for (Object elem : elements) {
                        if (elem != null && isSubLevelInstance(elem)) {
                            result.add(elem);
                        }
                    }
                    if (!result.isEmpty()) return result;
                }
            }
        } catch (Throwable ignored) {}

        // 2. Direct field inspection of 'subLevels' array (SubLevel[] in SubLevelContainer)
        try {
            if (subLevelsArrayField == null) {
                Class<?> c = container.getClass();
                while (c != null && c != Object.class) {
                    try {
                        Field f = c.getDeclaredField("subLevels");
                        f.setAccessible(true);
                        subLevelsArrayField = f;
                        break;
                    } catch (Throwable ignored) {}
                    c = c.getSuperclass();
                }
            }
            if (subLevelsArrayField != null) {
                Object arr = subLevelsArrayField.get(container);
                if (arr instanceof Object[] elements) {
                    for (Object elem : elements) {
                        if (elem != null && isSubLevelInstance(elem)) {
                            result.add(elem);
                        }
                    }
                    if (!result.isEmpty()) return result;
                }
            }
        } catch (Throwable ignored) {}

        // 3. Fallback: inspect 'activeTickets' map keys (ServerSubLevelContainer)
        try {
            if (activeTicketsField == null) {
                Class<?> c = container.getClass();
                while (c != null && c != Object.class) {
                    try {
                        Field f = c.getDeclaredField("activeTickets");
                        f.setAccessible(true);
                        activeTicketsField = f;
                        break;
                    } catch (Throwable ignored) {}
                    c = c.getSuperclass();
                }
            }
            if (activeTicketsField != null) {
                Object mapVal = activeTicketsField.get(container);
                if (mapVal instanceof Map<?, ?> map && !map.isEmpty()) {
                    for (Object key : map.keySet()) {
                        if (key != null && isSubLevelInstance(key)) {
                            result.add(key);
                        }
                    }
                    if (!result.isEmpty()) return result;
                }
            }
        } catch (Throwable ignored) {}

        // 4. Fallback: direct allSubLevels field inspection (lock-free array snapshot)
        try {
            if (allSubLevelsField == null) {
                Class<?> c = container.getClass();
                while (c != null && c != Object.class) {
                    try {
                        Field f = c.getDeclaredField("allSubLevels");
                        f.setAccessible(true);
                        allSubLevelsField = f;
                        break;
                    } catch (Throwable ignored) {}
                    c = c.getSuperclass();
                }
            }
            if (allSubLevelsField != null) {
                Object val = allSubLevelsField.get(container);
                if (val instanceof Collection<?> col && !col.isEmpty()) {
                    for (Object elem : col.toArray()) {
                        if (elem != null && isSubLevelInstance(elem)) {
                            result.add(elem);
                        }
                    }
                    if (!result.isEmpty()) return result;
                }
            }
        } catch (Throwable ignored) {}

        return result;
    }

    private static boolean isSubLevelInstance(Object obj) {
        if (obj == null) return false;
        if (subLevelClass != null && subLevelClass.isInstance(obj)) return true;
        if (serverSubLevelClass != null && serverSubLevelClass.isInstance(obj)) return true;
        String name = obj.getClass().getName();
        return name.contains("SubLevel") || name.contains("sublevel");
    }

    /**
     * Evaluates buoyancy, symmetric pitch/roll torques, wave orbital push, and damping for a single SubLevel,
     * and safely applies impulses to Rapier without mutating Pose coordinates.
     */
    private static void simulateSubLevelHydrodynamics(
            ServerLevel level,
            Object subLevel,
            long gameTime,
            double deltaTime,
            FloodBuoyancyMath.Hydrostatics hydrostatics
    ) {
        try {
            // Guard: Check if sublevel is already marked removed / dismantled
            if (isRemoved(subLevel)) {
                hullCache.remove(subLevel);
                dynamicsState.remove(subLevel);
                return;
            }

            // Spatial filter: airships high in the sky or deep underground skip hydrodynamics immediately
            if (!isNearWater(subLevel, level, level.getSeaLevel())) {
                return;
            }

            // A detached anchor is a dense individual object, not a floating hull.
            if (isDetachedAnchorHead(level, subLevel)) return;

            // 1. Obtain current Pose: position & orientation quaternion
            Object pose = getPose(subLevel);
            if (pose == null) return;

            Vector3d pos = getPositionFromPose(pose);
            Quaterniond rot = getOrientationFromPose(pose);
            if (pos == null || rot == null) return;

            // 2. Obtain and validate RigidBodyHandle
            Object handle = getRigidBodyHandle(subLevel, level);
            if (handle == null || !isHandleValid(handle)) {
                return;
            }

            // 3. Query current velocities directly from Rapier physics engine
            Vector3d linVel = new Vector3d();
            Vector3d angVel = new Vector3d();
            getVelocities(handle, subLevel, linVel, angVel);

            // 4. Query or generate cached hull contact grid relative to Center of Mass
            CachedHullData hullData = hullCache.get(subLevel);
            if (hullData == null || hullData.shouldRefresh(gameTime)) {
                hullData = generateHullData(subLevel, hullData, gameTime);
                hullCache.put(subLevel, hullData);
            }
            if (hullData == null || hullData.points().isEmpty()) return;

            // 5. Total mass from Sable MassTracker
            double mass = getMass(subLevel);
            if (mass <= 0.0 || Double.isNaN(mass)) return;

            if (loggedShips.add(subLevel)) {
                LOGGER.info("[SableSeas] Active Sable ship linked to ocean hydrodynamics: {} (mass: {} kg, bounds: {}x{}x{})",
                        subLevel.getClass().getSimpleName(), mass,
                        String.format(java.util.Locale.ROOT, "%.1f", hullData.spanX()),
                        String.format(java.util.Locale.ROOT, "%.1f", hullData.spanY()),
                        String.format(java.util.Locale.ROOT, "%.1f", hullData.spanZ()));
            }

            // 6. Convert quaternion orientation to 3x3 rotation matrix
            double[][] rMat = quaternionToMatrix(rot);

            WaveVec3 comWorld = new WaveVec3(pos.x, pos.y, pos.z);
            WaveVec3 vLin = new WaveVec3(linVel.x, linVel.y, linVel.z);
            WaveVec3 vAng = new WaveVec3(angVel.x, angVel.y, angVel.z);

            // Register Sable ship in WakeManager (provides dynamic wake when moving & water deformation whether moving or not)
            boolean lengthIsZ = hullData.spanZ() >= hullData.spanX();
            double hl = Math.max(1.5, (lengthIsZ ? hullData.spanZ() : hullData.spanX()) * 0.5);
            double hb = Math.max(1.0, (lengthIsZ ? hullData.spanX() : hullData.spanZ()) * 0.5);

            WaveVec3 localHeading = lengthIsZ ? new WaveVec3(0.0, 0.0, 1.0) : new WaveVec3(1.0, 0.0, 0.0);
            WaveVec3 shipHeading = transformVector(rMat, localHeading);

            double horizSpeedSq = linVel.x * linVel.x + linVel.z * linVel.z;
            if (horizSpeedSq > 0.01) {
                double dot = linVel.x * shipHeading.x() + linVel.z * shipHeading.z();
                if (dot < 0.0) {
                    shipHeading = shipHeading.scale(-1.0);
                }
            }

            // 7. Multi-point hydrodynamic integration loop
            double d0 = Math.max(0.5, hullData.defaultDraft());
            double sumImmersionWeight = 0.0;
            double sumAdhereImmersionWeight = 0.0;
            double sumWaveVel = 0.0;
            double sumWaveVelWeight = 0.0;
            WaveVec3 netForce = WaveVec3.ZERO;
            WaveVec3 netTorque = WaveVec3.ZERO;
            WaveVec3 groundTruthWaveNormal = WaveVec3.ZERO;
            double shipSpeed = vLin.length();
            SubLevelDynamicsState dynamics = dynamicsState.computeIfAbsent(subLevel, k -> new SubLevelDynamicsState());
            if (dynamics.lastOtherForceTick < 0L) {
                dynamics.lastOtherForceTick = gameTime - 40L;
            }

            // Calculation: Check if other force than waves force is pushing the Sable sublevel
            boolean otherForcePushing = false;
            if (!isSubLevelStopped(subLevel)) {
                if (hasActiveQueuedForces(subLevel)) {
                    otherForcePushing = true;
                } else if (dynamics.lastLinVel != null && dynamics.lastWaveForce != null) {
                    double otherAcc = calculateOtherAcceleration(
                            vLin.x(), vLin.z(),
                            dynamics.lastLinVel.x, dynamics.lastLinVel.z,
                            deltaTime,
                            dynamics.lastWaveForce.x(), dynamics.lastWaveForce.z(),
                            mass
                    );
                    if (otherAcc > 0.40) {
                        otherForcePushing = true;
                    }
                }
            }

            if (otherForcePushing) {
                dynamics.lastOtherForceTick = gameTime;
            }

            // If no other force than waves is pushing, the current will work after 2 seconds (40 ticks at 20 tps)
            long idleDurationTicks = gameTime - dynamics.lastOtherForceTick;
            boolean currentWorks = !otherForcePushing && (idleDurationTicks >= 40L) && OceanCurrents.isEnabled();

            long seed = GerstnerOcean.getConfig().seed();
            float comWaveFactor = OceanEnvironment.getWaveFactor(level, comWorld.x(), comWorld.z());
            OceanCurrents.Current comCurrent = currentWorks
                    ? OceanCurrents.sampleWithShore(seed, comWorld.x(), comWorld.z(), gameTime, comWaveFactor)
                    : OceanCurrents.Current.ZERO;
            double[] comCoastal = ReturnCurrentMath.sample(level, comWorld.x(), comWorld.z(), gameTime, 0.0f);
            double comReturn = currentWorks ? ReturnCurrentMath.speed(comCoastal) : 0.0;
            double comReturnX = -comCoastal[5] * comReturn * GerstnerOcean.TICKS_PER_SECOND;
            double comReturnZ = -comCoastal[6] * comReturn * GerstnerOcean.TICKS_PER_SECOND;
            double comCurrentMpsX = comCurrent.vx() * GerstnerOcean.TICKS_PER_SECOND;
            double comCurrentMpsZ = comCurrent.vz() * GerstnerOcean.TICKS_PER_SECOND;
            double relLinX = vLin.x() - comCurrentMpsX;
            double relLinZ = vLin.z() - comCurrentMpsZ;

            for (DynamicHullPoint hp : hullData.points()) {
                // Transform local offset r_local to world offset r_world = R * r_local
                WaveVec3 rLocal = new WaveVec3(hp.localX, hp.localY, hp.localZ);
                WaveVec3 rWorld = transformVector(rMat, rLocal);
                WaveVec3 worldPoint = comWorld.add(rWorld);

                // Single-pass pure ambient Gerstner wave sample
                // Evaluated at CURRENT tick gameTime at this exact point (zero frame lag)
                GerstnerOcean.WaveSample sample = sampleHullPointWater(level, worldPoint, gameTime);
                float waveHeight = (float) sample.displacedY();
                double immersion = waveHeight - worldPoint.y();
                boolean submerged = immersion > 0.0;

                // Analytical orbital vertical velocity from the wave field
                double waveVelY = sample.velocity().y();
                hp.lastWaveY = waveHeight;
                hp.lastSampleTick = gameTime;

                // True orbital fluid flow velocity
                WaveVec3 flowVel = sample.velocity();

                // Hull point velocity in world space: v_point = v_lin + (v_ang x r_world)
                WaveVec3 pointVel = vLin.add(vAng.cross(rWorld));

                // Macro ocean current (active only when currentWorks is true)
                WaveVec3 currentVel = WaveVec3.ZERO;
                if (currentWorks) {
                    OceanCurrents.Current pointCurrent = OceanCurrents.sampleWithShore(seed, worldPoint.x(), worldPoint.z(), gameTime,
                            OceanEnvironment.getWaveFactor(level, worldPoint.x(), worldPoint.z()));
                    currentVel = new WaveVec3(pointCurrent.vx() * GerstnerOcean.TICKS_PER_SECOND,
                            0.0, pointCurrent.vz() * GerstnerOcean.TICKS_PER_SECOND);
                }
                WaveVec3 effectivePointVel = currentWorks ? pointVel.subtract(currentVel) : pointVel;
                WaveVec3 relVel = flowVel.subtract(effectivePointVel);

                // Outward hull surface normal in world space: n_world = R * n_local
                WaveVec3 nLocal = new WaveVec3(hp.normLocalX, hp.normLocalY, hp.normLocalZ);
                WaveVec3 nWorld = transformVector(rMat, nLocal);

                // Projected closing speed: positive = water is closing INTO the hull face
                double closingSpeed = -relVel.dot(nWorld);

                // Relative vertical penetration speed: positive = wave rising into hull or hull falling into wave
                double vRelVertical = waveVelY - pointVel.y();

                // Surface Slope & Directional Adherence Analysis
                WaveVec3 waveNormal = sample.normal();
                // Rule 1 & 4: Accumulate ground-truth wave normal from all hull sample points unconditionally
                groundTruthWaveNormal = groundTruthWaveNormal.add(waveNormal.scale(hp.areaWeight));
                double slopeDeg = GerstnerOcean.getSlopeAngleDegrees(waveNormal);

                // Directional rate of surface elevation change beneath the moving hull point:
                // d(eta)/dt = waveVelY + grad(eta) . v_point_horiz
                // grad(eta) = (-Nx/Ny, -Nz/Ny)
                double nySafe = Math.max(0.10, waveNormal.y());
                double rSurface = waveVelY - (waveNormal.x() * pointVel.x() + waveNormal.z() * pointVel.z()) / nySafe;

                boolean isDescending = rSurface < -0.15;
                boolean isAscending = !isDescending;

                double targetAdherence = 1.0;

                // Rule 3: Speed-Gated Descent Detachment (Threshold = 17 m/s):
                // Above 17 m/s, sticking adherence applies ONLY while ascending a wave face.
                // While descending at > 17 m/s, adherence is suppressed entirely (momentum/gravity free fall).
                // Below 17 m/s, slope-based adherence applies (descending > 30°, ascending > 75°).
                if (shipSpeed > HIGH_SPEED_DESCENT_DETACH_THRESHOLD) {
                    if (isDescending) {
                        targetAdherence = 0.0;
                    } else if (slopeDeg > ASCENDING_DETACH_ANGLE_DEG) {
                        targetAdherence = 0.0;
                    }
                } else {
                    if (isDescending && slopeDeg > DESCENDING_DETACH_ANGLE_DEG) {
                        targetAdherence = 0.0;
                    } else if (isAscending && slopeDeg > ASCENDING_DETACH_ANGLE_DEG) {
                        targetAdherence = 0.0;
                    }
                }

                // Re-attachment logic: if previously detached, resume adherence upon re-entering water
                // (suppressed while still in high-speed descent)
                if (hp.detached && submerged && vRelVertical > -0.20) {
                    if (!(shipSpeed > HIGH_SPEED_DESCENT_DETACH_THRESHOLD && isDescending)) {
                        targetAdherence = 1.0;
                    }
                }

                // Smooth blending over short transition window (~3-4 ticks) to avoid hard snaps
                hp.adherenceFactor = hp.adherenceFactor + (targetAdherence - hp.adherenceFactor) * 0.35;
                hp.detached = (hp.adherenceFactor < 0.50);

                // Continuous Archimedean Buoyancy, Drag, and Hydrodynamic Wave Swell Lift
                WaveVec3 fPointTotal = WaveVec3.ZERO;

                if (submerged) {
                    double sigma = Math.min(1.0, immersion / d0);
                    double reserveUsed = FloodBuoyancyMath.restoringSupport(immersion / d0, hydrostatics.reserve());
                    sumImmersionWeight += sigma * hp.areaWeight;
                    sumAdhereImmersionWeight += sigma * hp.areaWeight * hp.adherenceFactor;
                    sumWaveVel += waveVelY * sigma * hp.areaWeight;
                    sumWaveVelWeight += sigma * hp.areaWeight;

                    // 1. Continuous Archimedean Buoyancy:
                    // Physical hydrostatic support always acts when submerged to support the hull.
                    double fEqPoint = (mass * GRAVITY) * hp.areaWeight * sigma;
                    double fRestorePoint = (mass * GRAVITY) * hp.areaWeight * reserveUsed;
                    double fBuoyancyMag = (fEqPoint + fRestorePoint) * hydrostatics.retainedLift();
                    WaveVec3 fBuoyancy = waveNormal.scale(fBuoyancyMag);

                    // 2. Wave orbital flow drag & pushing along sea swells:
                    WaveVec3 fDrag = relVel.scale(mass * 0.75 * hp.areaWeight * sigma);

                    // 3. Dynamic Wave Crest Lift & Hydrodynamic Swell Following:
                    // Rapidly and smoothly lifts every hull corner as wave crests pass underneath.
                    // Reacts immediately with zero immersion deadzone delay.
                    // Dynamic lift scales with vessel speed to prevent bow plowing into oncoming waves.
                    WaveVec3 fSlam = WaveVec3.ZERO;
                    if (vRelVertical > 0.05 && sigma > 0.02) {
                        double speedLiftBonus = 1.0 + Math.min(1.5, shipSpeed / 10.0);
                        double slamMag = Math.min(mass * 1.8 * hp.areaWeight, mass * vRelVertical * 0.95 * hp.areaWeight) * speedLiftBonus;
                        fSlam = new WaveVec3(0.0, slamMag * hydrostatics.retainedLift(), 0.0);
                    }

                    fPointTotal = fPointTotal.add(fBuoyancy).add(fDrag).add(fSlam);
                }

                if (fPointTotal.lengthSquared() > 1e-9) {
                    netForce = netForce.add(fPointTotal);
                    netTorque = netTorque.add(rWorld.cross(fPointTotal));
                }
            }

            // Submersion fraction of total hull [0.0, 1.0]
            double subFrac = Math.min(1.0, sumImmersionWeight);
            double sinkingAcceleration = FloodBuoyancyMath.sinkingAcceleration(vLin.y(), hydrostatics);
            if (sinkingAcceleration > 0 && subFrac > 0) {
                netForce = netForce.add(0, -mass * subFrac * sinkingAcceleration, 0);
            }
            if (subFrac < 1e-4 && netForce.lengthSquared() < 1e-6 && !(currentWorks && comCurrent.speed() > 0.0)) {
                // Not in water, no active impulses, and current not active on this idle vessel
                dynamics.lastLinVel = new Vector3d(vLin.x(), vLin.y(), vLin.z());
                dynamics.lastWaveForce = WaveVec3.ZERO;
                return;
            }

            // 8. Moments of Inertia & Critical Damping:
            double spanX = hullData.spanX();
            double spanY = hullData.spanY();
            double spanZ = hullData.spanZ();

            // Transform world angular velocity and net wave torque to local space:
            double vAngLocalX = rMat[0][0] * vAng.x() + rMat[1][0] * vAng.y() + rMat[2][0] * vAng.z();
            double vAngLocalY = rMat[0][1] * vAng.x() + rMat[1][1] * vAng.y() + rMat[2][1] * vAng.z();
            double vAngLocalZ = rMat[0][2] * vAng.x() + rMat[1][2] * vAng.y() + rMat[2][2] * vAng.z();

            double tauLocalX = (subFrac >= 1e-4) ? (rMat[0][0] * netTorque.x() + rMat[1][0] * netTorque.y() + rMat[2][0] * netTorque.z()) : 0.0;
            double tauLocalY = (subFrac >= 1e-4) ? (rMat[0][1] * netTorque.x() + rMat[1][1] * netTorque.y() + rMat[2][1] * netTorque.z()) : 0.0;
            double tauLocalZ = (subFrac >= 1e-4) ? (rMat[0][2] * netTorque.x() + rMat[1][2] * netTorque.y() + rMat[2][2] * netTorque.z()) : 0.0;

            // Moments of inertia including hydrodynamic added mass/inertia of entrained water:
            double iLocalX = (mass / 12.0) * (spanY * spanY + spanZ * spanZ + (lengthIsZ ? 0.0 : 0.35 * spanX * spanX)) * (1.0 + 0.5 * subFrac);
            double iLocalY = (mass / 12.0) * (spanX * spanX + spanZ * spanZ) * (1.0 + 0.5 * subFrac);
            double iLocalZ = (mass / 12.0) * (spanX * spanX + spanY * spanY + (lengthIsZ ? 0.35 * spanZ * spanZ : 0.0)) * (1.0 + 0.5 * subFrac);

            double speedAuthority = 1.0 + Math.min(3.0, shipSpeed / 5.5);
            double orientProximity = Math.max(0.40, subFrac);

            if (subFrac >= 1e-4) {
                // Channel A: Authoritative Wave-Surface Tilt Alignment (Rule 1 & Rule 4):
                // The ocean surface is ALWAYS the ground truth for hull orientation.
                // Thrust-induced pitch/roll is resolved through the torque system and never bypasses it.
                WaveVec3 normTargetWave = groundTruthWaveNormal.lengthSquared() > 1e-6
                        ? groundTruthWaveNormal.normalize()
                        : WaveVec3.UP;

                double nLocalX = rMat[0][0] * normTargetWave.x() + rMat[1][0] * normTargetWave.y() + rMat[2][0] * normTargetWave.z();
                double nLocalY = rMat[0][1] * normTargetWave.x() + rMat[1][1] * normTargetWave.y() + rMat[2][1] * normTargetWave.z();
                double nLocalZ = rMat[0][2] * normTargetWave.x() + rMat[1][2] * normTargetWave.y() + rMat[2][2] * normTargetWave.z();

                // Speed-dependent authority factor: scales dynamically with speed (up to 4.0x)
                // so high-speed thrust or momentum cannot override wave tilt.
                double alignFactor = orientProximity * speedAuthority;

                if (lengthIsZ) {
                    double pitchAlignStiffness = mass * GRAVITY * spanZ * 0.40 * alignFactor;
                    double rollAlignStiffness  = mass * GRAVITY * spanX * 0.40 * alignFactor;
                    tauLocalX += nLocalZ * pitchAlignStiffness;
                    tauLocalZ += -nLocalX * rollAlignStiffness;

                    // Thrust-conflict suppression: if ship is rotating away from target wave slope,
                    // apply active opposing angular torque to enforce water authority
                    if (nLocalZ > 0.02 && vAngLocalX < 0.0) {
                        tauLocalX += -vAngLocalX * iLocalX * 4.0 * speedAuthority;
                    } else if (nLocalZ < -0.02 && vAngLocalX > 0.0) {
                        tauLocalX += -vAngLocalX * iLocalX * 4.0 * speedAuthority;
                    }

                    if (nLocalX > 0.02 && vAngLocalZ > 0.0) {
                        tauLocalZ += -vAngLocalZ * iLocalZ * 4.0 * speedAuthority;
                    } else if (nLocalX < -0.02 && vAngLocalZ < 0.0) {
                        tauLocalZ += -vAngLocalZ * iLocalZ * 4.0 * speedAuthority;
                    }
                } else {
                    double pitchAlignStiffness = mass * GRAVITY * spanX * 0.40 * alignFactor;
                    double rollAlignStiffness  = mass * GRAVITY * spanZ * 0.40 * alignFactor;
                    tauLocalZ += -nLocalX * pitchAlignStiffness;
                    tauLocalX += nLocalZ * rollAlignStiffness;

                    if (nLocalX < -0.02 && vAngLocalZ < 0.0) {
                        tauLocalZ += -vAngLocalZ * iLocalZ * 4.0 * speedAuthority;
                    } else if (nLocalX > 0.02 && vAngLocalZ > 0.0) {
                        tauLocalZ += -vAngLocalZ * iLocalZ * 4.0 * speedAuthority;
                    }

                    if (nLocalZ > 0.02 && vAngLocalX < 0.0) {
                        tauLocalX += -vAngLocalX * iLocalX * 4.0 * speedAuthority;
                    } else if (nLocalZ < -0.02 && vAngLocalX > 0.0) {
                        tauLocalX += -vAngLocalX * iLocalX * 4.0 * speedAuthority;
                    }
                }

                // Channel B: Relative heave damping (vertical position lock)
                // When descent adherence is detached, downward pull is suppressed (freefall gravity).
                double avgWaveVelY = sumWaveVelWeight > 1e-4 ? (sumWaveVel / sumWaveVelWeight) : 0.0;
                double relHeaveVel = vLin.y() - avgWaveVelY;
                double heaveDampCoeff = (relHeaveVel > 0.0 ? 2.5 : 1.8) * subFrac;
                double heaveAdherence = sumImmersionWeight > 1e-4 ? (sumAdhereImmersionWeight / sumImmersionWeight) : 1.0;
                double downwardLockFactor = (relHeaveVel > 0.0) ? heaveAdherence : 1.0;
                double fHeaveDamp = -relHeaveVel * mass * heaveDampCoeff * downwardLockFactor;
                netForce = netForce.add(0.0, fHeaveDamp, 0.0);
            }

            // Horizontal drift damping (water resistance relative to moving water)
            double driftDampCoeff = Math.max(0.5 * subFrac, currentWorks ? 0.4 : 0.0);
            netForce = netForce.add((-relLinX + (subFrac > 1e-4 ? comReturnX : 0.0)) * mass * driftDampCoeff,
                    0.0, (-relLinZ + (subFrac > 1e-4 ? comReturnZ : 0.0)) * mass * driftDampCoeff);

            // 9. World Impulse Calculation: J = F * dt
            double jWorldX = netForce.x() * deltaTime;
            double jWorldY = netForce.y() * deltaTime;
            double jWorldZ = netForce.z() * deltaTime;

            // Safe World Impulse Clamping:
            // Allow instantaneous wave-following vertical speeds up to 4.5 m/s without sluggish choking
            double maxUpwardSpeed = 4.5;
            double maxUpwardJ = 1.25 * mass;
            if (vLin.y() > 0.0) {
                double riseRatio = Math.min(1.0, vLin.y() / maxUpwardSpeed);
                maxUpwardJ = (1.0 - 0.5 * riseRatio * riseRatio) * (1.25 * mass);
            }
            jWorldY = Math.max(-0.95 * mass, Math.min(maxUpwardJ, jWorldY));
            jWorldX = Math.max(-0.65 * mass, Math.min(0.65 * mass, jWorldX));
            jWorldZ = Math.max(-0.65 * mass, Math.min(0.65 * mass, jWorldZ));

            if (subFrac >= 1e-4) {
                // Rotational damping in local frame aligned with principal inertia axes
                tauLocalX += -vAngLocalX * iLocalX * 2.2 * orientProximity;
                tauLocalY += -vAngLocalY * iLocalY * 1.2 * orientProximity;
                tauLocalZ += -vAngLocalZ * iLocalZ * 2.2 * orientProximity;

                // Clamping in local frame: allow crisp, responsive angular acceleration scaled by speed authority
                double maxAccPitch = 0.50 * speedAuthority;
                double maxAccRoll  = 0.50 * speedAuthority;
                tauLocalX = Math.max(-iLocalX * maxAccPitch, Math.min(iLocalX * maxAccPitch, tauLocalX * deltaTime));
                tauLocalY = Math.max(-iLocalY * 0.25, Math.min(iLocalY * 0.25, tauLocalY * deltaTime));
                tauLocalZ = Math.max(-iLocalZ * maxAccRoll, Math.min(iLocalZ * maxAccRoll, tauLocalZ * deltaTime));
            } else {
                tauLocalX = 0.0;
                tauLocalY = 0.0;
                tauLocalZ = 0.0;
            }

            // Linear & Angular Impulse in WORLD space (Rapier physics operates in world coordinates)
            Vector3d linearImpulse = new Vector3d(jWorldX, jWorldY, jWorldZ);

            // Transform local angular torque to WORLD space: tau_world = R * tau_local
            double tauWorldX = rMat[0][0] * tauLocalX + rMat[0][1] * tauLocalY + rMat[0][2] * tauLocalZ;
            double tauWorldY = rMat[1][0] * tauLocalX + rMat[1][1] * tauLocalY + rMat[1][2] * tauLocalZ;
            double tauWorldZ = rMat[2][0] * tauLocalX + rMat[2][1] * tauLocalY + rMat[2][2] * tauLocalZ;
            Vector3d angularImpulse = new Vector3d(tauWorldX, tauWorldY, tauWorldZ);

            // World linear velocity deltas (m/s) for mass-invariant velocity application
            double dvWorldX = jWorldX / mass;
            double dvWorldY = jWorldY / mass;
            double dvWorldZ = jWorldZ / mass;

            // Local angular velocity deltas (rad/s)
            double dwLocalX = tauLocalX / Math.max(1.0, iLocalX);
            double dwLocalY = tauLocalY / Math.max(1.0, iLocalY);
            double dwLocalZ = tauLocalZ / Math.max(1.0, iLocalZ);

            // Transform local angular velocity delta to WORLD space: dw_world = R * dw_local
            double dwWorldX = rMat[0][0] * dwLocalX + rMat[0][1] * dwLocalY + rMat[0][2] * dwLocalZ;
            double dwWorldY = rMat[1][0] * dwLocalX + rMat[1][1] * dwLocalY + rMat[1][2] * dwLocalZ;
            double dwWorldZ = rMat[2][0] * dwLocalX + rMat[2][1] * dwLocalY + rMat[2][2] * dwLocalZ;

            // Validate velocity deltas: never pass NaN or Infinite values to Rapier/Jolt!
            if (Double.isNaN(dvWorldX) || Double.isNaN(dvWorldY) || Double.isNaN(dvWorldZ) ||
                Double.isInfinite(dvWorldX) || Double.isInfinite(dvWorldY) || Double.isInfinite(dvWorldZ) ||
                Double.isNaN(dwWorldX) || Double.isNaN(dwWorldY) || Double.isNaN(dwWorldZ) ||
                Double.isInfinite(dwWorldX) || Double.isInfinite(dwWorldY) || Double.isInfinite(dwWorldZ)) {
                return;
            }

            // 11. Apply Impulses / Velocities to Rapier/Jolt Physics Body via Handle
            applyImpulseToPhysicsHandle(
                    handle,
                    linearImpulse,
                    angularImpulse,
                    dvWorldX, dvWorldY, dvWorldZ,
                    dwWorldX, dwWorldY, dwWorldZ
            );

            dynamics.lastLinVel = new Vector3d(vLin.x(), vLin.y(), vLin.z());
            dynamics.lastWaveForce = new WaveVec3(jWorldX / deltaTime, 0.0, jWorldZ / deltaTime);

        } catch (Throwable ignored) {}
    }

    private static boolean isDetachedAnchorHead(ServerLevel level, Object subLevel) {
        try {
            Object plot = subLevel.getClass().getMethod("getPlot").invoke(subLevel);
            Object bounds = plot.getClass().getMethod("getBoundingBox").invoke(plot);
            if (bounds == null) return false;
            double minX = readRawBoundCoord(bounds, "minX");
            double minY = readRawBoundCoord(bounds, "minY");
            double minZ = readRawBoundCoord(bounds, "minZ");
            if (minX != readRawBoundCoord(bounds, "maxX") || minY != readRawBoundCoord(bounds, "maxY")
                    || minZ != readRawBoundCoord(bounds, "maxZ")) return false;
            BlockPos pos = BlockPos.containing(minX, minY, minZ);
            return level.hasChunkAt(pos) && level.getBlockState(pos).getBlock() instanceof com.toin.piratesableseas.anchor.AnchorHeadBlock;
        } catch (Throwable ignored) {
            return false;
        }
    }

    /**
     * Spawns a single unified big splash for the entire ship falling/dropping into water from air,
     * dynamically scaling with object weight (mass/blocks), fall height (closing speed), and tallness.
     */
    private static void spawnDropSplash(ServerLevel level, WaveVec3 pos, double excess, double mass, double spanY) {
        if (level == null || pos == null) return;
        if (HullInteriorQuery.isDryInterior(level, pos.x(), pos.y(), pos.z())) return;
        if (OceanEnvironment.getWaveFactor(level, pos.x(), pos.z()) <= 0.02f && !level.getFluidState(BlockPos.containing(pos.x(), pos.y(), pos.z())).is(FluidTags.WATER)) return;
        try {
            double blockEstimate = Math.max(25.0, mass / 300.0);
            double massScale = Math.min(4.0, Math.max(0.7, Math.pow(blockEstimate / 150.0, 0.38)));
            double fallScale = Math.min(3.5, Math.max(0.6, Math.sqrt(Math.max(0.1, excess) / 1.5)));
            double tallnessScale = Math.min(3.0, Math.max(0.7, Math.pow(Math.max(1.0, spanY) / 4.0, 0.45)));
            double splashFactor = massScale * fallScale * tallnessScale;

            float volume = Math.min(1.0f, (float) (0.60f + splashFactor * 0.15f));
            float pitch = Math.max(0.40f, 0.85f - (float) (massScale * 0.08) + (float) (Math.random() * 0.15));
            level.playSound(
                    null,
                    pos.x(), pos.y(), pos.z(),
                    SoundEvents.GENERIC_SPLASH,
                    SoundSource.BLOCKS,
                    volume, pitch
            );

            int count = (int) (18 * splashFactor);
            count = Math.max(15, Math.min(90, count));

            // Radial upward splash cone around impact point pushing water high and far
            for (int i = 0; i < count; i++) {
                double speed = (0.28 + excess * 0.18) * Math.min(2.0, Math.sqrt(splashFactor));
                double angle = Math.random() * Math.PI * 2.0;
                double radSpread = (0.40 + Math.random() * 0.60) * Math.min(2.5, Math.sqrt(splashFactor));
                double jx = Math.cos(angle) * radSpread;
                double jy = (0.50 + Math.random() * 0.60) * Math.min(2.2, Math.pow(splashFactor, 0.4));
                double jz = Math.sin(angle) * radSpread;
                level.sendParticles(
                        ParticleTypes.SPLASH,
                        pos.x(), pos.y() + 0.15, pos.z(),
                        0,
                        jx, jy, jz,
                        speed
                );
            }
        } catch (Throwable ignored) {}
    }

    /**
     * Spawns directional bow spray when the ship slams head-on into an oncoming wave crest,
     * dynamically scaling with vessel mass and dimensions.
     */
    private static void spawnBowSplash(ServerLevel level, WaveVec3 pos, double excess, WaveVec3 impactDir, double mass, double spanY) {
        if (level == null || pos == null) return;
        if (HullInteriorQuery.isDryInterior(level, pos.x(), pos.y(), pos.z())) return;
        if (OceanEnvironment.getWaveFactor(level, pos.x(), pos.z()) <= 0.02f && !level.getFluidState(BlockPos.containing(pos.x(), pos.y(), pos.z())).is(FluidTags.WATER)) return;
        try {
            double blockEstimate = Math.max(25.0, mass / 300.0);
            double massScale = Math.min(3.5, Math.max(0.7, Math.pow(blockEstimate / 150.0, 0.35)));
            double tallnessScale = Math.min(2.5, Math.max(0.7, Math.pow(Math.max(1.0, spanY) / 4.0, 0.40)));
            double splashFactor = massScale * tallnessScale * Math.min(2.5, 0.8 + excess * 0.4);

            float volume = Math.min(1.0f, (float) (0.50f + splashFactor * 0.15f));
            float pitch = Math.max(0.50f, 0.90f - (float) (massScale * 0.06) + (float) (Math.random() * 0.15));
            level.playSound(
                    null,
                    pos.x(), pos.y(), pos.z(),
                    SoundEvents.GENERIC_SPLASH,
                    SoundSource.BLOCKS,
                    volume, pitch
            );

            int count = (int) (16 * splashFactor);
            count = Math.max(12, Math.min(65, count));

            // Directional cone spray along wave impact direction (with upward bias)
            WaveVec3 sprayDir = new WaveVec3(impactDir.x(), Math.abs(impactDir.y()) + 0.6, impactDir.z()).normalize();

            for (int i = 0; i < count; i++) {
                double speed = (0.30 + excess * 0.20) * Math.min(1.8, Math.sqrt(splashFactor));
                double jx = sprayDir.x() + (Math.random() - 0.5) * 0.45;
                double jy = (sprayDir.y() + (Math.random() - 0.5) * 0.35) * Math.min(2.0, Math.pow(splashFactor, 0.35));
                double jz = sprayDir.z() + (Math.random() - 0.5) * 0.45;
                level.sendParticles(
                        ParticleTypes.SPLASH,
                        pos.x(), pos.y() + 0.15, pos.z(),
                        0,
                        jx, Math.abs(jy) + 0.1, jz,
                        speed
                );
            }
        } catch (Throwable ignored) {}
    }

    /**
     * Legacy adapter for directional impact effects.
     */
    private static void spawnImpactEffects(ServerLevel level, WaveVec3 pos, double excess, WaveVec3 impactDir) {
        if (level == null || pos == null || HullInteriorQuery.isDryInterior(level, pos.x(), pos.y(), pos.z())) return;
        spawnBowSplash(level, pos, excess, impactDir, 10000.0, 3.0);
    }

    /**
     * Applies velocity deltas or impulses to Rapier/Jolt RigidBodyHandle.
     * Prioritizes direct velocity modification (mass-invariant) to eliminate sky launches on new sublevels.
     */
    private static void applyImpulseToPhysicsHandle(
            Object handle,
            Vector3d linearImpulse,
            Vector3d angularImpulse,
            double dvx, double dvy, double dvz,
            double dwx, double dwy, double dwz
    ) {
        if (handle == null) return;
        if (Double.isNaN(dvx) || Double.isNaN(dvy) || Double.isNaN(dvz) ||
            Double.isInfinite(dvx) || Double.isInfinite(dvy) || Double.isInfinite(dvz) ||
            Double.isNaN(dwx) || Double.isNaN(dwy) || Double.isNaN(dwz) ||
            Double.isInfinite(dwx) || Double.isInfinite(dwy) || Double.isInfinite(dwz)) {
            return;
        }

        // 1. Primary: Direct velocity delta application (mass-invariant)
        // Works identically on new and old sublevels without dividing by Rapier's internal rigid body mass.
        if (handleAddVelocityMethod != null) {
            try {
                Vector3d dLin = new Vector3d(dvx, dvy, dvz);
                Vector3d dAng = new Vector3d(dwx, dwy, dwz);
                handleAddVelocityMethod.invoke(handle, dLin, dAng);
                return;
            } catch (Throwable ignored) {}
        }

        // 2. Fallback: applyLinearAndAngularImpulse
        if (handleApplyImpulseMethod != null) {
            try {
                if (handleApplyImpulseMethod.getParameterCount() == 3) {
                    handleApplyImpulseMethod.invoke(handle, linearImpulse, angularImpulse, true);
                    return;
                } else if (handleApplyImpulseMethod.getParameterCount() == 2) {
                    handleApplyImpulseMethod.invoke(handle, linearImpulse, angularImpulse);
                    return;
                }
            } catch (Throwable ignored) {}
        }
    }

    /** Returns the containing ship's mass, or zero if there is no active ship. */
    public static double getSubLevelMass(ServerLevel level, BlockPos localBlock) {
        Object subLevel = containingSubLevel(level, localBlock);
        if (subLevel == null || isRemoved(subLevel)) return 0.0;
        double mass = getMass(subLevel);
        return Double.isFinite(mass) && mass > 0.0 ? mass : 0.0;
    }

    private static Vector3d worldCenterOfMass(Level level, BlockPos localBlock, Object subLevel) {
        Vector3d localCom = getCenterOfMass(subLevel);
        if (localCom == null || !localCom.isFinite()) return null;
        return transformPosition(level, new Vec3(localCom.x, localCom.y, localCom.z), localBlock, false);
    }

    /** Returns world-space velocity at a world-space point, or null without a usable ship. */
    public static Vector3d getVelocityAtWorldPoint(ServerLevel level, BlockPos localBlock, Vector3d point) {
        if (!initialized) init();
        Object subLevel = containingSubLevel(level, localBlock);
        if (subLevel == null || isRemoved(subLevel) || point == null || !point.isFinite()) return null;
        Object handle = getRigidBodyHandle(subLevel, level);
        Vector3d center = worldCenterOfMass(level, localBlock, subLevel);
        if (handle == null || !isHandleValid(handle) || center == null || !center.isFinite()) return null;
        Vector3d linear = new Vector3d();
        Vector3d angular = new Vector3d();
        getVelocities(handle, subLevel, linear, angular);
        Vector3d result = angular.cross(new Vector3d(point).sub(center)).add(linear);
        return result.isFinite() ? result : null;
    }

    /** Applies force at a world-space point, including the resulting angular impulse. */
    public static void applyForceAtWorldPoint(ServerLevel level, BlockPos localBlock,
            double fx, double fy, double fz, double px, double py, double pz, double dt) {
        applyForceAtWorldPoint(level,localBlock,fx,fy,fz,px,py,pz,dt,false);
    }

    /** Preserve yaw from the horizontal lever without letting mast height pitch the hull. */
    public static void applySailForce(ServerLevel level,BlockPos localBlock,double fx,double fz,double px,double pz,double dt) {
        applyForceAtWorldPoint(level,localBlock,fx,0,fz,px,0,pz,dt,true);
    }

    static Vector3d sailTorque(Vector3d point,Vector3d center,Vector3d impulse) {
        // Project the application point onto the horizontal plane through the centre of mass.
        return new Vector3d(point.x-center.x,0,point.z-center.z).cross(impulse);
    }

    private static void applyForceAtWorldPoint(ServerLevel level,BlockPos localBlock,
            double fx,double fy,double fz,double px,double py,double pz,double dt,boolean sail) {
        if (!initialized) init();
        if (!Double.isFinite(dt) || dt <= 0.0) return;
        Vector3d force = new Vector3d(fx, fy, fz);
        Vector3d point = new Vector3d(px, py, pz);
        if (!force.isFinite() || !point.isFinite()) return;
        Object subLevel = containingSubLevel(level, localBlock);
        if (subLevel == null || isRemoved(subLevel)) return;
        Object handle = getRigidBodyHandle(subLevel, level);
        double mass = getMass(subLevel);
        Vector3d center = worldCenterOfMass(level, localBlock, subLevel);
        Quaterniond orientation = getOrientationFromPose(getPose(subLevel));
        if (handle == null || !isHandleValid(handle) || !Double.isFinite(mass) || mass <= 0.0
                || center == null || !center.isFinite() || orientation == null) return;
        try {
            Object tracker = subLevel.getClass().getMethod("getMassTracker").invoke(subLevel);
            Object inverse = tracker.getClass().getMethod("getInverseInertiaTensor").invoke(tracker);
            if (!(inverse instanceof Matrix3dc inverseInertia)) return;
            Vector3d impulse = force.mul(dt);
            Vector3d torqueImpulse = sail ? sailTorque(point,center,impulse)
                    : new Vector3d(point).sub(center).cross(impulse);
            Vector3d localTorque = orientation.transformInverse(new Vector3d(torqueImpulse));
            Vector3d angularDelta = orientation.transform(inverseInertia.transform(localTorque));
            Vector3d linearDelta = new Vector3d(impulse).div(mass);
            if (!impulse.isFinite() || !torqueImpulse.isFinite() || !linearDelta.isFinite() || !angularDelta.isFinite()) return;
            applyImpulseToPhysicsHandle(handle, impulse, torqueImpulse,
                    linearDelta.x, linearDelta.y, linearDelta.z,
                    angularDelta.x, angularDelta.y, angularDelta.z);
        } catch (Throwable ignored) {}
    }

    private static Object getRigidBodyHandle(Object subLevel, ServerLevel level) {
        if (subLevel == null) return null;
        if (handleOfSubLevelMethod != null) {
            try {
                Object h = handleOfSubLevelMethod.invoke(null, subLevel);
                if (h != null) return h;
            } catch (Throwable ignored) {}
        }
        if (handleOfLevelBodyMethod != null && level != null) {
            try {
                Object h = handleOfLevelBodyMethod.invoke(null, level, subLevel);
                if (h != null) return h;
            } catch (Throwable ignored) {}
        }
        try {
            if (rigidBodyHandleClass != null) {
                for (Method m : rigidBodyHandleClass.getMethods()) {
                    if (m.getName().equals("of")) {
                        if (m.getParameterCount() == 1) {
                            handleOfSubLevelMethod = m;
                            Object h = m.invoke(null, subLevel);
                            if (h != null) return h;
                        } else if (m.getParameterCount() == 2 && level != null) {
                            handleOfLevelBodyMethod = m;
                            Object h = m.invoke(null, level, subLevel);
                            if (h != null) return h;
                        }
                    }
                }
            }
        } catch (Throwable ignored) {}
        return null;
    }

    private static boolean isHandleValid(Object handle) {
        if (handle == null) return false;
        if (handleIsValidMethod != null) {
            try {
                return (Boolean) handleIsValidMethod.invoke(handle);
            } catch (Throwable ignored) {}
        }
        try {
            Method m = handle.getClass().getMethod("isValid");
            handleIsValidMethod = m;
            return (Boolean) m.invoke(handle);
        } catch (Throwable ignored) {}
        return true;
    }

    public static boolean isRemoved(Object subLevel) {
        if (subLevel == null) return true;
        try {
            Method m = subLevel.getClass().getMethod("isRemoved");
            return (Boolean) m.invoke(subLevel);
        } catch (Throwable ignored) {}
        return false;
    }

    private static boolean isSubLevelStopped(Object subLevel) {
        if (subLevel == null) return false;
        try {
            if (getLastNetworkedStoppedMethod == null) {
                Class<?> c = subLevel.getClass();
                while (c != null && c != Object.class) {
                    try {
                        Method m = c.getDeclaredMethod("getLastNetworkedStopped");
                        m.setAccessible(true);
                        getLastNetworkedStoppedMethod = m;
                        break;
                    } catch (Throwable ignored) {}
                    c = c.getSuperclass();
                }
            }
            if (getLastNetworkedStoppedMethod != null) {
                Object res = getLastNetworkedStoppedMethod.invoke(subLevel);
                if (res instanceof Boolean b) return b;
            }
        } catch (Throwable ignored) {}
        return false;
    }

    private static boolean hasActiveQueuedForces(Object subLevel) {
        if (subLevel == null) return false;
        try {
            if (subLevel instanceof dev.ryanhcode.sable.sublevel.ServerSubLevel ssl) {
                var groups = ssl.getQueuedForceGroups();
                if (groups != null && !groups.isEmpty()) {
                    for (var entry : groups.entrySet()) {
                        var qfg = entry.getValue();
                        if (qfg != null) {
                            var ft = qfg.getForceTotal();
                            if (ft != null) {
                                var lf = ft.getLocalForce();
                                if (lf != null && lf.lengthSquared() > 100.0) return true;
                            }
                        }
                    }
                }
            } else {
                if (getQueuedForceGroupsMethod == null) {
                    Class<?> c = subLevel.getClass();
                    while (c != null && c != Object.class) {
                        try {
                            Method m = c.getDeclaredMethod("getQueuedForceGroups");
                            m.setAccessible(true);
                            getQueuedForceGroupsMethod = m;
                            break;
                        } catch (Throwable ignored) {}
                        c = c.getSuperclass();
                    }
                }
                if (getQueuedForceGroupsMethod != null) {
                    Object map = getQueuedForceGroupsMethod.invoke(subLevel);
                    if (map instanceof Map<?, ?> m && !m.isEmpty()) {
                        for (Object val : m.values()) {
                            if (val != null) {
                                Method ftM = val.getClass().getMethod("getForceTotal");
                                Object ft = ftM.invoke(val);
                                if (ft != null) {
                                    Method lfM = ft.getClass().getMethod("getLocalForce");
                                    Object lf = lfM.invoke(ft);
                                    if (lf instanceof org.joml.Vector3d v && v.lengthSquared() > 100.0) return true;
                                }
                            }
                        }
                    }
                }
            }
        } catch (Throwable ignored) {}
        return false;
    }

    /**
     * Calculates the horizontal acceleration magnitude attributable to forces other than the wave forces.
     * <p>
     * other_acceleration = | actual_a_horiz - wave_a_horiz |
     */
    public static double calculateOtherAcceleration(
            double currVx, double currVz,
            double prevVx, double prevVz,
            double deltaTime,
            double waveFx, double waveFz,
            double mass
    ) {
        if (deltaTime <= 1e-4 || mass <= 1e-4) return 0.0;
        double actualAx = (currVx - prevVx) / deltaTime;
        double actualAz = (currVz - prevVz) / deltaTime;
        double waveAx = waveFx / mass;
        double waveAz = waveFz / mass;
        double otherAx = actualAx - waveAx;
        double otherAz = actualAz - waveAz;
        return Math.hypot(otherAx, otherAz);
    }

    /**
     * Water surface sample for a hull point. Active ocean columns use the damped Gerstner field (identical
     * to what is rendered); anywhere else the real vanilla still water is used, or "no water" if absent.
     */
    private static GerstnerOcean.WaveSample sampleHullPointWater(ServerLevel level, WaveVec3 p, long gameTime) {
        double x = p.x();
        double z = p.z();
        float factor = GerstnerOcean.getWaveFactor(level, x, z);
        if (factor > GerstnerOcean.MIN_ACTIVE_FACTOR) {
            return GerstnerOcean.dampSample(GerstnerOcean.sampleWave(x, z, gameTime, 0.0f), factor);
        }
        double surface = vanillaHullWaterSurface(level, x, p.y(), z);
        return new GerstnerOcean.WaveSample(x, surface, z, WaveVec3.UP,
                new WaveVec3(1.0, 0.0, 0.0), new WaveVec3(0.0, 0.0, 1.0), WaveVec3.ZERO, 1.0, 0.0);
    }

    private static double vanillaHullWaterSurface(ServerLevel level, double x, double y, double z) {
        int bx = Mth.floor(x);
        int bz = Mth.floor(z);
        if (!level.hasChunk(bx >> 4, bz >> 4)) {
            return y - 5.0;
        }
        int by = Mth.floor(y);
        BlockPos.MutableBlockPos mp = new BlockPos.MutableBlockPos(bx, by, bz);
        if (!level.getFluidState(mp).is(FluidTags.WATER)) {
            mp.setY(by - 1);
            if (!level.getFluidState(mp).is(FluidTags.WATER)) {
                return y - 5.0;
            }
        }
        for (int i = 0; i < 8; i++) {
            mp.setY(mp.getY() + 1);
            if (!level.getFluidState(mp).is(FluidTags.WATER)) {
                break;
            }
        }
        mp.setY(mp.getY() - 1);
        FluidState fs = level.getFluidState(mp);
        return mp.getY() + fs.getHeight(level, mp);
    }

    public static double floodWaterSurface(ServerLevel level, double x, double y, double z, long gameTime) {
        float factor = GerstnerOcean.getWaveFactor(level, x, z);
        if (factor > GerstnerOcean.MIN_ACTIVE_FACTOR) {
            return GerstnerOcean.getDampedHeight(x, z, gameTime, 0.0f, factor);
        }
        return vanillaHullWaterSurface(level, x, y, z);
    }

    /** Applies flood weight at its world centre, using the same impulse path as other forces. */
    public static void applyFloodWeight(ServerLevel level, Object subLevel, double waterMass,
            double x, double y, double z) {
        Object handle = getRigidBodyHandle(subLevel, level);
        double mass = getMass(subLevel);
        Vector3d com = getCenterOfMass(subLevel);
        Quaterniond orientation = getOrientationFromPose(getPose(subLevel));
        if (handle == null || !isHandleValid(handle) || com == null || orientation == null || mass <= 0) return;
        try {
            Object pose = getPose(subLevel);
            Vec3 worldCom = (Vec3) pose.getClass().getMethod("transformPosition", Vec3.class)
                    .invoke(pose, new Vec3(com.x, com.y, com.z));
            Object tracker = subLevel.getClass().getMethod("getMassTracker").invoke(subLevel);
            Object inverse = tracker.getClass().getMethod("getInverseInertiaTensor").invoke(tracker);
            if (!(inverse instanceof Matrix3dc inertia)) return;
            Vector3d impulse = new Vector3d(0, -waterMass * GRAVITY / 20.0, 0);
            Vector3d torque = new Vector3d(x - worldCom.x, y - worldCom.y, z - worldCom.z).cross(impulse);
            Vector3d angular = orientation.transform(inertia.transform(orientation.transformInverse(new Vector3d(torque))));
            Vector3d linear = new Vector3d(impulse).div(mass);
            if (!impulse.isFinite() || !torque.isFinite() || !angular.isFinite() || !linear.isFinite()) return;
            applyImpulseToPhysicsHandle(handle, impulse, torque, linear.x, linear.y, linear.z,
                    angular.x, angular.y, angular.z);
        } catch (Throwable ignored) {}
    }

    public static double floodHullMass(Object subLevel) { return getMass(subLevel); }

    private static Level getLevelFromSubLevel(Object subLevel) {
        if (subLevel instanceof dev.ryanhcode.sable.sublevel.SubLevel sl) {
            try {
                return sl.getLevel();
            } catch (Throwable ignored) {}
        }
        if (subLevel != null) {
            try {
                Method m = subLevel.getClass().getMethod("getLevel");
                Object res = m.invoke(subLevel);
                if (res instanceof Level l) return l;
            } catch (Throwable ignored) {}
            try {
                Field f = subLevel.getClass().getDeclaredField("level");
                f.setAccessible(true);
                Object res = f.get(subLevel);
                if (res instanceof Level l) return l;
            } catch (Throwable ignored) {}
        }
        return null;
    }

    private static boolean isNearWater(Object subLevel, double seaLevel) {
        return isNearWater(subLevel, getLevelFromSubLevel(subLevel), seaLevel);
    }

    private static boolean isNearWater(Object subLevel, Level level, double seaLevel) {
        if (subLevel == null) return false;
        try {
            Object pose = getPose(subLevel);
            if (pose != null) {
                Vector3d pos = getPositionFromPose(pose);
                if (pos != null) {
                    double oceanSeaLevel = GerstnerOcean.getSeaLevel();
                    double effectiveSeaLevel = (oceanSeaLevel > 0.0) ? oceanSeaLevel : seaLevel;
                    if (pos.y > effectiveSeaLevel + 50.0 || pos.y < effectiveSeaLevel - 50.0) {
                        return false;
                    }
                    if (level == null) {
                        level = getLevelFromSubLevel(subLevel);
                    }
                    if (level != null) {
                        if (OceanEnvironment.getWaveFactor(level, pos.x, pos.z) <= 0.001f
                                && !level.getFluidState(BlockPos.containing(pos.x, effectiveSeaLevel, pos.z)).is(FluidTags.WATER)
                                && !level.getFluidState(BlockPos.containing(pos.x, pos.y, pos.z)).is(FluidTags.WATER)) {
                            return false;
                        }
                    }
                    return true;
                }
            }
        } catch (Throwable ignored) {}
        return true;
    }

    private static void getVelocities(Object handle, Object subLevel, Vector3d outLin, Vector3d outAng) {
        boolean fetched = false;
        if (handle != null) {
            if (handleGetLinVelMethod != null && handleGetAngVelMethod != null) {
                try {
                    handleGetLinVelMethod.invoke(handle, outLin);
                    handleGetAngVelMethod.invoke(handle, outAng);
                    fetched = true;
                } catch (Throwable ignored) {}
            } else {
                try {
                    Method linM = handle.getClass().getMethod("getLinearVelocity", Vector3d.class);
                    Method angM = handle.getClass().getMethod("getAngularVelocity", Vector3d.class);
                    handleGetLinVelMethod = linM;
                    handleGetAngVelMethod = angM;
                    linM.invoke(handle, outLin);
                    angM.invoke(handle, outAng);
                    fetched = true;
                } catch (Throwable ignored) {}
            }
        }
        if (!fetched && subLevel != null) {
            readSubLevelVelocities(subLevel, outLin, outAng);
        }
    }

    /* =========================================================================
     * Reflection & Geometric Extraction Helpers
     * ========================================================================= */

    private static Object containingSubLevel(Level level, BlockPos localBlock) {
        try {
            Class<?> sable = Class.forName("dev.ryanhcode.sable.Sable");
            Object helper = sable.getField("HELPER").get(null);
            Method method = helper.getClass().getMethod("getContaining", Level.class, net.minecraft.core.Vec3i.class);
            return method.invoke(helper, level, localBlock);
        } catch (Throwable ignored) {
            return null;
        }
    }

    private static Vector3d transformPosition(Level level, Vec3 position, BlockPos localBlock, boolean inverse) {
        try {
            Object subLevel = containingSubLevel(level, localBlock);
            if (subLevel == null) return null;
            Object pose = getPose(subLevel);
            if (pose == null) return null;
            Method transform = pose.getClass().getMethod(inverse ? "transformPositionInverse" : "transformPosition", Vec3.class);
            Vec3 result = (Vec3) transform.invoke(pose, position);
            return new Vector3d(result.x, result.y, result.z);
        } catch (Throwable ignored) {
            return null;
        }
    }

    public static Vector3d localToWorld(Level level, Vec3 localPos) {
        return transformPosition(level, localPos, BlockPos.containing(localPos), false);
    }

    public static Vector3d worldToLocal(Level level, Vec3 worldPos, BlockPos referenceLocalBlock) {
        return transformPosition(level, worldPos, referenceLocalBlock, true);
    }

    public static Quaterniond getOrientationFor(Level level, BlockPos localBlock) {
        Object subLevel = containingSubLevel(level, localBlock);
        return subLevel == null ? null : getOrientationFromPose(getPose(subLevel));
    }

    /** Converts a world point into this sublevel's plot coordinates, including its pose pivot. */
    public static Vector3d worldToLocal(Object subLevel, double x, double y, double z) {
        try {
            Object pose = getPose(subLevel);
            if (pose == null) return null;
            Vec3 result = (Vec3) pose.getClass().getMethod("transformPositionInverse", Vec3.class)
                    .invoke(pose, new Vec3(x, y, z));
            return new Vector3d(result.x, result.y, result.z);
        } catch (Throwable ignored) {
            return null;
        }
    }

    /** Uses the current pose of the ship carrying the entity when a fluid transition fires. */
    public static boolean isDryOnTrackedHull(net.minecraft.world.entity.Entity entity, boolean includeEyes) {
        if (!sableAvailable) return false;
        try {
            var sublevel = dev.ryanhcode.sable.Sable.HELPER.getTrackingOrVehicleSubLevel(entity);
            if (sublevel == null) return false;
            Level level = entity.level();
            var map = HullInteriorManager.getOrCompute(level, sublevel, level.getGameTime());
            if (map == null) return false;
            var pose = sublevel.logicalPose();
            var feet = pose.transformPositionInverse(new Vec3(entity.getX(), entity.getY() + 0.1, entity.getZ()));
            if (map.excludesWater(feet.x, feet.y, feet.z)) return true;
            if (!includeEyes) return false;
            var eyes = pose.transformPositionInverse(entity.getEyePosition());
            return map.excludesWater(eyes.x, eyes.y, eyes.z);
        } catch (Throwable ignored) {
            return false;
        }
    }

    /** Copies the pose's transformed plot origin and orientation into the supplied array. */
    public static boolean getInteriorTransform(Object subLevel, double[] out) {
        return getInteriorTransform(subLevel, Float.NaN, out);
    }

    /** Uses the displayed pose for the render thread and the logical pose for gameplay. */
    public static boolean getInteriorTransform(Object subLevel, float partialTick, double[] out) {
        try {
            Object pose = Float.isFinite(partialTick) && subLevel instanceof dev.ryanhcode.sable.companion.ClientSubLevelAccess client
                    ? client.renderPose(partialTick) : getPose(subLevel);
            if (pose == null) return false;
            Vec3 origin = (Vec3) pose.getClass().getMethod("transformPosition", Vec3.class).invoke(pose, Vec3.ZERO);
            Quaterniond q = getOrientationFromPose(pose);
            Object scale = pose.getClass().getMethod("scale").invoke(pose);
            if (origin == null || q == null || !(scale instanceof Vector3dc s)) return false;
            out[0] = origin.x; out[1] = origin.y; out[2] = origin.z;
            out[3] = q.x; out[4] = q.y; out[5] = q.z; out[6] = q.w;
            out[7] = s.x(); out[8] = s.y(); out[9] = s.z();
            return true;
        } catch (Throwable ignored) {
            return false;
        }
    }

    private static void refreshInteriorQuery(Level level, Object containerMethod) {
        try {
            Object container = containerMethod instanceof java.lang.invoke.MethodHandle handle ? handle.invoke(level)
                    : containerMethod instanceof Method method ? method.invoke(null, level) : null;
            HullInteriorQuery.update(level, getAllSubLevels(container), level.getGameTime());
        } catch (Throwable ignored) {
            HullInteriorQuery.update(level, Collections.emptyList(), level.getGameTime());
        }
    }

    private static Object getPose(Object subLevel) {
        if (subLevel == null) return null;

        try {
            Method m = subLevel.getClass().getMethod("logicalPose");
            return m.invoke(subLevel);
        } catch (Throwable ignored) {}

        try {
            Method m = subLevel.getClass().getMethod("pose");
            return m.invoke(subLevel);
        } catch (Throwable ignored) {}

        Class<?> c = subLevel.getClass();
        while (c != null && c != Object.class) {
            try {
                Field f = c.getDeclaredField("pose");
                f.setAccessible(true);
                return f.get(subLevel);
            } catch (Throwable ignored) {}
            c = c.getSuperclass();
        }

        return null;
    }

    private static Vector3d getPositionFromPose(Object pose) {
        if (pose == null) return null;

        try {
            Method m = pose.getClass().getMethod("position");
            Object res = m.invoke(pose);
            if (res instanceof Vector3dc vc) return new Vector3d(vc);
            if (res instanceof Vector3d v) return v;
        } catch (Throwable ignored) {}

        Class<?> c = pose.getClass();
        while (c != null && c != Object.class) {
            try {
                Field f = c.getDeclaredField("position");
                f.setAccessible(true);
                Object res = f.get(pose);
                if (res instanceof Vector3dc vc) return new Vector3d(vc);
                if (res instanceof Vector3d v) return v;
            } catch (Throwable ignored) {}
            c = c.getSuperclass();
        }

        return null;
    }

    private static Quaterniond getOrientationFromPose(Object pose) {
        if (pose == null) return null;

        try {
            Method m = pose.getClass().getMethod("orientation");
            Object res = m.invoke(pose);
            if (res instanceof org.joml.Quaterniondc qc) return new Quaterniond(qc);
            if (res instanceof Quaterniond q) return q;
        } catch (Throwable ignored) {}

        Class<?> c = pose.getClass();
        while (c != null && c != Object.class) {
            try {
                Field f = c.getDeclaredField("orientation");
                f.setAccessible(true);
                Object res = f.get(pose);
                if (res instanceof org.joml.Quaterniondc qc) return new Quaterniond(qc);
                if (res instanceof Quaterniond q) return q;
            } catch (Throwable ignored) {}
            c = c.getSuperclass();
        }

        return null;
    }

    private static void readSubLevelVelocities(Object subLevel, Vector3d outLin, Vector3d outAng) {
        Class<?> c = subLevel.getClass();
        while (c != null && c != Object.class) {
            try {
                Field f = c.getDeclaredField("latestLinearVelocity");
                f.setAccessible(true);
                Vector3d v = (Vector3d) f.get(subLevel);
                if (v != null && (v.lengthSquared() > 1e-4)) outLin.set(v);
            } catch (Throwable ignored) {}
            try {
                Field f = c.getDeclaredField("latestNetworkedVelocity");
                f.setAccessible(true);
                Vector3d v = (Vector3d) f.get(subLevel);
                if (v != null && (v.lengthSquared() > 1e-4)) outLin.set(v);
            } catch (Throwable ignored) {}
            try {
                Field f = c.getDeclaredField("latestAngularVelocity");
                f.setAccessible(true);
                Vector3d a = (Vector3d) f.get(subLevel);
                if (a != null && (a.lengthSquared() > 1e-4)) outAng.set(a);
            } catch (Throwable ignored) {}
            try {
                Field f = c.getDeclaredField("latestNetworkedAngularVelocity");
                f.setAccessible(true);
                Vector3d a = (Vector3d) f.get(subLevel);
                if (a != null && (a.lengthSquared() > 1e-4)) outAng.set(a);
            } catch (Throwable ignored) {}
            c = c.getSuperclass();
        }
    }

    private static double getMass(Object subLevel) {
        if (subLevel != null) {
            // 1. Try getMassTracker() (pure read-only inspection)
            try {
                Method m = subLevel.getClass().getMethod("getMassTracker");
                Object tracker = m.invoke(subLevel);
                if (tracker != null) {
                    Method massM = tracker.getClass().getMethod("getMass");
                    Object val = massM.invoke(tracker);
                    if (val instanceof Number n) {
                        double v = n.doubleValue();
                        if (v > 5.0) return v;
                    }

                    // Try selfTracker if MergedMassTracker.mass is 0
                    try {
                        Method selfM = tracker.getClass().getMethod("getSelfMassTracker");
                        Object self = selfM.invoke(tracker);
                        if (self != null) {
                            Method sMassM = self.getClass().getMethod("getMass");
                            Object sVal = sMassM.invoke(self);
                            if (sVal instanceof Number sn && sn.doubleValue() > 5.0) {
                                return sn.doubleValue();
                            }
                        }
                    } catch (Throwable ignored) {}
                }
            } catch (Throwable ignored) {}

            // 2. Try direct subLevel.getSelfMassTracker()
            try {
                Method selfM = subLevel.getClass().getMethod("getSelfMassTracker");
                Object self = selfM.invoke(subLevel);
                if (self != null) {
                    Method massM = self.getClass().getMethod("getMass");
                    Object val = massM.invoke(self);
                    if (val instanceof Number n && n.doubleValue() > 5.0) {
                        return n.doubleValue();
                    }
                }
            } catch (Throwable ignored) {}

            // 3. Try massTracker field on class hierarchy
            Class<?> c = subLevel.getClass();
            while (c != null && c != Object.class) {
                try {
                    Field f = c.getDeclaredField("massTracker");
                    f.setAccessible(true);
                    Object tracker = f.get(subLevel);
                    if (tracker != null) {
                        Method massM = tracker.getClass().getMethod("getMass");
                        Object val = massM.invoke(tracker);
                        if (val instanceof Number n) {
                            double v = n.doubleValue();
                            if (v > 5.0) return v;
                        }
                    }
                } catch (Throwable ignored) {}
                c = c.getSuperclass();
            }

            // 4. Fallback: estimate from hull cache dimensions if available
            CachedHullData hull = hullCache.get(subLevel);
            if (hull != null && hull.spanX() > 0.5 && hull.spanY() > 0.5 && hull.spanZ() > 0.5) {
                double est = hull.spanX() * hull.spanY() * hull.spanZ() * 200.0;
                if (!Double.isNaN(est) && !Double.isInfinite(est) && est > 10.0) {
                    return Math.max(1000.0, Math.min(50_000_000.0, est));
                }
            }
        }
        return 10000.0; // Standard 10-ton ship mass default
    }

    private static Vector3d getCenterOfMass(Object subLevel) {
        if (subLevel != null) {
            try {
                Method m = subLevel.getClass().getMethod("getMassTracker");
                Object tracker = m.invoke(subLevel);
                if (tracker != null) {
                    Method comM = tracker.getClass().getMethod("getCenterOfMass");
                    Object val = comM.invoke(tracker);
                    if (val instanceof Vector3dc v) {
                        return new Vector3d(v);
                    } else if (val instanceof Vector3d v) {
                        return new Vector3d(v);
                    }
                }
            } catch (Throwable ignored) {}
        }
        return null;
    }

    private static boolean isValidBoundingBox(
            double minX, double maxX,
            double minY, double maxY,
            double minZ, double maxZ
    ) {
        if (Double.isNaN(minX) || Double.isNaN(maxX) ||
            Double.isNaN(minY) || Double.isNaN(maxY) ||
            Double.isNaN(minZ) || Double.isNaN(maxZ) ||
            Double.isInfinite(minX) || Double.isInfinite(maxX) ||
            Double.isInfinite(minY) || Double.isInfinite(maxY) ||
            Double.isInfinite(minZ) || Double.isInfinite(maxZ)) {
            return false;
        }

        // Reject BoundingBox3i.EMPTY sentinel values (+/- 2.14 billion) and corrupt coords
        if (minX > 25000000.0 || minX < -25000000.0 ||
            maxX > 25000000.0 || maxX < -25000000.0 ||
            minY > 25000000.0 || minY < -25000000.0 ||
            maxY > 25000000.0 || maxY < -25000000.0 ||
            minZ > 25000000.0 || minZ < -25000000.0 ||
            maxZ > 25000000.0 || maxZ < -25000000.0) {
            return false;
        }

        double spanX = maxX - minX;
        double spanY = maxY - minY;
        double spanZ = maxZ - minZ;

        if (spanX < 0.5 || spanY < 0.2 || spanZ < 0.5) {
            return false;
        }

        if (spanX > 500.0 || spanZ > 500.0 || spanY > 200.0) {
            return false;
        }

        return true;
    }

    /**
     * Generates an adaptive 2D hull contact grid based on the sublevel's plot bounding box
     * and local Center of Mass. Reuses existing point state machine tracking if bounds have not changed.
     */
    // High Seas volume proxy, bounded by height. Mass per unit footprint moderates spars and light decks.
    static double sailingDraft(double area,double height,double mass) {
        double density=Math.clamp(Math.sqrt(Math.max(0,mass)/area),.7,1.25);
        return Math.max(.6,Math.min(height*.7, .55+area*height/1200.*density));
    }

    private static CachedHullData generateHullData(Object subLevel, CachedHullData existingData, long gameTime) {
        double minX = -3.0, maxX = 3.0;
        double minY = -1.0, maxY = 2.0;
        double minZ = -5.0, maxZ = 5.0;
        boolean isFallback = true;

        // Try reading plot bounding box (safe read-only inspection)
        try {
            Method getPlotMethod = subLevel.getClass().getMethod("getPlot");
            Object plot = getPlotMethod.invoke(subLevel);
            if (plot != null) {
                Method getBoundsMethod = plot.getClass().getMethod("getBoundingBox");
                Object bounds = getBoundsMethod.invoke(plot);
                if (bounds != null) {
                    double bMinX = getBoundCoord(bounds, "minX", false);
                    double bMaxX = getBoundCoord(bounds, "maxX", true);
                    double bMinY = getBoundCoord(bounds, "minY", false);
                    double bMaxY = getBoundCoord(bounds, "maxY", true);
                    double bMinZ = getBoundCoord(bounds, "minZ", false);
                    double bMaxZ = getBoundCoord(bounds, "maxZ", true);

                    if (isValidBoundingBox(bMinX, bMaxX, bMinY, bMaxY, bMinZ, bMaxZ)) {
                        minX = bMinX; maxX = bMaxX;
                        minY = bMinY; maxY = bMaxY;
                        minZ = bMinZ; maxZ = bMaxZ;
                        isFallback = false;
                    }
                }
            }
        } catch (Throwable ignored) {}

        // Try lastNetworkedBoundingBox
        if (isFallback) {
            try {
                Method nbMethod = subLevel.getClass().getMethod("lastNetworkedBoundingBox");
                Object bounds = nbMethod.invoke(subLevel);
                if (bounds != null) {
                    double bMinX = getBoundCoord(bounds, "minX", false);
                    double bMaxX = getBoundCoord(bounds, "maxX", true);
                    double bMinY = getBoundCoord(bounds, "minY", false);
                    double bMaxY = getBoundCoord(bounds, "maxY", true);
                    double bMinZ = getBoundCoord(bounds, "minZ", false);
                    double bMaxZ = getBoundCoord(bounds, "maxZ", true);

                    if (isValidBoundingBox(bMinX, bMaxX, bMinY, bMaxY, bMinZ, bMaxZ)) {
                        minX = bMinX; maxX = bMaxX;
                        minY = bMinY; maxY = bMaxY;
                        minZ = bMinZ; maxZ = bMaxZ;
                        isFallback = false;
                    }
                }
            } catch (Throwable ignored) {}
        }

        // Fallback to direct sublevel boundingBox()
        if (isFallback) {
            try {
                Method bbMethod = subLevel.getClass().getMethod("boundingBox");
                Object bounds = bbMethod.invoke(subLevel);
                if (bounds != null) {
                    double bMinX = getBoundCoord(bounds, "minX", false);
                    double bMaxX = getBoundCoord(bounds, "maxX", false);
                    double bMinY = getBoundCoord(bounds, "minY", false);
                    double bMaxY = getBoundCoord(bounds, "maxY", false);
                    double bMinZ = getBoundCoord(bounds, "minZ", false);
                    double bMaxZ = getBoundCoord(bounds, "maxZ", false);

                    if (isValidBoundingBox(bMinX, bMaxX, bMinY, bMaxY, bMinZ, bMaxZ)) {
                        minX = bMinX; maxX = bMaxX;
                        minY = bMinY; maxY = bMaxY;
                        minZ = bMinZ; maxZ = bMaxZ;
                        isFallback = false;
                    }
                }
            } catch (Throwable ignored) {}
        }

        // Only solid ship layers determine the waterline. A blade below the hull supplies drag only.
        if (!isFallback && subLevel instanceof dev.ryanhcode.sable.sublevel.ServerSubLevel ship) {
            var level=ship.getLevel();
            var pos=new BlockPos.MutableBlockPos();
            boolean found=false;
            for (;minY<maxY;minY++) {
                scan: for(int x=(int)minX;x<maxX;x++) for(int z=(int)minZ;z<maxZ;z++) {
                    pos.set(x,(int)minY,z);
                    if (!level.hasChunkAt(pos)) continue;
                    var state=level.getBlockState(pos);
                    if (!state.isAir() && !state.is(com.toin.piratesableseas.navigation.Rig.RUDDER.block.get())
                            && !(state.getBlock() instanceof net.minecraft.world.level.block.LiquidBlock)) {
                        found=true;
                        break scan;
                    }
                }
                if (found) break;
            }
            if (!found) return new CachedHullData(java.util.List.of(),1,1,1,1,new Vector3d(),
                    minX,maxX,minZ,maxZ,true,gameTime);
        }
        double draft=sailingDraft(Math.max(1,(maxX-minX)*(maxZ-minZ)),Math.max(1,maxY-minY),getMass(subLevel));
        // If bounds have not changed, reuse existing points to preserve impact state machine without reset
        if (existingData != null && !existingData.isFallback() && !isFallback &&
            Math.abs(existingData.spanY()-(maxY-minY))<.1 &&
            Math.abs(existingData.defaultDraft()-draft)<.01 &&
            Math.abs(existingData.bMinX() - minX) < 0.1 &&
            Math.abs(existingData.bMaxX() - maxX) < 0.1 &&
            Math.abs(existingData.bMinZ() - minZ) < 0.1 &&
            Math.abs(existingData.bMaxZ() - maxZ) < 0.1) {
            return new CachedHullData(
                    existingData.points(), existingData.spanX(), existingData.spanY(), existingData.spanZ(),
                    existingData.defaultDraft(), existingData.comPlot(),
                    minX, maxX, minZ, maxZ, false, gameTime
            );
        }

        Vector3d com = getCenterOfMass(subLevel);
        double spanX = Math.max(1.0, maxX - minX);
        double spanY = Math.max(1.0, maxY - minY);
        double spanZ = Math.max(1.0, maxZ - minZ);

        // Check whether COM coordinates belong to the same reference frame as bounds.
        // If bounds is Overworld coordinates while COM is in plot coordinates, or if COM is uninitialized,
        // center points symmetrically around local (0,0) and place hull bottom at -spanY * 0.45.
        boolean comMatchesBounds = false;
        double localBottomY = -Math.max(0.5, spanY * 0.45);

        if (com != null && !Double.isNaN(com.x) && !Double.isNaN(com.y) && !Double.isNaN(com.z)) {
            if (com.x >= minX - 1.0 && com.x <= maxX + 1.0 &&
                com.y >= minY - 1.0 && com.y <= maxY + 1.0 &&
                com.z >= minZ - 1.0 && com.z <= maxZ + 1.0) {
                comMatchesBounds = true;
                localBottomY = Math.min(-0.5, minY - com.y);
            }
        }

        double minLocalX = comMatchesBounds ? (minX - com.x) : (-spanX * 0.5);
        double minLocalZ = comMatchesBounds ? (minZ - com.z) : (-spanZ * 0.5);

        // Number of evaluation points across width (X) and length (Z)
        // Explicitly includes all 4 corners, the perimeter edges, and interior keel points
        int countX = Math.max(3, Math.min(7, (int) Math.ceil(spanX / 1.5) + 1));
        int countZ = Math.max(3, Math.min(11, (int) Math.ceil(spanZ / 1.5) + 1));

        List<DynamicHullPoint> rawPoints = new ArrayList<>(countX * countZ);
        for (int ix = 0; ix < countX; ix++) {
            double fx = (countX == 1) ? 0.0 : ((double) ix / (countX - 1));
            double rx = minLocalX + fx * spanX;
            boolean isEdgeX = (ix == 0 || ix == countX - 1);

            for (int iz = 0; iz < countZ; iz++) {
                double fz = (countZ == 1) ? 0.0 : ((double) iz / (countZ - 1));
                double rz = minLocalZ + fz * spanZ;
                boolean isEdgeZ = (iz == 0 || iz == countZ - 1);

                // Compute outward unit normal in local space (pointing outward and downward into water)
                double nx = 0.0;
                double nz = 0.0;
                double ny = -1.0;

                if (isEdgeX || isEdgeZ) {
                    double normDistX = (spanX > 0.1) ? (rx / (spanX * 0.5)) : 0.0;
                    double normDistZ = (spanZ > 0.1) ? (rz / (spanZ * 0.5)) : 0.0;
                    nx = normDistX;
                    nz = normDistZ;
                }

                double len = Math.sqrt(nx * nx + ny * ny + nz * nz);
                if (len > 1e-6) {
                    nx /= len;
                    ny /= len;
                    nz /= len;
                } else {
                    ny = -1.0;
                }

                // Forward 35% of the hull length flagged as bow region
                boolean isBowRegion = (rz < minLocalZ + 0.35 * spanZ);

                rawPoints.add(new DynamicHullPoint(rx, localBottomY, rz, 1.0, nx, ny, nz, isBowRegion));
            }
        }

        // Normalize area weights so sum(areaWeight) == 1.0
        double weightPerPoint = 1.0 / Math.max(1, rawPoints.size());
        List<DynamicHullPoint> points = new ArrayList<>(rawPoints.size());
        for (DynamicHullPoint p : rawPoints) {
            points.add(p.withWeight(weightPerPoint));
        }

        double defaultDraft = draft;
        Vector3d comPlot = (com != null && comMatchesBounds) ? new Vector3d(com) : new Vector3d((minX + maxX) * 0.5, (minY + maxY) * 0.5, (minZ + maxZ) * 0.5);

        return new CachedHullData(
                points, spanX, spanY, spanZ, defaultDraft, comPlot,
                minX, maxX, minZ, maxZ, isFallback, gameTime
        );
    }

    private static double getBoundCoord(Object bounds, String name, boolean isMax) {
        double val = readRawBoundCoord(bounds, name);
        if (isMax && bounds != null) {
            String className = bounds.getClass().getSimpleName();
            // Integer block coordinate bounding boxes (BoundingBox3i, BoundingBox3ic, Minecraft BoundingBox)
            // have inclusive integer indices [min, max], where the outer physical boundary is max + 1.0.
            if (className.contains("3i") || className.contains("3ic") || className.equals("BoundingBox")) {
                val += 1.0;
            }
        }
        return val;
    }

    private static double readRawBoundCoord(Object bounds, String name) {
        if (bounds == null) return 0.0;
        try {
            Method m = bounds.getClass().getMethod(name);
            Object res = m.invoke(bounds);
            if (res instanceof Number n) return n.doubleValue();
        } catch (Throwable ignored) {}

        String getterName = "get" + Character.toUpperCase(name.charAt(0)) + name.substring(1);
        try {
            Method m = bounds.getClass().getMethod(getterName);
            Object res = m.invoke(bounds);
            if (res instanceof Number n) return n.doubleValue();
        } catch (Throwable ignored) {}

        Class<?> c = bounds.getClass();
        while (c != null && c != Object.class) {
            try {
                Field f = c.getDeclaredField(name);
                f.setAccessible(true);
                Object res = f.get(bounds);
                if (res instanceof Number n) return n.doubleValue();
            } catch (Throwable ignored) {}
            c = c.getSuperclass();
        }
        return 0.0;
    }

    private static double[][] quaternionToMatrix(Quaterniond q) {
        double qx = q.x(), qy = q.y(), qz = q.z(), qw = q.w();
        double[][] r = new double[3][3];

        r[0][0] = 1.0 - 2.0 * (qy * qy + qz * qz);
        r[0][1] = 2.0 * (qx * qy - qz * qw);
        r[0][2] = 2.0 * (qx * qz + qy * qw);

        r[1][0] = 2.0 * (qx * qy + qz * qw);
        r[1][1] = 1.0 - 2.0 * (qx * qx + qz * qz);
        r[1][2] = 2.0 * (qy * qz - qx * qw);

        r[2][0] = 2.0 * (qx * qz - qy * qw);
        r[2][1] = 2.0 * (qy * qz + qx * qw);
        r[2][2] = 1.0 - 2.0 * (qx * qx + qy * qy);

        return r;
    }

    private static WaveVec3 transformVector(double[][] r, WaveVec3 v) {
        return new WaveVec3(
                r[0][0] * v.x() + r[0][1] * v.y() + r[0][2] * v.z(),
                r[1][0] * v.x() + r[1][1] * v.y() + r[1][2] * v.z(),
                r[2][0] * v.x() + r[2][1] * v.y() + r[2][2] * v.z()
        );
    }
}
