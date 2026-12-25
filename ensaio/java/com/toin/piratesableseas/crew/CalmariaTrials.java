package com.toin.piratesableseas.crew;

import com.toin.piratesableseas.api.crew.CrewedShipEvent;
import com.toin.piratesableseas.navigation.CrewRig;
import com.toin.piratesableseas.ocean.*;
import java.util.*;
import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.*;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.block.*;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.gametest.*;
import org.joml.Vector3d;
import static com.toin.piratesableseas.crew.Bench.*;

/** O mesmo mar e os mesmos navios, com e sem o Calmaria. */
@GameTestHolder("calmaria")
@PrefixGameTestTemplate(false)
public final class CalmariaTrials {
    private static final int SEA=63;
    private static final List<String> KINDS=List.of("corsair","galleon","longship","thief","fisher","cutter","junk","tug","schooner","merchant");

    private static CrewShip crewed(ServerLevel l,String kind,double x,double z,float heading) {
        return ShipLauncher.launch(l,ResourceLocation.parse("sableseas:"+kind),new Vec3(x,SEA,z),heading,CrewedShipEvent.Spawning.Reason.API).orElseThrow();
    }
    /** A ship as a player leaves it: nobody at the wheel, sails furled. */
    static CrewShip parked(ServerLevel l,String kind,double x,double z,float heading) {
        var s=crewed(l,kind,x,z,heading);
        s.disband();
        for(var holder:s.ship.getPlot().getLoadedChunks()) for(var be:holder.getChunk().getBlockEntities().values()) if(CrewRig.canvas(be)) CrewRig.set(be,0);
        return s;
    }
    private static int blocks(CrewShip s) {
        int n=0; var b=s.ship.getPlot().getBoundingBox();
        for(var p:BlockPos.betweenClosed(b.minX(),b.minY(),b.minZ(),b.maxX(),b.maxY(),b.maxZ())) if(!s.ship.getLevel().getBlockState(p).isAir()) n++;
        return n;
    }

    /** Ten ships that lie in the swell with one player watching, then five, then one, then the empty sea. */
    @GameTest(templateNamespace="minecraft",template="igloo/top",batch="calma1",timeoutTicks=4000)
    public static void navios(GameTestHelper test) {
        if(skip(test,"navios")) return;
        var l=test.getLevel();
        OpenSea.sea(l);
        var fleet=new ArrayList<CrewShip>();
        Round[] round={null};
        run(test,2600,t->{
            if(t==0) { for(int i=0;i<10;i++) fleet.add(parked(l,KINDS.get(i),70+(i%5)*110,90+(i/5)*130,i*36)); join(test,300,75,160); say("frota: %d blocos em 10 navios",fleet.stream().mapToInt(CalmariaTrials::blocks).sum()); }
            for(int r=0;r<4;r++) {
                int from=600+r*500,left=List.of(10,5,1,0).get(r);
                if(t==from) round[0]=new Round("parados "+left);
                if(t!=from+400) continue;
                round[0].close(left);
                int next=r==3?0:List.of(5,1,0).get(r);
                while(fleet.size()>next) OpenSea.drop(fleet.removeLast().ship);
            }
            if(t<2600) return;
            if(CALM) say("contas;%s",Probe.counters(l));
            leave();
            test.succeed();
        });
    }
    /** The worst hour: eight crews at war all over the map, two more hulls, and a player beside each of eight ships. */
    @GameTest(templateNamespace="minecraft",template="igloo/top",batch="calma2",timeoutTicks=4000)
    public static void batalha(GameTestHelper test) {
        if(skip(test,"batalha")) return;
        var l=test.getLevel();
        OpenSea.sea(l);
        var fleet=new ArrayList<CrewShip>();
        var hulls=new ArrayList<OpenSea.Craft>();
        Round[] round={null};
        run(test,1500,t->{
            if(t==0) {
                for(int i=0;i<8;i++) { fleet.add(crewed(l,KINDS.get(i),90+(i%4)*130,80+(i/4)*150,i*45)); join(test,90+(i%4)*130,70,95+(i/4)*150); }
                hulls.add(OpenSea.launch(l,"aberto",new BlockPos(330,SEA,155),OpenSea.hull("aberto")));
                hulls.add(OpenSea.launch(l,"lajes",new BlockPos(210,SEA,155),OpenSea.hull("lajes")));
            }
            // Everybody stays at the rail of a ship, so no ship is far from a player.
            if(t>0) for(int i=0;i<crowd.size();i++) { var s=fleet.get(i); if(!s.ship.isRemoved()) { var p=s.ship.logicalPose().position(); crowd.get(i).moveTo(p.x+6,SEA+8,p.z+6,0,0); } }
            if(t%200==100) for(var s:fleet) if(!s.ship.isRemoved()) CrewRig.engage(l,s.ship);
            if(t==600) round[0]=new Round("batalha");
            if(t==1400) round[0].close(10);
            if(t<1500) return;
            for(var s:fleet) if(!s.ship.isRemoved()) { s.disband(); OpenSea.drop(s.ship); }
            for(var c:hulls) OpenSea.drop(c.ship);
            leave();
            test.succeed();
        });
    }
    /** Where every hull goes in the same water. The two runs are compared from outside. */
    @GameTest(templateNamespace="minecraft",template="igloo/top",batch="calma3",timeoutTicks=2000)
    public static void rota(GameTestHelper test) {
        if(skip(test,"rota")) return;
        var l=test.getLevel();
        OpenSea.sea(l);
        var all=new ArrayList<OpenSea.Craft>();
        double[] worst={0,0};
        int[] checked={0};
        // The waves follow the clock of the world, so both runs start at the same time.
        run(test,1500,late->{
            int t=(int)(l.getGameTime()-1700);
            if(t<0) return;
            if(t==0) { int i=0; for(var kind:List.of("jangada","tabua","bote","aberto","lajes","escadas","catamara","vidro","forro","pesado")) { all.add(OpenSea.launch(l,kind,new BlockPos(120+(i%5)*85,SEA+1,80+(i/5)*140),OpenSea.hull(kind))); i++; } }
            if(t==200) for(var c:all) dev.ryanhcode.sable.api.physics.handle.RigidBodyHandle.of(c.ship).addLinearAndAngularVelocity(new Vector3d(4,0,-3),new Vector3d(0,.6,0));
            if(t>0 && t%20==0) for(var c:all) { var p=c.at(); say("rota;%s;%d;%.4f;%.4f;%.4f;%.4f",c.name,t,p.x,p.y,p.z,c.up()); }
            if(CALM && t>20 && t%25==0) for(var c:all) { var g=Probe.gap(l,c.ship); if(g==null) continue; checked[0]++; worst[0]=Math.max(worst[0],g[0]); worst[1]=Math.max(worst[1],g[1]); if(g[0]>.02 || g[1]>.02) say("conta;%s;%d;%s",c.name,t,Arrays.toString(g)); }
            if(t!=900) return;
            if(CALM) say("conta: a forca difere ate %.5f e o momento ate %.5f da soma bloco a bloco, em %d contas",worst[0],worst[1],checked[0]);
            for(var c:all) OpenSea.drop(c.ship);
            test.assertTrue(!CALM || checked[0]>50,"poucas contas: "+checked[0]);
            test.assertTrue(worst[0]<.03 && worst[1]<.03,"a agua nao bate com a soma bloco a bloco");
            test.succeed();
        });
    }
    /** The quick reading of terrain against Sable's own rule. */
    @GameTest(templateNamespace="minecraft",template="igloo/top",batch="calma4",timeoutTicks=400)
    public static void terreno(GameTestHelper test) {
        if(skip(test,"terreno") || !CALM) { if(!CALM) test.succeed(); return; }
        var l=test.getLevel();
        OpenSea.sea(l);
        var random=net.minecraft.util.RandomSource.create(5);
        var some=List.of(Blocks.STONE,Blocks.OAK_STAIRS,Blocks.KELP,Blocks.WATER,Blocks.AIR,Blocks.OAK_FENCE,Blocks.GLASS,Blocks.OAK_SLAB,Blocks.SEAGRASS,Blocks.TORCH,Blocks.LAVA,Blocks.MOVING_PISTON,Blocks.STONE,Blocks.DIRT);
        for(int i=0;i<30000;i++) l.setBlock(new BlockPos(16+random.nextInt(48),random.nextInt(70),16+random.nextInt(48)),some.get(random.nextInt(some.size())).defaultBlockState(),2|16);
        var said=Probe.scan(l,1,30);
        say("terreno: %s",said);
        test.assertTrue(said.contains(" 0 blocos diferentes"),said);
        test.succeed();
    }
    private CalmariaTrials() {}
}
