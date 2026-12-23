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
    @Test void groupingKeepsVolumeMomentAndDraft(){
        List<Cell> cells=new ArrayList<>();
        for(int x=-7;x<6;x++)for(int y=-3;y<6;y++)for(int z=3;z<14;z++){
            boolean skin=x==-7||x==5||y==-3||z==3||z==13;
            cells.add(new Cell(x+.5,y+.5,z+.5,1,1,1,skin,false,skin?1:0));
        }
        var grouped=group(cells);
        assertTrue(grouped.size()<cells.size()*.6);
        double[] a=new double[4],b=new double[4];
        for(var c:cells){a[0]+=c.volume();a[1]+=c.volume()*c.x();a[2]+=c.volume()*c.y();a[3]+=c.volume()*c.z();}
        for(var c:grouped){b[0]+=c.volume();b[1]+=c.volume()*c.x();b[2]+=c.volume()*c.y();b[3]+=c.volume()*c.z();}
        assertArrayEquals(a,b,1e-7);
        var fine=project(cells,400,-.4,0,8.3,1,6,false);
        var coarse=project(grouped,400,-.4,0,8.3,1,6,false);
        assertEquals(fine.draft(),coarse.draft(),1e-6);
        assertEquals(fine.gm(),coarse.gm(),1e-6);
        assertEquals(fine.list(),coarse.list(),1e-6);
    }
}
