package com.toin.piratesableseas.mixin;

import com.toin.piratesableseas.giants.Footing;
import net.minecraft.server.network.ServerGamePacketListenerImpl;
import org.spongepowered.asm.mixin.*;

/** The server doesn't collide players with giants, so it has to be told that they aren't flying. */
@Mixin(ServerGamePacketListenerImpl.class)
abstract class GiantSteadyMixin implements Footing.Steady {
    @Shadow private int aboveGroundTickCount;
    @Shadow private boolean clientIsFloating;
    @Override public void sableseas$steady() { aboveGroundTickCount=0; clientIsFloating=false; }
}
