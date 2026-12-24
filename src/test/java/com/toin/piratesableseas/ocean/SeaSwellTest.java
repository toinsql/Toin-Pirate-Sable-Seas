package com.toin.piratesableseas.ocean;

import static org.junit.jupiter.api.Assertions.*;

import org.junit.jupiter.api.Test;

class SeaSwellTest {
    @Test void theWallTravelsAndIsSteeperInFront() {
        var w=new SeaSwell.Swell(1,SeaSwell.Shape.WALL,0,0,.8,0,15,24,150,100,600);
        assertEquals(0,w.at(0,0,100));
        double t=400,crest=.8*(t-100);
        assertEquals(15,w.at(crest,0,t),.01);
        assertTrue(w.at(crest+14,0,t)<w.at(crest-14,0,t));
        assertTrue(w.at(crest,400,t)==0);
        assertEquals(0,w.at(crest,0,900));
    }
    @Test void theFunnelIsDeepestInTheMiddleAndHasALip() {
        var f=new SeaSwell.Swell(2,SeaSwell.Shape.FUNNEL,5,5,0,0,9,17,0,0,400);
        assertTrue(f.at(5,5,200)<-8.5);
        assertTrue(f.at(5+17,5,200)>f.at(5+8,5,200));
        assertTrue(f.at(5+27,5,200)>0);
        assertEquals(0,f.at(5+70,5,200),1e-6);
    }
    @Test void everythingGrowsAndFadesWithoutAStep() {
        for(var shape:SeaSwell.Shape.values()) {
            var s=new SeaSwell.Swell(3,shape,0,0,.8,.1,10,20,100,0,300);
            double last=s.at(6,2,0);
            for(double t=0;t<=300;t+=1) { double h=s.at(6,2,t); assertTrue(Math.abs(h-last)<1.6,shape+" jumps at "+t+": "+last+" to "+h); last=h; }
            assertEquals(0,last,1e-9);
        }
    }
    @Test void theBeachTakesOverWhatTheWallCarried() {
        var w=new SeaSwell.Swell(1,SeaSwell.Shape.WALL,0,0,.8,0,15,24,150,100,600);
        // It gets to x=240 at tick 400.
        assertEquals(1,w.landfall(240,0,400,400),.01);
        assertTrue(w.landfall(240,0,400+168,400)<.6,"the next one is smaller");
        assertEquals(0,w.landfall(240,300,400,400),"out of its breadth");
        assertEquals(0,w.landfall(-50,0,400,400),"behind it");
        assertEquals(0,w.landfall(240,0,400,100),"nothing changes the moment it is born");
        assertEquals(0,new SeaSwell.Swell(2,SeaSwell.Shape.WALL,0,0,.8,0,-2.6,20,150,100,600).landfall(240,0,400,400),"the dip before it");
        double last=0;
        for(double now=100;now<=1100;now++) { double v=w.landfall(240,0,400,now); assertTrue(Math.abs(v-last)<.012,"step at "+now); last=v; }
        assertEquals(0,last,1e-9);
    }
    @Test void aheadAndAside() {
        var w=new SeaSwell.Swell(1,SeaSwell.Shape.WALL,0,0,0,.5,15,24,150,100,600);
        assertEquals(100,w.ahead(30,100,100),1e-9);
        assertEquals(50,w.ahead(30,100,200),1e-9);
        assertEquals(.2,w.aside(30,100),1e-9);
    }
}
