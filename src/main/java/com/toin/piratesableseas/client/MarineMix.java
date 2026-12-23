package com.toin.piratesableseas.client;

/** Distances are in blocks. Speed is measured in blocks per second. */
final class MarineMix {
    private MarineMix() {}

    static double fade(double distance, double full, double silent) {
        double t=Math.clamp((distance-full)/(silent-full),0,1);
        return 1-t*t*(3-2*t);
    }

    static double breakers(double water, double land) {
        return fade(water,5,44)*fade(land,5,39);
    }

    static double swell(double height,double wind,double weather) {
        return Math.clamp(.12+.42*Math.sqrt(Math.max(0,height*weather))+.021*wind*weather,.15,1.45);
    }

    static double wash(double speed, double beam, double swell) {
        double motion=1-fade(speed,.16,5.8);
        double size=.58+.42*Math.clamp(beam/4,0,1);
        return size*(.07*swell+(.26+.28*swell)*Math.sqrt(motion));
    }
}
