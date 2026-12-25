package com.toin.calmaria;

import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.player.Player;

/**
 * How far from a player the server still tells about ships. Sable sends every ship within the same distance to everybody. A
 * ship that lies beyond the chunks a player can see only costs memory and network there.
 */
public final class Reach {
    /** Blocks beyond the last chunk. Ships are measured from their middle, and masts show over the horizon. */
    public static double of(Player player) {
        if(!(player instanceof ServerPlayer p) || !Settings.reach()) return Double.MAX_VALUE/4;
        int seen=Math.min(p.getServer().getPlayerList().getViewDistance(),Math.max(2,p.requestedViewDistance()));
        return Math.max(96,seen*16+Settings.reachMargin());
    }
    private Reach() {}
}
