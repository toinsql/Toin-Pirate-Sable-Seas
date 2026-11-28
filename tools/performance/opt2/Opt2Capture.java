package com.toin.piratesableseas.qa;

import com.toin.piratesableseas.flood.ShipFloodManager;
import java.io.BufferedWriter;
import java.io.IOException;
import java.lang.management.ManagementFactory;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.Duration;
import java.util.Locale;
import java.util.concurrent.TimeUnit;
import jdk.jfr.Configuration;
import jdk.jfr.Recording;
import net.minecraft.client.Minecraft;
import net.minecraft.client.Screenshot;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerPlayer;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.RenderFrameEvent;
import net.neoforged.neoforge.event.tick.ServerTickEvent;
import org.lwjgl.opengl.GL;
import org.lwjgl.opengl.GL33C;

@EventBusSubscriber(modid = "sableseas", value = Dist.CLIENT)
public final class Opt2Capture {
    private static final String SCENE = System.getProperty("opt2.scene");
    private static final boolean GPU_TIMING = Boolean.getBoolean("opt2.gpu");
    private static final boolean TIMING_ONLY = Boolean.getBoolean("opt2.timingOnly");
    private static final String FLOOD_SHIP = "766dca7b-aa06-47cf-8584-a4c9be90ea63";
    private static final long WARMUP = TimeUnit.SECONDS.toNanos(35);
    private static final long SAMPLE = TimeUnit.SECONDS.toNanos(35);
    private static final long[] FRAMES = new long[10_000];
    private static final long[] TICKS = new long[10_000];
    private static final long[] TICK_STARTS = new long[10_000];
    private static final long[] RENDER_CPU = new long[10_000];
    private static final long[] GPU = new long[10_000];
    private static volatile long ready;
    private static volatile long start;
    private static long previousFrame;
    private static long tickStart;
    private static int frames;
    private static volatile int ticks;
    private static int gpuFrames;
    private static int renderCpuFrames;
    private static long renderCpuStart = -1;
    private static GpuTimer gpuTimer;
    private static boolean floodApplied;
    private static boolean finished;
    private static Recording recording;

    @SubscribeEvent
    public static void tickPre(ServerTickEvent.Pre event) {
        tickStart = System.nanoTime();
    }

    @SubscribeEvent
    public static void tickPost(ServerTickEvent.Post event) {
        long now = System.nanoTime();
        long sampleStart = start;
        if (sampleStart != 0 && tickStart >= sampleStart && now < sampleStart + SAMPLE && ticks < TICKS.length) {
            TICK_STARTS[ticks] = tickStart - sampleStart;
            TICKS[ticks] = now - tickStart;
            ticks++;
        }
        MinecraftServer server = event.getServer();
        if (ready != 0) {
            if (SCENE.equals("ship-flood") && !floodApplied && start == 0
                    && ShipFloodManager.fill(server.overworld(), FLOOD_SHIP, 0.5f)) {
                floodApplied = true;
                System.out.println("OPT2_FLOOD " + ShipFloodManager.status(server.overworld(), FLOOD_SHIP));
            }
            return;
        }
        var level = server.overworld();
        for (ServerPlayer player : server.getPlayerList().getPlayers()) {
            if (player.isRemoved()) continue;
            command(server, "gamerule doDaylightCycle false");
            command(server, "gamerule doWeatherCycle false");
            command(server, "time set noon");
            command(server, "weather clear 1000000");
            if (SCENE.equals("ship") || SCENE.equals("ship-flood") || SCENE.equals("sea")) {
                command(server, "gamemode spectator @p");
                if (!SCENE.equals("sea")) {
                    command(server, "tp @p 718 74 -1439 40 35");
                } else {
                    command(server, "tp @p 720 70 -1515 0 25");
                }
                command(server, "sableseas wave height 5");
            }
            System.out.printf(Locale.ROOT, "OPT2_SETUP scene=%s seed=%d camera=%s yaw=%f pitch=%f biome=%s%n",
                    SCENE, level.getSeed(), player.position(), player.getYRot(), player.getXRot(),
                    level.getBiome(player.blockPosition()).unwrapKey());
            ready = System.nanoTime();
            break;
        }
    }

    @SubscribeEvent
    public static void renderPre(RenderFrameEvent.Pre event) {
        if (!GPU_TIMING || finished || start == 0) return;
        long now = System.nanoTime();
        if (now < start || now >= start + SAMPLE) return;
        renderCpuStart = ManagementFactory.getThreadMXBean().getCurrentThreadCpuTime();
        if (GL.getCapabilities().OpenGL33) {
            if (gpuTimer == null) gpuTimer = new GpuTimer();
            gpuTimer.begin();
        }
    }

    @SubscribeEvent
    public static void render(RenderFrameEvent.Post event) throws Exception {
        Minecraft client = Minecraft.getInstance();
        long now = System.nanoTime();
        if (gpuTimer != null) gpuTimer.end();
        if (renderCpuStart >= 0) {
            if (now < start + SAMPLE && renderCpuFrames < RENDER_CPU.length) {
                RENDER_CPU[renderCpuFrames++] = ManagementFactory.getThreadMXBean().getCurrentThreadCpuTime() - renderCpuStart;
            }
            renderCpuStart = -1;
        }
        if (finished || ready == 0 || client.level == null || client.player == null || now - ready < WARMUP) return;
        if (start == 0) {
            var window = client.getWindow();
            System.out.printf(Locale.ROOT, "OPT2_SAMPLE %dx%d mods=%s heapMaxMiB=%.0f%n",
                    window.getWidth(), window.getHeight(), net.neoforged.fml.ModList.get().getMods().stream()
                    .map(mod -> mod.getModId() + "=" + mod.getVersion()).toList(),
                    Runtime.getRuntime().maxMemory() / 1048576.0);
            if (!TIMING_ONLY) {
                recording = new Recording(Configuration.getConfiguration("profile"));
                recording.setDestination(Path.of("live.jfr"));
                recording.setDumpOnExit(true);
                recording.enable("jdk.ExecutionSample").withPeriod(Duration.ofMillis(5));
                recording.enable("jdk.NativeMethodSample").withPeriod(Duration.ofMillis(10));
                recording.start();
            }
            start = System.nanoTime() + TimeUnit.SECONDS.toNanos(3);
        }
        if (now >= start + SAMPLE + TimeUnit.MILLISECONDS.toNanos(250)) {
            finished = true;
            if (recording != null) {
                recording.stop();
                recording.close();
            }
            write("frames.csv", FRAMES, frames);
            write("ticks.csv", TICKS, ticks);
            write("tick-starts.csv", TICK_STARTS, ticks);
            if (renderCpuFrames > 0) write("render-cpu.csv", RENDER_CPU, renderCpuFrames);
            if (gpuTimer != null) {
                gpuTimer.close();
                gpuTimer = null;
                if (gpuFrames > 0) write("gpu.csv", GPU, gpuFrames);
            }
            if (GPU_TIMING) {
                try (var image = Screenshot.takeScreenshot(client.getMainRenderTarget())) {
                    image.writeToFile(Path.of("sample-end.png"));
                }
            }
            System.out.printf(Locale.ROOT, "OPT2_DONE frames=%d ticks=%d heapUsedMiB=%.1f%n", frames, ticks,
                    (Runtime.getRuntime().totalMemory() - Runtime.getRuntime().freeMemory()) / 1048576.0);
            client.stop();
        } else if (now >= start && now < start + SAMPLE && previousFrame >= start && frames < FRAMES.length) {
            FRAMES[frames++] = now - previousFrame;
        }
        previousFrame = now;
    }

    private static void write(String name, long[] values, int count) throws IOException {
        try (BufferedWriter file = Files.newBufferedWriter(Path.of(name))) {
            for (int i = 0; i < count; i++) {
                file.write(Long.toString(values[i]));
                file.newLine();
            }
        }
    }

    private static void command(MinecraftServer server, String command) {
        server.getCommands().performPrefixedCommand(server.createCommandSourceStack(), command);
    }

    private static final class GpuTimer {
        private final int[] beginQueries = new int[16];
        private final int[] endQueries = new int[16];
        private int oldest;
        private int pending;
        private int current = -1;

        GpuTimer() {
            GL33C.glGenQueries(beginQueries);
            GL33C.glGenQueries(endQueries);
        }

        void begin() {
            collect();
            if (pending == beginQueries.length) return;
            current = (oldest + pending) % beginQueries.length;
            GL33C.glQueryCounter(beginQueries[current], GL33C.GL_TIMESTAMP);
        }

        void end() {
            if (current < 0) return;
            GL33C.glQueryCounter(endQueries[current], GL33C.GL_TIMESTAMP);
            current = -1;
            pending++;
        }

        private void collect() {
            while (pending > 0 && GL33C.glGetQueryObjecti(endQueries[oldest], GL33C.GL_QUERY_RESULT_AVAILABLE) != 0) {
                long from = GL33C.glGetQueryObjectui64(beginQueries[oldest], GL33C.GL_QUERY_RESULT);
                long to = GL33C.glGetQueryObjectui64(endQueries[oldest], GL33C.GL_QUERY_RESULT);
                if (to >= from && gpuFrames < GPU.length) GPU[gpuFrames++] = to - from;
                oldest = (oldest + 1) % beginQueries.length;
                pending--;
            }
        }

        void close() {
            collect();
            GL33C.glDeleteQueries(beginQueries);
            GL33C.glDeleteQueries(endQueries);
        }
    }
}
