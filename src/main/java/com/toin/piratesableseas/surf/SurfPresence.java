package com.toin.piratesableseas.surf;

/** Tells the older shore foam where the surf draws its own. Read on the render thread. */
public final class SurfPresence {
    private static volatile SurfField field;

    private SurfPresence() {}

    public static void show(SurfField shown) {
        field = shown;
    }

    public static boolean at(double x, double z) {
        var shown = field;
        if (shown == null) return false;
        int ix = (int) Math.floor(x), iz = (int) Math.floor(z);
        var tile = shown.at(ix, iz);
        return tile != null && tile.energy[SurfTile.corner(ix - tile.x, iz - tile.z)] > 0.05f;
    }
}
