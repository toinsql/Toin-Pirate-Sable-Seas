package com.toin.piratesableseas.giants;

import java.util.function.*;
import net.minecraft.world.entity.player.Player;

/** Filled in by the client, so that common code never names a client class. */
public final class GiantHooks {
    public static Supplier<Player> me=()->null;
    /** Whether the local player is holding jump, and whether they are trying to go anywhere at all. */
    public static BooleanSupplier leaping=()->false,moving=()->false;
    private GiantHooks() {}
}
