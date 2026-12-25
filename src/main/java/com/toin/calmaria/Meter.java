package com.toin.calmaria;

import java.util.Arrays;

/** How long each part of the server tick takes. Written and read on the server thread only. */
public final class Meter {
    public enum Phase {
        /** Sable's own native tick: ropes, joints and, without Calmaria, the water. */
        NATIVE_TICK("nativo, antes do passo"),
        NATIVE_STEP("nativo, passo da física"),
        WATER("água do Calmaria"),
        SECTIONS("terreno mandado pra física"),
        PHYSICS("física inteira do Sable"),
        SHIPS("Sable inteiro"),
        TRACKING("posições pros jogadores"),
        REST("repouso"),
        SAVE("salvar navios");

        public final String label;
        Phase(String label) { this.label=label; }
    }
    public static final int PHASES=Phase.values().length;
    /** One minute of ticks. */
    private static final int KEPT=1200;
    private static final long[] now=new long[PHASES];
    private static final float[][] past=new float[PHASES][KEPT];
    private static int ticks;

    public static void add(Phase phase,long nanos) { now[phase.ordinal()]+=nanos; }
    public static long since(long begin) { return System.nanoTime()-begin; }
    public static void endTick() {
        int at=ticks++%KEPT;
        for(int i=0;i<PHASES;i++) { past[i][at]=now[i]/1e6f; now[i]=0; }
    }
    public static void clear() { ticks=0; Arrays.fill(now,0); }
    /** Median, 95th percentile and peak in milliseconds of the last ticks. */
    public static double[] read(Phase phase,int last) {
        int n=Math.min(Math.min(ticks,KEPT),last);
        if(n==0) return new double[3];
        float[] v=new float[n];
        for(int i=0;i<n;i++) v[i]=past[phase.ordinal()][Math.floorMod(ticks-1-i,KEPT)];
        Arrays.sort(v);
        return new double[]{v[n/2],v[Math.min(n-1,(int)(n*.95))],v[n-1]};
    }
    private Meter() {}
}
