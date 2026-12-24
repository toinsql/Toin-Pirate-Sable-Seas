package com.toin.piratesableseas.water;

import static org.junit.jupiter.api.Assertions.*;

import java.util.Arrays;
import java.util.Random;
import org.junit.jupiter.api.Test;

class WaterGridTest {
    private static WaterGrid deep() { return new WaterGrid((x,z,d)->{ Arrays.fill(d,20); return true; }); }
    /** A square pool with walls. */
    private static WaterGrid pool(int half) {
        return new WaterGrid((tx,tz,d)->{
            for(int i=0;i<256;i++) d[i]=Math.abs(tx*16+(i&15))<half && Math.abs(tz*16+(i>>4))<half?12:0;
            return true;
        });
    }
    private static double farthest(WaterGrid g) { for(int x=200;x>0;x--) if(Math.abs(g.height(x+.5,.5,1))>.05) return x; return 0; }

    @Test void aCalmSeaIsFree() {
        var g=deep();
        assertTrue(g.calm());
        assertEquals(0,g.height(3,4,1));
        assertEquals(0,g.size());
        assertFalse(g.sample(1,2,new WaterGrid.Spot()));
    }
    @Test void ringsRunOutwardsAndDieDown() {
        var g=deep();
        g.splash(0,0,5,4);
        assertTrue(g.height(.5,.5,1)<-3);
        for(int i=0;i<60;i++) g.step();
        double near=farthest(g);
        for(int i=0;i<60;i++) g.step();
        double far=farthest(g);
        // About nine blocks per second.
        assertTrue(far-near>18 && far-near<34,near+" "+far);
        for(int i=0;i<4000 && !g.calm();i++) g.step();
        assertTrue(g.calm(),"still "+g.size()+" tiles, "+g.peak);
    }
    @Test void theSameAllAround() {
        var g=deep();
        g.splash(8,8,5,4);
        for(int i=0;i<50;i++) g.step();
        for(int r=2;r<40;r+=3) {
            double a=g.height(8+r,8,1),b=g.height(8-r,8,1),c=g.height(8,8+r,1),d=g.height(8,8-r,1);
            assertEquals(a,b,.04); assertEquals(a,c,.04); assertEquals(a,d,.04);
        }
    }
    @Test void nothingIsMadeOrLostInAPool() {
        var g=pool(40);
        g.splash(0,0,6,5);
        double before=g.volume();
        for(int i=0;i<60;i++) g.step();
        // Every cell loses half a millimetre per tick on purpose, and that is all.
        double after=g.volume();
        assertTrue(after<=before+.5 && after>before-60*.0005*79*79,before+" "+after);
        g.add(3,3,2);
        assertEquals(after+2,g.volume(),.01);
    }
    /** Somebody builds a wall while the sea is already moving: behind it, it stays calm. */
    @Test void aWallBuiltLaterCountsToo() {
        boolean[] built={false};
        var g=new WaterGrid((tx,tz,d)->{ java.util.Arrays.fill(d,20); if(built[0] && tx==1) for(int z=0;z<16;z++) d[z*16+8]=0; return true; });
        g.limit=60;
        double open=0,shut=0;
        g.splash(0,8,5,4);
        for(int i=0;i<140;i++) { g.step(); open=Math.max(open,Math.abs(g.height(29.5,8.5,1))); }
        built[0]=true;
        for(int i=0;i<200;i++) g.step();
        assertEquals(0,g.height(24.5,8.5,1),1e-6);
        g.splash(0,8,5,4);
        for(int i=0;i<60;i++) { g.step(); shut=Math.max(shut,Math.abs(g.height(29.5,8.5,1))); }
        assertTrue(open>.3 && shut<open*.4,open+" "+shut);
    }
    @Test void wallsHoldAndSendItBack() {
        var g=pool(30);
        g.splash(0,0,5,4);
        double back=0;
        for(int i=0;i<220;i++) {
            g.step();
            assertEquals(0,g.height(34.5,.5,1));
            if(i>150) back=Math.max(back,Math.abs(g.height(.5,.5,1)));
        }
        assertTrue(back>.1,"echo "+back);
    }
    @Test void aPushTravelsOneWay() {
        var g=deep();
        g.push(0,0,1,0,8,3);
        for(int i=0;i<70;i++) g.step();
        double ahead=0,behind=0;
        for(int x=1;x<70;x++) { ahead=Math.max(ahead,g.height(x,.5,1)); behind=Math.max(behind,Math.abs(g.height(-x,.5,1))); }
        assertTrue(ahead>1 && ahead>behind*1.8,ahead+" "+behind);
        var s=new WaterGrid.Spot();
        double flow=0;
        for(int x=1;x<70;x++) if(g.sample(x,.5,s)) flow=Math.max(flow,s.flowX);
        assertTrue(flow>.05,"water runs along with it: "+flow);
    }
    @Test void survivesAnything() {
        var g=pool(60);
        var dice=new Random(4);
        for(int t=0;t<400;t++) {
            for(int i=0;i<4;i++) g.splash(dice.nextInt(110)-55,dice.nextInt(110)-55,1+dice.nextInt(14),7);
            g.push(dice.nextInt(100)-50,dice.nextInt(100)-50,dice.nextGaussian(),dice.nextGaussian(),12,7);
            g.step();
            assertTrue(g.peak<=WaterGrid.MOST+.01 && !Float.isNaN(g.peak),""+g.peak);
        }
        double shake=0;
        for(int i=0;i<1500;i++) g.step();
        for(int x=-55;x<55;x++) shake=Math.max(shake,Math.abs(g.height(x,3.5,1)));
        assertTrue(shake<1.5,"never settles: "+shake);
    }
    @Test void keepsToItsLimit() {
        var g=deep();
        g.limit=20;
        g.splash(0,0,10,6);
        for(int i=0;i<300;i++) { g.step(); assertTrue(g.size()<=20); }
        assertTrue(g.peak<.6,"the edge sends waves back: "+g.peak);
    }
    @Test void whereNobodyLoadedTheSeaWavesLeave() {
        var g=new WaterGrid((x,z,d)->{ Arrays.fill(d,20); return Math.abs(x)<3 && Math.abs(z)<3; });
        g.splash(0,0,5,5);
        for(int i=0;i<260;i++) g.step();
        assertTrue(g.peak<.25,"left "+g.peak);
    }
    @Test void somethingThatSwimsDrawsAV() {
        var g=deep();
        for(int t=0;t<120;t++) {
            double x=-50+t*.6;
            for(int z=-2;z<=2;z++) { g.add((int)Math.floor(x)+2,z,.5f); g.add((int)Math.floor(x)-2,z,-.5f); }
            g.step();
        }
        double side=0;
        for(int z=6;z<30;z++) side=Math.max(side,Math.abs(g.height(-5,.5+z,1)-g.height(-5,.5-z,1)));
        double wake=0;
        for(int z=6;z<30;z++) wake=Math.max(wake,Math.abs(g.height(-5,z,1)));
        assertTrue(wake>.1,"no wake: "+wake);
        assertTrue(side<.12,"lopsided: "+side);
    }
}
