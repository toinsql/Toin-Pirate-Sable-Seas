package com.toin.calmaria.crowd;

import dev.ryanhcode.sable.util.LevelAccelerator;
import net.minecraft.core.BlockPos;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;

/** The blocks around one creature during one check. The same few dozen are asked for up to forty times. */
public final class Around {
    private static final int SIZE=512;
    private static final ThreadLocal<Around> HERE=ThreadLocal.withInitial(Around::new);
    private final long[] keys=new long[SIZE];
    private final int[] turns=new int[SIZE];
    private final BlockState[] states=new BlockState[SIZE];
    private int turn;

    /** A new check begins: whatever was read before may have changed. */
    public static Around begin() { var a=HERE.get(); if(++a.turn==0) { java.util.Arrays.fill(a.turns,0); a.turn=1; } return a; }
    public static Around here() { return HERE.get(); }
    public BlockState get(LevelAccelerator level,BlockPos at) {
        int x=at.getX(),y=at.getY(),z=at.getZ();
        int i=(x&7)|(y&7)<<3|(z&7)<<6;
        long key=BlockPos.asLong(x,y,z);
        if(turns[i]==turn && keys[i]==key) return states[i];
        var s=level.getBlockState(at);
        turns[i]=turn; keys[i]=key; states[i]=s;
        return s;
    }
    /** Lets go of the worlds and blocks of a server that has stopped. */
    public static void clear() { HERE.remove(); }
    private Around() { java.util.Arrays.fill(states,Blocks.AIR.defaultBlockState()); }
}
