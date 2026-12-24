package com.toin.piratesableseas.crew;

/** The steps of serving a gun. Pure numbers, shared by the server, the renderer and the tests. */
public final class CannonDrill {
    public static final int READY=0, KICK=1, SWAB=2, POWDER=3, ROUND=4, RAM=5, RUN_OUT=6, EMPTY=7;
    /** Share of the reload that each step takes, from the kick to running the gun out. */
    private static final double[] SHARE={0,.10,.17,.17,.17,.19,.20,0};
    private CannonDrill() {}

    static int length(int phase,int reload) { return Math.max(4,(int)Math.round(SHARE[phase]*reload)); }
    static int after(int phase) { return phase==EMPTY?SWAB:phase==RUN_OUT?READY:phase+1; }
    /** What the barrel holds if the crew leaves right now: 0 nothing, 1 powder, 2 powder and shot. */
    static int charge(int phase) { return phase==READY || phase==RUN_OUT || phase==RAM?2:phase==ROUND?1:0; }

    /** 1 with the gun all the way in, 0 run out. */
    static float recoil(int phase,int ticks,int length,float current) {
        float t=length<=0?1:Math.min(1,(float)ticks/length);
        return switch(phase) {
            case KICK -> Math.max(current,1-(1-Math.min(1,ticks/4f))*(1-Math.min(1,ticks/4f)));
            case SWAB, POWDER, ROUND, RAM -> Math.min(1,current+.25f);
            case RUN_OUT -> 1-t*t*(3-2*t);
            default -> Math.max(0,current-.2f);
        };
    }
    /** How deep the rammer sits in the bore, 0 to 1. Two strokes for the swab, three for the ram. */
    static float rammer(int phase,float ticks,int length) {
        if(phase!=SWAB && phase!=RAM) return -1;
        float t=Math.clamp(ticks/Math.max(1,length),0,1);
        return .5f-.5f*(float)Math.cos(2*Math.PI*(phase==SWAB?2:3)*t);
    }
}
