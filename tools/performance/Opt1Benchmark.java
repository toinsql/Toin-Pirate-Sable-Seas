import com.toin.piratesableseas.ocean.FoamField;
import com.toin.piratesableseas.ocean.EnclosureMath;
import com.toin.piratesableseas.ocean.GerstnerOcean;
import com.sun.management.ThreadMXBean;
import java.lang.management.ManagementFactory;
import java.lang.reflect.Method;
import java.util.Arrays;
import java.util.Locale;

/** Isolated CPU/allocation experiment, not a game FPS or tick benchmark. */
public final class Opt1Benchmark {
    private static volatile double sink;
    private static final int WARMUP = 100_000;
    private static final int BATCHES = 20;
    private static final int OPERATIONS = 10_000;

    @FunctionalInterface
    private interface Query {
        double run(int index) throws Exception;
    }

    public static void main(String[] args) throws Exception {
        Locale.setDefault(Locale.ROOT);
        GerstnerOcean.resetToDefaultOctaves();
        double[] rest = new double[2];
        FoamField field = new FoamField();
        field.injectFoam(0, 0, 0.85f);
        Method shift = FoamField.class.getDeclaredMethod("shiftGrid", int.class, int.class);
        shift.setAccessible(true);
        // Pre-box arguments so reflective invocation does not allocate per operation.
        Object[] right = {1, -1};
        Object[] left = {-1, 1};
        System.out.println("case,median_ns_per_op,p95_batch_ns_per_op,min_ns_per_op,max_ns_per_op,bytes_per_op,gc_count,gc_ms");
        measure("full-height", i -> GerstnerOcean.getWaveHeight(x(i), z(i), 1200 + i / 1024, 0.375f));
        measure("render-height-buffer", i -> GerstnerOcean.getWaveHeightNoAlloc(x(i), z(i), 1200 + i / 1024, 0.375f, rest));
        measure("fast-height", i -> GerstnerOcean.getWaveHeightFast(x(i), z(i), 1200 + i / 1024, 0.375f));
        measure("lod-height-all-octaves", i -> GerstnerOcean.getWaveHeightFast(x(i), z(i), 1200 + i / 1024, 0.375f, 8));
        measure("crest-foam", i -> GerstnerOcean.getCrestFoam(x(i), z(i), 60.0 + i / 20480.0, 8));
        EnclosureMath.SolidGridQuery coast = (x, z) -> x >= 0;
        measure("coast-cluster-nine", i -> EnclosureMath.hasConnectedCluster(coast, 0, i & 31, 9) ? 1 : 0);
        measure("foam-scroll-reflective", i -> {
            shift.invoke(field, (i & 1) == 0 ? right : left);
            return field.getFoam(0, 0);
        });
        System.out.println("checksum=" + sink);
    }

    private static double x(int i) { return (i % 257) * 0.75 - 96.125; }
    private static double z(int i) { return ((i * 31) % 251) * 0.75 - 94.375; }

    private static void measure(String name, Query query) throws Exception {
        for (int i = 0; i < WARMUP; i++) sink += query.run(i);
        ThreadMXBean bean = (ThreadMXBean) ManagementFactory.getThreadMXBean();
        bean.setThreadAllocatedMemoryEnabled(true);
        long thread = Thread.currentThread().threadId();
        double[] times = new double[BATCHES];
        long gcCount = gcCount();
        long gcMs = gcMs();
        long bytes = bean.getThreadAllocatedBytes(thread);
        for (int batch = 0; batch < BATCHES; batch++) {
            double sum = 0;
            long start = System.nanoTime();
            for (int i = 0; i < OPERATIONS; i++) sum += query.run(i);
            times[batch] = (System.nanoTime() - start) / (double) OPERATIONS;
            sink = sum;
        }
        bytes = bean.getThreadAllocatedBytes(thread) - bytes;
        Arrays.sort(times);
        System.out.printf("%s,%.2f,%.2f,%.2f,%.2f,%.2f,%d,%d%n", name,
                (times[9] + times[10]) / 2, times[18], times[0], times[19],
                bytes / (double) (BATCHES * OPERATIONS), gcCount() - gcCount, gcMs() - gcMs);
    }

    private static long gcCount() {
        return ManagementFactory.getGarbageCollectorMXBeans().stream().mapToLong(b -> b.getCollectionCount()).sum();
    }

    private static long gcMs() {
        return ManagementFactory.getGarbageCollectorMXBeans().stream().mapToLong(b -> b.getCollectionTime()).sum();
    }
}
