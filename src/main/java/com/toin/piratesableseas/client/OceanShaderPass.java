package com.toin.piratesableseas.client;

/** Render-thread draw marker; Iris attaches only the currently active program's listener. */
public final class OceanShaderPass {
    private static int value;
    private static Runnable listener;
    private static int materialBuffers;
    private OceanShaderPass() {}
    public static int get() { return value; }
    public static void listen(Runnable next) { listener = next; }
    private static boolean photon;
    public static void resetMaterials() { materialBuffers = 0; photon = false; }
    public static void photonWaterPatched() { photon = true; }
    static boolean lateFoam() { return photon; }
    public static void materialPatched(String path) {
        if (path.equals("/world0/gbuffers_entities.fsh")) materialBuffers |= 1;
        if (path.equals("/world0/gbuffers_block.fsh")) materialBuffers |= 2;
    }
    public static boolean materialBuffersReady() { return materialBuffers == 3; }
    public static void set(int next) {
        if (value == next) return;
        value = next;
        if (listener != null) listener.run();
    }
}
