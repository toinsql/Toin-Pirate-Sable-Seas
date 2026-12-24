package com.toin.piratesableseas.api.crew;

import dev.ryanhcode.sable.sublevel.ServerSubLevel;
import java.util.Optional;
import net.minecraft.core.BlockPos;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.phys.Vec3;

/**
 * A place where one crew member works. While somebody holds it, Sable Seas plays the machine for them:
 * the blocks are stand-ins that move, load and fire on their own. Left alone, they become real again.
 */
public interface CrewStation {
    enum Kind { HELM, CANNON, SAIL, CAPSTAN, SWEEP, PUMP, POST }

    Kind kind();
    ServerSubLevel ship();
    /** Plot position of the wheel, gun carriage or winch. */
    BlockPos pos();
    /** Where the worker's feet go, in plot coordinates. */
    Vec3 standing();
    Optional<Mob> worker();
    /** True while the blocks are stand-ins. */
    boolean simulated();
    /** False once the machine was broken or taken away. */
    boolean valid();

    interface Helm extends CrewStation {
        /** Degrees of rudder, -45 to 45, positive to starboard. Only the look: {@link CrewedShip#course} moves the ship. */
        void rudder(double degrees);
        double rudder();
    }

    interface Cannon extends CrewStation {
        boolean loaded();
        /** Turns the gun towards a point in the world that moves at the given blocks per tick. False when out of arc or range. */
        boolean aim(Vec3 target,Vec3 velocity);
        /** True when the bore is on the last aim. */
        boolean laid();
        /** Fires if loaded. The gunner reloads by himself. */
        boolean fire();
    }

    interface Capstan extends CrewStation {
        /** Home, with the ship free to go. */
        boolean raised();
        /** Lets it go. False without an anchor on the rope, or when it is already down. */
        boolean drop();
        /** One tick of pushing at the handles. Called by itself while a crew member works here and the ship wants to leave. */
        void weigh();
    }

    /** A thwart with the sweeps on both sides of it. */
    interface Sweep extends CrewStation {
        /** One tick of rowing: ahead 1, 0 or -1, turn 1 to starboard or -1 to port. Only the look while {@link CrewedShip#course} moves the ship. */
        void row(int ahead,int turn);
    }

    interface Pump extends CrewStation {
        /** One tick at the brake. Returns the cells of water thrown out. A crew with water in the hold does it by itself. */
        double pump();
    }

    interface Sail extends CrewStation {
        /** Share of canvas set, 0 furled and 1 full. */
        void canvas(double share);
        double canvas();
        /** Degrees of yard, -75 to 75. */
        void brace(double degrees);
        /** 0 when shot away. */
        double condition();
    }
}
