package com.toin.calmaria.ensaio;

import com.toin.calmaria.api.*;
import com.toin.calmaria.rest.RestKeeper;
import dev.ryanhcode.sable.api.SubLevelAssemblyHelper;
import dev.ryanhcode.sable.api.sublevel.SubLevelContainer;
import dev.ryanhcode.sable.companion.math.BoundingBox3i;
import dev.ryanhcode.sable.sublevel.ServerSubLevel;
import dev.ryanhcode.sable.sublevel.storage.SubLevelRemovalReason;
import java.util.*;
import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.*;
import net.minecraft.world.level.block.Blocks;
import net.neoforged.neoforge.gametest.*;
import org.joml.Vector3d;

/** Calmaria with nothing but Sable: still water, no waves, no other mod. */
@GameTestHolder("calmaria") @PrefixGameTestTemplate(false)
public final class Sozinho {
    private static final BlockPos[] stove=new BlockPos[1];
    private static void say(String f,Object... a) { System.out.println("CALMA sozinho: "+String.format(Locale.ROOT,f,a)); }

    @GameTest(templateNamespace="minecraft",template="igloo/top",timeoutTicks=2400)
    public static void tanque(GameTestHelper test) {
        var l=test.getLevel();
        for(int x=0;x<12;x++) for(int z=0;z<12;z++) l.setChunkForced(x,z,true);
        var fleet=new ArrayList<ServerSubLevel>();
        test.runAfterDelay(60,()->build(l,fleet));
        var bad=new ArrayList<String>();
        double[] high=new double[4];
        UUID[] away=new UUID[1];
        for(int now=1;now<=1500;now++) { int t=now; test.runAfterDelay(60+t,()->{ try { step(test,t,fleet,high,away,bad); } catch(RuntimeException e) { say("FAIL no tique %d: %s",t,e); e.printStackTrace(System.out); throw e; } }); }
    }
    private static void build(net.minecraft.server.level.ServerLevel l,List<ServerSubLevel> fleet) {
        for(int x=64;x<128;x++) for(int z=64;z<128;z++) for(int y=20;y<40;y++) l.setBlock(new BlockPos(x,y,z),(y==20 || x==64 || x==127 || z==64 || z==127?Blocks.STONE:Blocks.WATER).defaultBlockState(),2|16);
        for(int k=0;k<4;k++) {
            var at=new BlockPos(80+(k%2)*28,39,80+(k/2)*28);
            var blocks=new ArrayList<BlockPos>();
            for(int x=-3;x<=3;x++) for(int z=-5;z<=5;z++) for(int y=0;y<4;y++) {
                if(y>0 && Math.abs(x)<3 && Math.abs(z)<5) continue;
                var p=at.offset(x,y,z);
                l.setBlock(p,(y==0?Blocks.OAK_PLANKS:k==3?Blocks.OAK_STAIRS:Blocks.SPRUCE_PLANKS).defaultBlockState(),2|16);
                blocks.add(p);
            }
            fleet.add((ServerSubLevel)SubLevelAssemblyHelper.assembleBlocks(l,at,blocks,new BoundingBox3i(at.offset(-3,0,-5),at.offset(3,3,5))));
        }
    }
    private static void step(GameTestHelper test,int t,List<ServerSubLevel> fleet,double[] high,UUID[] away,List<String> bad) {
        var l=test.getLevel();
        if(t%200==0) say("%d: %.2f ms por tique, %s",t,l.getServer().getAverageTickTimeNanos()/1e6,RestKeeper.of(l).report());
        if(t==100) for(var s:fleet) if(s.isRemoved() || SubLevelContainer.getContainer(l).getSubLevel(s.getUniqueId())!=s) bad.add("sumiu do mundo");
        if(t==400) for(int k=0;k<4;k++) { high[k]=fleet.get(k).logicalPose().position().y; say("altura do %d no tique 400: %.4f",k,high[k]); if(high[k]<37 || high[k]>43) bad.add("nao boia: "+high[k]); }
        // With everything switched off this only shows what plain Sable does.
        boolean on=!Boolean.getBoolean("calmaria.nada");
        if(on && t==600) for(var s:fleet) if(Calmaria.rest(s)==ShipRest.AWAKE) bad.add("nao dormiu: "+RestKeeper.why(s));
        // What works on board goes on working in her sleep: a furnace that smelts and a hopper that carries it off.
        if(t==650 || t==1000) say("a fornalha trabalha com o navio %s",Calmaria.rest(fleet.get(3)));
        if(t==300) {
            var p=fleet.get(3).getPlot().getBoundingBox(); var at=new BlockPos((p.minX()+p.maxX())/2,p.minY()+1,(p.minZ()+p.maxZ())/2);
            l.setBlock(at,Blocks.CHEST.defaultBlockState(),3); l.setBlock(at.above(),Blocks.HOPPER.defaultBlockState(),3); l.setBlock(at.above(2),Blocks.FURNACE.defaultBlockState(),3);
            stove[0]=at;
        }
        if(t==590 && l.getBlockEntity(stove[0].above(2)) instanceof net.minecraft.world.level.block.entity.FurnaceBlockEntity f) { f.setItem(0,new net.minecraft.world.item.ItemStack(net.minecraft.world.item.Items.RAW_IRON,3)); f.setItem(1,new net.minecraft.world.item.ItemStack(net.minecraft.world.item.Items.COAL)); }
        if(t==1290) { int iron=l.getBlockEntity(stove[0]) instanceof net.minecraft.world.level.block.entity.ChestBlockEntity c?c.countItem(net.minecraft.world.item.Items.IRON_INGOT):-1; say("no bau do navio %s: %d lingotes",Calmaria.rest(fleet.get(3)),iron); if(iron!=3) bad.add("a fornalha parou: "+iron); }
        if(t==610) for(int k=0;k<4;k++) if(Math.abs(fleet.get(k).logicalPose().position().y-high[k])>.3) bad.add("dormindo saiu do lugar");
        if(t==620) {
            dev.ryanhcode.sable.api.physics.handle.RigidBodyHandle.of(fleet.get(0)).addLinearAndAngularVelocity(new Vector3d(3,0,0),new Vector3d());
            if(Calmaria.rest(fleet.get(0))!=ShipRest.AWAKE) bad.add("nao acordou com o empurrao");
        }
        if(t==625 && fleet.get(0).latestLinearVelocity.x<1) bad.add("o empurrao sumiu: "+fleet.get(0).latestLinearVelocity.x);
        if(t==630) { l.setBlock(fleet.get(1).getPlot().getCenterBlock(),Blocks.AIR.defaultBlockState(),3); Calmaria.wake(fleet.get(2),"ensaio"); if(Calmaria.rest(fleet.get(2))!=ShipRest.AWAKE) bad.add("nao acordou a pedido"); }
        if(t==1295) { var out=new StringBuilder(); for(var c:List.of("calmaria","calmaria navios","calmaria acordar")) l.getServer().getCommands().performPrefixedCommand(l.getServer().createCommandSourceStack().withPermission(4),c); say("comandos sem erro %s",out); }
        if(t==1300) { l.getServer().saveEverything(true,true,true); var s=fleet.get(3); away[0]=s.getUniqueId(); say("sai do mundo %s",Calmaria.rest(s)); SubLevelContainer.getContainer(l).getHoldingChunkMap().moveToUnloaded(s,s.getLastSerializationPointer().chunkPos()); }
        if(t==1340) { var back=(ServerSubLevel)SubLevelContainer.getContainer(l).getSubLevel(away[0]); if(back==null) bad.add("nao voltou"); else { if(!(l.getBlockEntity(stove[0]) instanceof net.minecraft.world.level.block.entity.ChestBlockEntity c) || c.countItem(net.minecraft.world.item.Items.IRON_INGOT)!=3) bad.add("o bau voltou vazio"); say("voltou a %.3f de altura",back.logicalPose().position().y); fleet.set(3,back); } }
        if(t<1500) return;
        for(var s:fleet) if(!s.isRemoved()) SubLevelContainer.getContainer(l).removeSubLevel(s,SubLevelRemovalReason.REMOVED);
        test.assertTrue(bad.isEmpty(),"sozinho: "+bad);
        test.succeed();
    }
    private Sozinho() {}
}
