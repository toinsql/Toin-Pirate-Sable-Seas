package com.toin.piratesableseas.client;

/** The three meshes share a centre. Each coarse edge spans four fine edges. */
record OceanSeam(float[] height, float[] foam, float[] storm, float[] whitecaps, float[] alpha, int[] light) {
    void seal(int count, OceanSeam outer, int outerCount) {
        int last = count - 1;
        int min = (outerCount - 1 - last / 4) / 2;
        int max = outerCount - 1 - min;
        int first = min * outerCount + min;
        edge(0, 1, outer, first, 1, last);
        edge(last * count, 1, outer, max * outerCount + min, 1, last);
        edge(0, count, outer, first, outerCount, last);
        edge(last, count, outer, min * outerCount + max, outerCount, last);
    }

    private void edge(int dst, int stride, OceanSeam outer, int src, int step, int last) {
        for (int i = 0; i <= last; i += 4, dst += stride * 4, src += step) {
            // Keep the independently sampled packed light between shared vertices.
            light[dst] = outer.light[src];
            height[dst] = outer.height[src];
            foam[dst] = outer.foam[src];
            storm[dst] = outer.storm[src];
            whitecaps[dst] = outer.whitecaps[src];
            alpha[dst] = outer.alpha[src];
            if (i == last) break;
            int next = src + step;
            for (int d = 1; d < 4; d++) {
                float t = d * 0.25f;
                int v = dst + d * stride;
                height[v] = (1 - t) * outer.height[src] + t * outer.height[next];
                foam[v] = (1 - t) * outer.foam[src] + t * outer.foam[next];
                storm[v] = (1 - t) * outer.storm[src] + t * outer.storm[next];
                whitecaps[v] = (1 - t) * outer.whitecaps[src] + t * outer.whitecaps[next];
                alpha[v] = (1 - t) * outer.alpha[src] + t * outer.alpha[next];
            }
        }
    }
}
