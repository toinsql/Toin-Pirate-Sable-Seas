package com.toin.piratesableseas.crew;

import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.server.level.ServerLevel;

/** Empresta o mar aberto dos ensaios de casco aos ensaios de manobra. */
public final class Basin {
    private Basin() {}
    public static void sea(ServerLevel l) { OpenSea.sea(l); }
    public static double height(ServerLevel l,double x,double z) { return OpenSea.height(l,x,z); }
    public static void drop(dev.ryanhcode.sable.sublevel.ServerSubLevel ship) { OpenSea.drop(ship); }
    public static dev.ryanhcode.sable.sublevel.ServerSubLevel ready(ServerLevel l,String id,double x,double z,float heading) {
        var s=ShipLauncher.launch(l,net.minecraft.resources.ResourceLocation.parse(id),new net.minecraft.world.phys.Vec3(x,63,z),heading,
                com.toin.piratesableseas.api.crew.CrewedShipEvent.Spawning.Reason.API).orElseThrow();
        s.disband();
        return s.ship;
    }
}
