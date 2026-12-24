package com.toin.piratesableseas.surf;

import com.toin.piratesableseas.ocean.GerstnerOcean;
import com.toin.piratesableseas.ocean.OceanConfig;
import com.toin.piratesableseas.ocean.RegionalSea;
import com.toin.piratesableseas.ocean.SeaSwell;
import net.minecraft.world.level.Level;

/**
 * The surf for everything that floats, swims or stands in it. It answers from the same tables and the same clock
 * that draw the waves, so what a player sees is what pushes them, and client and server agree without a packet.
 */
public final class SurfWater {
    /** One of the two worlds: the one on screen or the one of the server. Each belongs to a single thread. */
    static final class Side {
        volatile SurfField field;
        volatile Thread owner;
        /** The waves at two instants, since boats look one tick ahead. */
        private final SurfTrain[] trains = {new SurfTrain(), new SurfTrain()};
        private final OceanConfig[] winds = new OceanConfig[2];
        private int turn;
        /** The last answer. One creature asks about the same place up to six times in a tick. */
        private final SurfMotion.Sample last = new SurfMotion.Sample();
        private double lastX, lastZ, lastSeconds = Double.NaN;
        private SurfTile lastTile;
        private boolean lastFound;

        /** The waves as a giant wave leaves them at one place. Only used while there is one. */
        private final SurfTrain lifted = new SurfTrain();

        SurfTrain train(Level level, double x, double z, double seconds) {
            var train = train(x, z, seconds);
            if (!SeaSwell.walls(level)) return train;
            lifted.copy(train);
            lifted.lift(level, x, z);
            return lifted;
        }

        private SurfTrain train(double x, double z, double seconds) {
            var wind = RegionalSea.config(x, z);
            for (int i = 0; i < 2; i++) if (trains[i].seconds == seconds && winds[i] == wind) return trains[i];
            turn ^= 1;
            winds[turn] = wind;
            trains[turn].set(seconds, SurfTrain.offshore(wind.heightScale(), wind.windSpeed(), GerstnerOcean.getWeatherIntensity())
                    * SurfConfig.height(), -wind.windDirX(), -wind.windDirZ());
            return trains[turn];
        }
    }

    static final Side CLIENT = new Side(), SERVER = new Side();

    private SurfWater() {}

    private static Side side(Level level) {
        if (level == null || level.dimension() != Level.OVERWORLD || !SurfConfig.physics()) return null;
        var side = level.isClientSide ? CLIENT : SERVER;
        return side.field != null && side.owner == Thread.currentThread() ? side : null;
    }

    private static SurfTile tile(Side side, int x, int z) {
        var tile = side.field.at(x, z);
        if (tile == null) {
            if (side == SERVER) SurfServer.want(x, z);
            return null;
        }
        tile.used = SurfServer.clock;
        return tile.hasWaves ? tile : null;
    }

    /** Share of a full wave that can pass here, 0 to 1. Zero away from a beach that faces the open sea. */
    public static float activity(Level level, double x, double z) {
        var side = side(level);
        if (side == null) return 0;
        int ix = (int) Math.floor(x), iz = (int) Math.floor(z);
        var tile = tile(side, ix, iz);
        if (tile == null) return 0;
        int c = SurfTile.corner(ix - tile.x, iz - tile.z);
        return tile.time[c] == tile.time[c] && !tile.dry(ix, iz) ? tile.swell[c] : 0;
    }

    public static double height(Level level, double x, double z, long tick, float partial) {
        var side = side(level);
        return side != null && sample(level, side, x, z, (tick + (double) partial) / GerstnerOcean.TICKS_PER_SECOND) ? side.last.height : 0;
    }

    /** False, and nothing to add, out of reach of the surf. */
    public static boolean sample(Level level, double x, double z, long tick, float partial, SurfMotion.Sample out) {
        var side = side(level);
        if (side == null || !sample(level, side, x, z, (tick + (double) partial) / GerstnerOcean.TICKS_PER_SECOND)) {
            out.clear();
            return false;
        }
        out.copy(side.last);
        return true;
    }

    /** Whether any wave can reach this box. Asks for the squares it does not know yet. */
    static boolean near(Level level, double x0, double z0, double x1, double z1) {
        var side = side(level);
        if (side == null) return false;
        boolean any = false;
        for (int tx = (int) Math.floor(x0) >> 6; tx <= (int) Math.floor(x1) >> 6; tx++)
            for (int tz = (int) Math.floor(z0) >> 6; tz <= (int) Math.floor(z1) >> 6; tz++)
                any |= tile(side, tx << 6, tz << 6) != null;
        return any;
    }

    private static boolean sample(Level level, Side side, double x, double z, double seconds) {
        var tile = tile(side, (int) Math.floor(x), (int) Math.floor(z));
        if (tile == null) return false;
        if (x == side.lastX && z == side.lastZ && seconds == side.lastSeconds && tile == side.lastTile) return side.lastFound;
        side.lastX = x;
        side.lastZ = z;
        side.lastSeconds = seconds;
        side.lastTile = tile;
        return side.lastFound = SurfMotion.sample(tile, side.train(level, x, z, seconds), x, z, SurfConfig.current(), side.last);
    }

    /** The swash under somebody's feet. False on dry sand, or if they are not standing on it. */
    static boolean film(Level level, double x, double y, double z, long tick, SurfMotion.Film out) {
        var side = side(level);
        if (side == null || y > level.getSeaLevel() + 4.2 || y < level.getSeaLevel() - 1.2) return false;
        var tile = tile(side, (int) Math.floor(x), (int) Math.floor(z));
        return tile != null && tile.shoreCount > 0 && SurfMotion.film(tile, side.train(level, x, z, tick / GerstnerOcean.TICKS_PER_SECOND),
                x, y - level.getSeaLevel(), z, SurfConfig.current(), out);
    }
}
