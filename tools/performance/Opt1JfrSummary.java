import java.nio.file.Path;
import java.util.HashMap;
import java.util.Map;
import jdk.jfr.consumer.RecordedEvent;
import jdk.jfr.consumer.RecordedFrame;
import jdk.jfr.consumer.RecordingFile;

/** Read a JFR without exporting its stacks into a large JSON document. */
public final class Opt1JfrSummary {
    public static void main(String[] args) throws Exception {
        java.time.Instant from = args.length > 1 ? java.time.Instant.parse(args[1]) : java.time.Instant.MIN;
        java.time.Instant until = args.length > 2 ? java.time.Instant.parse(args[2]) : java.time.Instant.MAX;
        Map<String, Long> threads = new HashMap<>();
        Map<String, Long> render = new HashMap<>();
        Map<String, Long> server = new HashMap<>();
        Map<String, Long> allocations = new HashMap<>();
        Map<String, Long> allocationSites = new HashMap<>();
        Map<String, Long> allocationStacks = new HashMap<>();
        Map<String, long[]> threadAllocation = new HashMap<>();
        java.util.List<Double> tickAverages = new java.util.ArrayList<>();
        java.time.Instant first = java.time.Instant.MAX;
        java.time.Instant last = java.time.Instant.MIN;
        long gc = 0;
        double pauseMs = 0;
        try (RecordingFile file = new RecordingFile(Path.of(args[0]))) {
            while (file.hasMoreEvents()) {
                RecordedEvent event = file.readEvent();
                if (event.getStartTime().isBefore(from) || !event.getStartTime().isBefore(until)) continue;
                if (event.getStartTime().isBefore(first)) first = event.getStartTime();
                if (event.getStartTime().isAfter(last)) last = event.getStartTime();
                switch (event.getEventType().getName()) {
                    case "minecraft.ServerTickTime" -> tickAverages.add(event.getLong("averageTickDuration") / 1e6);
                    case "jdk.ThreadAllocationStatistics" -> {
                        var thread = event.getThread("thread");
                        if (thread != null) {
                            String key = thread.getJavaName() + "#" + thread.getJavaThreadId();
                            long nanos = event.getStartTime().getEpochSecond() * 1_000_000_000L + event.getStartTime().getNano();
                            long allocated = event.getLong("allocated");
                            long[] range = threadAllocation.computeIfAbsent(key, k -> new long[]{nanos, allocated, nanos, allocated});
                            if (nanos < range[0]) { range[0] = nanos; range[1] = allocated; }
                            if (nanos > range[2]) { range[2] = nanos; range[3] = allocated; }
                        }
                    }
                    case "jdk.ExecutionSample" -> {
                        String thread = event.getThread("sampledThread").getJavaName();
                        threads.merge(thread, 1L, Long::sum);
                        Map<String, Long> target = thread.equals("Render thread") ? render
                                : thread.equals("Server thread") ? server : null;
                        if (target != null && event.getStackTrace() != null) {
                            java.util.HashSet<String> seen = new java.util.HashSet<>();
                            for (RecordedFrame frame : event.getStackTrace().getFrames()) {
                                String method = frame.getMethod().getType().getName() + "." + frame.getMethod().getName();
                                if (seen.add(method)) target.merge(method, 1L, Long::sum);
                            }
                        }
                    }
                    case "jdk.ObjectAllocationSample" -> {
                        long weight = event.getLong("weight");
                        allocations.merge(event.getClass("objectClass").getName(), weight, Long::sum);
                        if (event.getStackTrace() != null) {
                            for (RecordedFrame frame : event.getStackTrace().getFrames()) {
                                String type = frame.getMethod().getType().getName();
                                if (type.startsWith("com.toin.piratesableseas.")) {
                                    allocationSites.merge(type + "." + frame.getMethod().getName(), weight, Long::sum);
                                    String stack = event.getClass("objectClass").getName() + ": "
                                            + event.getStackTrace().getFrames().stream().limit(8)
                                            .map(f -> f.getMethod().getType().getName() + "." + f.getMethod().getName())
                                            .collect(java.util.stream.Collectors.joining(" <- "));
                                    allocationStacks.merge(stack, weight, Long::sum);
                                    break;
                                }
                            }
                        }
                    }
                    case "jdk.GCPhasePause" -> { gc++; pauseMs += event.getDuration().toNanos() / 1e6; }
                    default -> {}
                }
            }
        }
        System.out.println("Event starts: " + first + " .. " + last);
        if (!tickAverages.isEmpty()) {
            tickAverages.sort(Double::compareTo);
            System.out.printf(java.util.Locale.ROOT,
                    "Server rolling-average tick samples: n=%d, median=%.3f, p95=%.3f, p99=%.3f ms (not individual tick percentiles)%n",
                    tickAverages.size(), percentile(tickAverages, 0.5), percentile(tickAverages, 0.95), percentile(tickAverages, 0.99));
        }
        threadAllocation.forEach((thread, range) -> {
            if ((thread.startsWith("Render thread#") || thread.startsWith("Server thread#")) && range[2] > range[0]) {
                System.out.printf(java.util.Locale.ROOT, "%s allocated %.3f MB/s over %.3f s%n", thread,
                        (range[3] - range[1]) * 1e3 / (range[2] - range[0]), (range[2] - range[0]) / 1e9);
            }
        });
        print("Execution samples by thread", threads, 12);
        print("Render inclusive samples (overlapping)", render, 30);
        print("Server inclusive samples (overlapping)", server, 20);
        Map<String, Long> modRender = new HashMap<>(render);
        modRender.keySet().removeIf(k -> !k.startsWith("com.toin.piratesableseas."));
        Map<String, Long> modServer = new HashMap<>(server);
        modServer.keySet().removeIf(k -> !k.startsWith("com.toin.piratesableseas."));
        print("Render mod inclusive samples (overlapping)", modRender, 25);
        print("Server mod inclusive samples (overlapping)", modServer, 25);
        print("Allocation sampled weights, bytes (estimates)", allocations, 15);
        print("First mod allocation site, sampled weights, bytes (estimates)", allocationSites, 15);
        System.out.println("Biome lookup allocation sampled weight, bytes (estimate): "
                + allocationSites.getOrDefault("com.toin.piratesableseas.ocean.OceanEnvironment.getBiomeSafely", 0L));
        print("Largest mod allocation stacks, sampled weights, bytes (estimates)", allocationStacks, 8);
        System.out.printf(java.util.Locale.ROOT, "GC pauses: %d; total pause ms: %.3f%n", gc, pauseMs);
    }

    private static double percentile(java.util.List<Double> sorted, double fraction) {
        return sorted.get(Math.max(0, (int) Math.ceil(sorted.size() * fraction) - 1));
    }

    private static void print(String title, Map<String, Long> counts, int limit) {
        System.out.println(title);
        counts.entrySet().stream().sorted(Map.Entry.<String, Long>comparingByValue().reversed())
                .limit(limit).forEach(e -> System.out.println(e.getValue() + " " + e.getKey()));
    }
}
