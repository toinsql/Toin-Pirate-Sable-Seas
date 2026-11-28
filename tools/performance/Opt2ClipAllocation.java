import com.sun.management.ThreadMXBean;
import com.toin.piratesableseas.hull.HullInteriorMap;
import com.toin.piratesableseas.hull.HullQuadClip;
import java.lang.management.ManagementFactory;
import java.util.Locale;

class Opt2ClipAllocation {
    private static final int WARMUP = 800;
    private static final int COUNT = 1600;
    private static final double[][] CORNERS = {{0, 0, 0}, {0, 0, 1}, {1, 0, 1}, {1, 0, 0}};
    private static final HullInteriorMap.Box BOX = new HullInteriorMap.Box(0, -1, 0, 0.37, 1, 1);
    private static volatile HullQuadClip sink;

    private static long sample(boolean reuse, HullQuadClip scratch, int count) {
        long checksum = 0;
        for (int i = 0; i < count; i++) {
            HullQuadClip clip = reuse ? scratch : new HullQuadClip();
            clip.reset();
            clip.subtract(CORNERS, BOX);
            checksum += Float.floatToIntBits(clip.u(0, 0)) + clip.polygonCount();
            sink = clip;
        }
        return checksum;
    }

    public static void main(String[] args) {
        boolean reuse = Boolean.parseBoolean(args[0]);
        HullQuadClip scratch = new HullQuadClip();
        sample(reuse, scratch, WARMUP);
        ThreadMXBean bean = (ThreadMXBean) ManagementFactory.getThreadMXBean();
        bean.setThreadAllocatedMemoryEnabled(true);
        long id = Thread.currentThread().threadId();
        long from = bean.getThreadAllocatedBytes(id);
        long checksum = sample(reuse, scratch, COUNT);
        long bytes = bean.getThreadAllocatedBytes(id) - from;
        System.out.printf(Locale.ROOT, "reuse=%s samples=%d bytes/call=%.1f checksum=%d%n",
                reuse, COUNT, bytes / (double) COUNT, checksum);
    }
}
