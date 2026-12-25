package com.toin.piratesableseas.api.crew;

import dev.ryanhcode.sable.sublevel.ServerSubLevel;
import java.util.*;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.*;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.item.ItemStack;

/**
 * The rules of a robbery at sea. Sable Seas brings the thieves alongside, over the rail and home again. This decides
 * whether a ship can be robbed, where they look, how long it takes and what they carry away. Server thread only.
 */
public interface Robbery {
    /** One robbery, from the first leap to the last. */
    interface Heist {
        CrewedShip thieves();
        ServerSubLevel victim();
        /** The crew that is being robbed, empty on a player's ship. */
        Optional<CrewedShip> crew();
        /** Players aboard the victim or close to it. */
        List<ServerPlayer> witnesses();
        /** Stacks that went over the rail, and how many the ship file and the config allow. */
        int taken();
        int limit();
        long started();
        default ServerLevel level() { return thieves().level(); }
    }

    /** Asked before the thieves pick this ship, and again right before they leap. */
    default boolean allowed(Heist heist) { return true; }
    /** Plot positions of the victim worth a look, best first. Empty when there is nothing to take. */
    List<BlockPos> targets(Heist heist);
    /** Ticks one thief needs there. usual is what the ship file says. */
    default int effort(Heist heist,Mob thief,BlockPos at,int usual) { return usual; }
    /** Four times per second while a thief is busy there, with the share of the work that is done. For lockpicking bars, alarms and noise. */
    default void working(Heist heist,Mob thief,BlockPos at,double done) {}
    /** Takes something from there. What comes back travels in the thief's bag, falls with them and ends up in their hold. */
    List<ItemStack> take(Heist heist,Mob thief,BlockPos at);
    /** A thief is home with this. Change the list to change what goes into the hold. */
    default void delivered(Heist heist,Mob thief,List<ItemStack> loot) {}
    /** Everybody is back, or will never be. clean is false when somebody chased them off. */
    default void finished(Heist heist,boolean clean) {}
}
