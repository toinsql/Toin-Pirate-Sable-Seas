package com.toin.piratesableseas.client;

/** The three meshes share a centre. Each coarse edge spans four fine edges. */
record OceanSeam(float[] height, float[] foam, float[] storm, float[] whitecaps, float[] alpha, int[] light,
                 float[] red, float[] green, float[] blue) {
    void setColor(int index, int rgb) {
        red[index] = ((rgb >> 16) & 255) / 255.0f;
        green[index] = ((rgb >> 8) & 255) / 255.0f;
        blue[index] = (rgb & 255) / 255.0f;
    }

    void seal(int count, OceanSeam outer, int outerCount, boolean sealColor) {
        int last = count - 1;
        int min = (outerCount - 1 - last / 4) / 2;
        int max = outerCount - 1 - min;
        int first = min * outerCount + min;
        edge(0, 1, outer, first, 1, last, sealColor);
        edge(last * count, 1, outer, max * outerCount + min, 1, last, sealColor);
        edge(0, count, outer, first, outerCount, last, sealColor);
        edge(last, count, outer, min * outerCount + max, outerCount, last, sealColor);
    }

    void sealAlpha(int count, OceanSeam outer, int outerCount) {
        int last = count - 1;
        int min = (outerCount - 1 - last / 4) / 2;
        int max = outerCount - 1 - min;
        int first = min * outerCount + min;
        edgeAlpha(0, 1, outer, first, 1, last);
        edgeAlpha(last * count, 1, outer, max * outerCount + min, 1, last);
        edgeAlpha(0, count, outer, first, outerCount, last);
        edgeAlpha(last, count, outer, min * outerCount + max, outerCount, last);
    }

    private void edgeAlpha(int dst, int stride, OceanSeam outer, int src, int step, int last) {
        for (int i = 0; ; i += 4, dst += stride * 4, src += step) {
            alpha[dst] = outer.alpha[src];
            if (i >= last) return;
            for (int d = 1; d < 4; d++)
                alpha[dst + d * stride] = (1 - d * 0.25f) * outer.alpha[src] + d * 0.25f * outer.alpha[src + step];
        }
    }

    private void edge(int dst, int stride, OceanSeam outer, int src, int step, int last, boolean sealColor) {
        for (int i = 0; i <= last; i += 4, dst += stride * 4, src += step) {
            // Keep the independently sampled packed light between shared vertices.
            light[dst] = outer.light[src];
            height[dst] = outer.height[src];
            foam[dst] = outer.foam[src];
            storm[dst] = outer.storm[src];
            whitecaps[dst] = outer.whitecaps[src];
            alpha[dst] = outer.alpha[src];
            if (sealColor) {
                red[dst] = outer.red[src];
                green[dst] = outer.green[src];
                blue[dst] = outer.blue[src];
            }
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
                if (sealColor) {
                    red[v] = (1 - t) * outer.red[src] + t * outer.red[next];
                    green[v] = (1 - t) * outer.green[src] + t * outer.green[next];
                    blue[v] = (1 - t) * outer.blue[src] + t * outer.blue[next];
                }
            }
        }
    }
}
