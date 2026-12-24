package com.toin.piratesableseas.hull;

import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;

/** Olha os rombos do casco para os ensaios de manobra. */
public final class Planks {
    private Planks() {}
    public static boolean open(ServerLevel l,BlockPos pos) { return HullDamageData.get(l).damage.containsKey(pos.asLong()); }
}
