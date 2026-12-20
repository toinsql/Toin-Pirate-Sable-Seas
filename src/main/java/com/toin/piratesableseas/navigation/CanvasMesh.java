package com.toin.piratesableseas.navigation;

import java.util.Arrays;

/** Local normal displacement. Pinned head, free foot, distance constraints on adjacent samples. */
final class CanvasMesh {
    private final double[] depth = new double[625], old = new double[625];
    private int size;
    private double last = Double.NaN;
    double opening;

    double z(int x, int y) { return depth[y * 25 + x]; }

    void update(double now, int cells, double target, double pressure, double height, double stiffness) {
        if (cells != size || !(now >= last && now - last < .5)) {
            Arrays.fill(depth,0);
            Arrays.fill(old,0);
            opening = target;
            last = now - .01667;
            size = cells;
        }
        for (int step = 0; step < 5 && last + 1./60 <= now; step++) {
            last += 1./60;
            opening += (target-opening)*.28;
            for (int y=1; y<=cells; y++) {
                double v = (double)y/cells;
                for (int x=0; x<=cells; x++) {
                    double u = (double)x/cells;
                    int i = y*25+x;
                    double billow = Math.sin(Math.PI*v*.87) * (.32+.68*Math.sin(Math.PI*u));
                    double flutter = Math.sin(last*8 + u*7 - v*9) * v * v * (.09+.07*Math.sin(last*2));
                    double goal = opening*(height*.24*billow*Math.tanh(pressure/8) + flutter)/stiffness;
                    double before = depth[i];
                    depth[i] += .91*(before-old[i]) + (goal-before)*.04;
                    old[i] = before;
                }
            }
            double limit = height * Math.max(.1,opening) / cells;
            for (int i=0;i<3;i++) for (int y=1;y<=cells;y++) for (int x=0;x<=cells;x++) {
                int a = y*25+x;
                constrain(a,a-25,limit,y==1);
                if (x>0) constrain(a,a-1,limit,false);
            }
        }
        last = Math.max(last,now-.01666);
    }

    private void constrain(int a,int b,double limit, boolean pinned) {
        double delta = depth[a]-depth[b];
        double correction = delta - Math.clamp(delta,-limit,limit);
        depth[a] -= pinned ? correction : correction*.5;
        if (!pinned) depth[b] += correction*.5;
    }
}
