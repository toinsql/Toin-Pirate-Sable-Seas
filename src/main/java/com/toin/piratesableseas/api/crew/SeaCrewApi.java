package com.toin.piratesableseas.api.crew;

import com.toin.piratesableseas.crew.*;
import dev.ryanhcode.sable.sublevel.*;
import java.util.*;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.phys.Vec3;

/**
 * Entry point for other mods. Ships themselves are data: put a file in data/yourmod/sableseas_ships and
 * a structure in data/yourmod/structure, and it spawns, sails and fights without code.
 * Everything here runs on the server thread.
 */
public final class SeaCrewApi {
    private SeaCrewApi() {}

    /** Ids of every ship that can be spawned now. */
    public static Set<ResourceLocation> ships() { return ShipDefinitions.all().keySet(); }
    /** A ship described in code instead of JSON. A data file with the same id replaces it. */
    public static void registerShip(ResourceLocation id,ShipDefinition ship) { ShipDefinitions.register(id,ship); }
    /** A captain other ships can ask for with "behavior": {"brain": "yourmod:name"}. */
    public static void registerBrain(ResourceLocation id,CaptainBrain.Factory brain) { CrewFleet.registerBrain(id,brain); }

    /** Launches a ship on the water at that column. Empty when unknown, cancelled or without water. */
    public static Optional<CrewedShip> spawn(ServerLevel level,ResourceLocation ship,Vec3 at,float heading) {
        return ShipLauncher.launch(level,ship,at,heading,CrewedShipEvent.Spawning.Reason.API).map(s->s);
    }
    public static Collection<CrewedShip> active(ServerLevel level) { return List.copyOf(CrewFleet.of(level).ships()); }
    public static Optional<CrewedShip> crewOf(SubLevel ship) { return Optional.ofNullable(CrewFleet.crew(ship)); }

    /**
     * Opens any ship to NPC hands, a player's ship included. Nobody commands it: use {@link CrewedShip#hire},
     * {@link CrewedShip#assign} and {@link CrewedShip#course}, or give it a captain with {@link #command}.
     * Returns the existing crew when there is one.
     */
    public static CrewedShip crew(ServerSubLevel ship,String faction) { return CrewFleet.of(ship.getLevel()).open(ship,faction); }
    /** Puts a registered brain in charge, or takes it away with null. */
    public static boolean command(CrewedShip ship,ResourceLocation brain) { return CrewFleet.command(ship,brain); }

    /** Shortcut for one NPC and one machine: opens the ship if needed, hires the mob and sends it to that station. */
    public static boolean work(Mob mob,CrewStation station,String faction) {
        var crew=crew(station.ship(),faction);
        return crew.hire(mob,switch(station.kind()) {
            case HELM -> CrewedShip.Role.HELMSMAN;
            case CANNON -> CrewedShip.Role.GUNNER;
            case SAIL -> CrewedShip.Role.SAILOR;
            case POST -> CrewedShip.Role.MARINE;
        }) && crew.assign(mob,station);
    }
}
