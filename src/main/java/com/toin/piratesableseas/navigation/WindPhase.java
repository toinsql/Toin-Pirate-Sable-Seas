package com.toin.piratesableseas.navigation;

/** Integrate only elapsed time. Multiplying world age by the current gust made ribbons jump. */
final class WindPhase {
    private double last=Double.NaN;
    private double phase;

    double advance(double now,double cyclesPerSecond) {
        double dt=now-last;
        last=now;
        if(dt>0 && dt<=.5) phase+=dt*cyclesPerSecond;
        return phase;
    }
}
