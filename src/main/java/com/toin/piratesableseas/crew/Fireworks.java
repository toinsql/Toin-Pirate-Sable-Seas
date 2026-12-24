package com.toin.piratesableseas.crew;

import it.unimi.dsi.fastutil.ints.IntList;
import java.util.List;
import net.minecraft.core.component.DataComponents;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.projectile.FireworkRocketEntity;
import net.minecraft.world.item.*;
import net.minecraft.world.item.component.*;
import net.minecraft.world.phys.Vec3;

final class Fireworks {
    private Fireworks() {}
    static void flare(ServerLevel level,Vec3 at,int color) { fire(level,at,FireworkExplosion.Shape.LARGE_BALL,2,color,color); }
    static void party(ServerLevel level,Vec3 at) {
        var shapes=FireworkExplosion.Shape.values();
        int[] colors={0xff5a9e,0xffc83d,0x4fd2ff,0x7bed5a,0xb46bff};
        fire(level,at,shapes[level.random.nextInt(shapes.length-1)],1,colors[level.random.nextInt(5)],colors[level.random.nextInt(5)]);
    }
    private static void fire(ServerLevel level,Vec3 at,FireworkExplosion.Shape shape,int flight,int color,int fade) {
        var stack=new ItemStack(Items.FIREWORK_ROCKET);
        stack.set(DataComponents.FIREWORKS,new net.minecraft.world.item.component.Fireworks(flight,List.of(new FireworkExplosion(shape,IntList.of(color),IntList.of(fade),true,true))));
        level.addFreshEntity(new FireworkRocketEntity(level,at.x,at.y,at.z,stack));
    }
}
