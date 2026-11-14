package com.toin.piratesableseas.client;

/** Render-thread draw marker; Iris attaches only the currently active program's listener. */
public final class OceanShaderPass {
    private static int value;
    private static Runnable listener;
    private OceanShaderPass() {}
    public static int get() { return value; }
    public static void listen(Runnable next) { listener = next; }
    public static void set(int next) {
        if (value == next) return;
        value = next;
        if (listener != null) listener.run();
    }
}
