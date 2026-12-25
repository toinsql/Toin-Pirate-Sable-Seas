package com.toin.piratesableseas.hull;

import java.util.*;
import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;
import static com.toin.piratesableseas.hull.Hydrostatics.*;

class HydrostaticsTest {
    private static List<Cell> prism(int width,int height,int length){
        List<Cell> cells=new ArrayList<>();
        for(int y=0;y<height;y++)for(int x=0;x<width;x++)for(int z=0;z<length;z++)
            cells.add(new Cell(x+.5-width*.5,y+.5,z+.5-length*.5,1,1,1,true,false,0));
        return cells;
    }
    @Test void archimedes(){
        assertEquals(4,8*fraction(0,0,2,0),1e-8);
        assertFalse(project(prism(2,2,2),16,0,1,0,1,2,true).floats());
        assertEquals(1,project(prism(2,2,2),4,0,1,0,1,2,true).draft(),1e-7);
        assertEquals(0,fraction(-2,1,1,1));
        assertEquals(1,fraction(2,1,1,1));
    }
    @Test void rotationsAreContinuousAndSymmetric(){
        for(double a:new double[]{0,1e-8,.1,.5,1}){
            double last=0;
            for(int i=-200;i<=200;i++){
                double y=i*.01, f=fraction(y,a,1,.25);
                assertTrue(f>=last-1e-10);
                assertEquals(1,f+fraction(-y,a,1,.25),1e-8);
                last=f;
            }
        }
    }
    @Test void theDeckEndsTheHullNotTheMast(){
        var cells=prism(7,4,11);
        for(int y=4;y<18;y++)cells.add(new Cell(0,y+.5,0,1,1,1,true,false,0));
        for(int x=0;x<13;x++)cells.add(new Cell(x-6,17.5,1,1,1,1,true,false,0));
        var hull=body(cells);
        assertEquals(4,hull.deck(),1e-9);
        assertEquals(308,hull.volume(),1e-9);
    }
    @Test void onlyHeavyHullsGetHelp(){
        assertEquals(1,ease(794,1677,.6));
        assertEquals(1,ease(989,1677,.6));
        assertEquals(1,ease(90,100,0));
        double last=0;
        for(double load=.5;load<1.4;load+=.01){
            double sunk=load/ease(load*100,100,.6);
            assertTrue(sunk>last && sunk<=load+1e-9);
            last=sunk;
        }
        assertTrue(1.2/ease(120,100,.6)<.9);
        assertTrue(1.7/ease(170,100,.6)>1);
        assertEquals(1,ease(210,100,1));
    }
    @Test void ballastFillsOnlyTheMissingLever(){
        assertEquals(0,ballast(1.07,11,.8));
        assertEquals(.8*(.77+1.5),ballast(-1.5,11,.8),1e-9);
        assertEquals(.8*.45*7,ballast(-9,7,.8),1e-9);
    }
    @Test void workshop(){
        var hull=prism(7,4,11);
        var low=project(hull,154,0,1.5,0,1,4,true);
        assertEquals(2,low.draft(),1e-6);
        assertEquals(1.5416667,low.gm(),1e-5);
        assertTrue(project(hull,154,0,3.5,0,1,4,true).gm()<0);
        assertEquals(2.5,project(hull,192.5,0,1.5,0,1,4,true).draft(),1e-6);
        assertFalse(project(hull,415.2,0,1,0,1,4,true).floats());
        assertEquals(3.61039,project(prism(11,6,21),1334.4,0,2,0,1.6,6,true).draft(),1e-5);
    }
    @Test void twinHulls(){
        var twin=prism(9,4,11);
        twin.removeIf(c->Math.abs(c.x())<2);
        var left=project(twin,154,-.5,1,0,1,4,true);
        var right=project(twin,154,.5,1,0,1,4,true);
        assertEquals(154./66,left.draft(),1e-6);
        assertTrue(left.list()<0);
        assertEquals(-left.list(),right.list(),1e-6);
    }
    @Test void propellerAndDrag(){
        assertEquals(0,thrust(0,5,1,1));
        assertEquals(0,thrust(100,0,0,1));
        assertEquals(-thrust(-120,0,.8,1.6),thrust(120,0,.8,1.6));
        assertTrue(thrust(120,0,1,1)>thrust(120,1,1,1));
        for(int i=-15;i<=15;i++)assertTrue(i*resistance(i,100,30,15,1,1)<=0);
        assertTrue(resistance(5,100,30,15,.5,1)>resistance(5,100,30,15,1,1));
    }
    @Test void bricksKeepVolumeMomentDraftAndABoundedCount(){
        List<Cell> cells=new ArrayList<>();
        for(int x=-27;x<16;x++)for(int y=-3;y<9;y++)for(int z=3;z<46;z++){
            boolean skin=x==-27||x==15||y==-3||z==3||z==45;
            cells.add(new Cell(x+.5,y+.5,z+.5,1,1,1,skin,false,x==-27?16:0));
        }
        var bricks=bricks(cells,384);
        assertTrue(bricks.size()<=384 && bricks.size()>200);
        double[] a=new double[4],b=new double[4];
        for(var c:cells){a[0]+=c.volume();a[1]+=c.volume()*c.x();a[2]+=c.volume()*c.y();a[3]+=c.volume()*c.z();}
        double skin=0;
        for(var c:bricks){b[0]+=c.volume;b[1]+=c.volume*c.x;b[2]+=c.volume*c.y;b[3]+=c.volume*c.z;skin+=c.ax;}
        assertArrayEquals(a,b,1e-5);
        assertEquals(12*43,skin,1e-6);
        // Same lift at any depth and heel, within half a percent of the full hull.
        for(double tilt:new double[]{0,.1,.3})for(double level=-2;level<8;level+=.7){
            double fine=0,coarse=0,c=Math.cos(tilt),s=Math.sin(tilt);
            for(var e:cells)fine+=e.volume()*fraction(level-(e.y()*c+(e.x()+5)*s),e.dx()*s,e.dy()*c,0);
            for(var e:bricks)coarse+=e.volume*fraction(level-(e.y*c+(e.x+5)*s),e.dx*s,e.dy*c,0);
            assertEquals(fine,coarse,a[0]*.005);
        }
    }
    @Test void bricksKeepTheFilledVolumeApartFromAir(){
        var cells=prism(20,10,20);
        List<Double> filled=new ArrayList<>();
        for(int i=0;i<cells.size();i++)filled.add(i%3==0?1.:0.);
        var bricks=bricks(cells,filled,100);
        assertTrue(bricks.size()<=100);
        assertEquals(filled.stream().mapToDouble(v->v).sum(),bricks.stream().mapToDouble(b->b.solid).sum(),1e-9);
    }
    @Test void smallHullsKeepOneElementPerBlock(){
        assertEquals(15,bricks(prism(3,1,5),384).size());
    }
    @Test void trimDisplacesAtLeastItsPhysicalVolume(){
        var post=new Cell(.5,.5,.5,.25,1,.25,true,true,1);
        assertEquals(.25,atLeast(post,.25).volume(),1e-6);
        assertEquals(1,atLeast(post,1).volume(),1e-6);
        assertEquals(post,atLeast(post,.01));
    }
    @Test void waterCarriesEveryMassAlikeAndFreesAShipUnderWay(){
        double v=0;
        for(int i=0;i<200;i++)v+=carry(v,1.2)*.05;
        assertEquals(1.2,v,.01);
        assertEquals(0,carry(5,1.2),1e-4);
        for(double way=1.2;way<9;way+=.1)assertTrue(carry(way,1.2)<=0 && carry(way,1.2)>-.08);
        assertEquals(CARRY*1.2,carry(-4,1.2),1e-9);
        assertEquals(0,carry(0,0));
    }
    @Test void aSharpBowPartsTheWaterUpToFourBlades(){
        assertEquals(1,parted(sharpness(0)));
        assertTrue(parted(sharpness(2))<parted(sharpness(1)));
        assertEquals(.7,parted(sharpness(4)),1e-9);
        assertEquals(parted(sharpness(4)),parted(sharpness(40)),1e-9);
    }
}
