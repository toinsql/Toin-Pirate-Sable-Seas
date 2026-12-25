package com.toin.calmaria;

import net.minecraft.server.MinecraftServer;

/** Whether the server is so close to its limit that the physics should take one step a tick instead of two. */
public final class Relief {
    private static boolean on;
    private static int seen=-1;
    public static boolean on(MinecraftServer server) {
        if(!Settings.relief()) return on=false;
        // The mean of the last hundred ticks does not change much within one second.
        if(server.getTickCount()/20!=seen) {
            seen=server.getTickCount()/20;
            double ms=server.getAverageTickTimeNanos()/1e6;
            boolean was=on;
            on=ms>Settings.busyAt()-(on?10:0);
            if(on!=was) CalmariaMod.LOG.info(on?"Servidor em {} ms por tick: a física passa a dar um passo por tick":"Servidor em {} ms por tick: a física volta a dar todos os passos",Math.round(ms));
        }
        return on;
    }
    static void clear() { on=false; seen=-1; }
    private Relief() {}
}
