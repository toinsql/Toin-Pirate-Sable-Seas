package com.toin.piratesableseas.api.crew;

import net.minecraft.nbt.CompoundTag;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.player.Player;

/** What a kind of ship does with its day besides sailing and fighting: rob, fish, deliver, heal. One object per ship. */
@FunctionalInterface
public interface ShipHabit {
    /** Every five ticks, after the captain looked around. True keeps the captain's hands off the helm until the next call. */
    boolean think(CrewedShip ship);
    /** Every tick. For music and other things that cannot wait. */
    default void tick(CrewedShip ship) {}
    /** A player used one of the crew. True when that was meant for this habit. */
    default boolean talk(CrewedShip ship,Mob mob,Player player,InteractionHand hand) { return false; }
    /** The crew gave up, died or was sent home. */
    default void end(CrewedShip ship) {}
    default CompoundTag save() { return new CompoundTag(); }
    default void load(CompoundTag tag) {}

    @FunctionalInterface interface Factory<T> { ShipHabit create(CrewedShip ship,T settings); }
}
