package com.toin.piratesableseas.api.crew;

import dev.ryanhcode.sable.sublevel.ServerSubLevel;
import java.util.*;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.*;
import net.minecraft.world.phys.Vec3;

/** A ship with crew aboard. Valid until {@link #active()} turns false: crew gone, ship sunk or unloaded. */
public interface CrewedShip {
    enum Mood { PATROL, CHASE, ENGAGE, EVADE, REPAIR, STRUCK, SINKING, MANUAL }

    boolean active();
    /** The data file it came from, empty for ships crewed through the API. */
    Optional<ResourceLocation> definition();
    ServerLevel level();
    ServerSubLevel ship();
    String faction();

    /** World position of the ship's centre, its way in blocks per tick and its heading in Minecraft degrees. */
    Vec3 position();
    Vec3 velocity();
    double heading();
    double speedLimit();
    /** Share of the hold under water, 0 to 1. */
    double flooding();

    List<Mob> crew();
    List<CrewStation> stations();
    Mood mood();
    void mood(Mood mood);

    /** Course for the pilot. Obstacles are still avoided unless careful is false. Throttle runs from 0 to 1. */
    void course(double heading,double throttle,boolean careful);
    /** Sails there around land and shoals, then keeps station. */
    void sailTo(Vec3 destination,double throttle);

    /** Adds a mob to the crew. It walks to free posts and works them until released or killed. */
    boolean hire(Mob mob,Role role);
    /** Sends a crew member to one post and keeps it there. Null lets the captain decide again. */
    boolean assign(Mob mob,CrewStation station);
    /** Gives the mob its own mind back. */
    void release(Mob mob);

    /** The ship or creature under attack, if any. */
    Optional<Entity> target();
    void target(LivingEntity target);
    /** Hands every machine back as real blocks and frees the crew. The ship becomes an ordinary Sable ship. */
    void disband();

    enum Role { CAPTAIN, HELMSMAN, GUNNER, SAILOR, LOOKOUT, MARINE }
}
