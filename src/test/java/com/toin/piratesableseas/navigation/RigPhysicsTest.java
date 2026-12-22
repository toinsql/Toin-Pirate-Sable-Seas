package com.toin.piratesableseas.navigation;

import static org.junit.jupiter.api.Assertions.*;
import org.junit.jupiter.api.Test;

class RigPhysicsTest {
    @Test void sheetPullRotatesIntoClothAndTracksLastGuide() {
        int up=SailingMath.lead(0,1,0,Math.PI);
        assertEquals(-1,SailingMath.component(up,8));
        int aft=SailingMath.lead(0,0,1,Math.PI);
        assertEquals(-1,SailingMath.component(aft,16));
        assertEquals(1,SailingMath.component(SailingMath.lead(0,0,1,Math.PI/2),0));
        var m=new CanvasMesh();
        m.port=m.starboard=1;
        m.portLead=aft;
        m.starboardLead=SailingMath.lead(0,0,-1,Math.PI);
        for(int i=0;i<120;i++) m.update(i/60.,16,1,0,4,1);
        assertTrue(m.p.z[m.corner(1)]>m.p.z[m.corner(-1)]+.04);
        for(int i=120;i<240;i++) m.update(i/60.,16,0,0,4,1);
        assertEquals(m.p.z[m.corner(-1)],m.p.z[m.corner(1)],1e-6);
    }

    @Test void backwindStopsAtRigPlaneAndFollowingWindRefillsCanvas() {
        var m=new CanvasMesh();
        var p=SailingMath.fullProfile();
        for(int i=0;i<480;i++) {
            double wind=i<120 || i>=360 ? 14:-22;
            m.simulate(i/60.,16,1,wind,4,7,4,1,0,p,1,9,-1,.2,i);
            for(int j=0;j<289;j++) assertTrue(m.p.z[j]>=0);
            if(i==119 || i==479) assertTrue(m.z(8,8)>.25);
            if(i==359) assertTrue(m.z(8,8)>.08 && m.z(8,8)<.18);
        }
    }

    @Test void networkClockCorrectionDoesNotCollapseInflatedClothOrResetRope() {
        var mesh=new CanvasMesh();
        var line=new LinePhysics.Span();
        for(int i=0;i<150;i++) {
            mesh.update(i/60.,16,1,7,4,1);
            line.solve(i/60.,0,0,0,6,0,0,.04,0,-9.81,4);
        }
        double depth=mesh.z(8,8),drift=line.p.z[line.count/2];
        assertTrue(depth>.3 && drift>.04);
        for(double now:new double[]{2.43,3.6}) {
            mesh.update(now,16,1,7,4,1);
            line.solve(now,0,0,0,6,0,0,.04,0,-9.81,4);
            assertEquals(depth,mesh.z(8,8),.08);
            assertEquals(drift,line.p.z[line.count/2],.06);
        }
    }

    @Test void asymmetricCutKeepsLeftEdgeAndReducesArea() {
        byte[] p=new byte[34];
        java.util.Arrays.fill(p,0,17,(byte)16);
        java.util.Arrays.fill(p,17,34,(byte)8);
        assertTrue(SailingMath.validProfile(p));
        assertEquals(.75,SailingMath.area(4,p));
        assertEquals(-.5,SailingMath.offset(4,1,p)-SailingMath.span(4,1,p)/2);
        assertEquals(.25,SailingMath.offset(4,1,p)+SailingMath.span(4,1,p)/2);
        p[33]=17;
        assertFalse(SailingMath.validProfile(p));
        assertFalse(SailingMath.validProfile(new byte[33]));
    }

    @Test void ropeCannotPushAndRespectsPinnedEnds() {
        var p=new Particles(2);
        p.place(1,0,1,0);
        p.constrain(1,0,2,1,true,true);
        assertEquals(1,p.y[1]);
        p.constrain(1,0,.5,1,true,true);
        assertEquals(.5,p.y[1]);
        assertEquals(0,p.y[0]);
    }

    @Test void tautLineSagsLessAndMovesInCrosswind() {
        var taut=new LinePhysics.Span();
        var loose=new LinePhysics.Span();
        for(int i=0;i<240;i++) {
            taut.solve(i/60.,0,0,0,6,0,0,.002,0,-9.81,2);
            loose.solve(i/60.,0,0,0,6,0,0,.08,0,-9.81,2);
        }
        assertEquals(0,loose.p.y[0]);
        assertEquals(6,loose.p.x[loose.count]);
        assertTrue(loose.p.y[loose.count/2]<taut.p.y[taut.count/2]-.25);
        assertTrue(loose.p.z[loose.count/2]>.01);
    }

    @Test void transientGustRecoversButSustainedOverloadBreaksLine() {
        var line=new LinePhysics();
        for(int i=0;i<20;i++) assertFalse(line.tick(8,3,.08,1.5));
        for(int i=0;i<60;i++) assertFalse(line.tick(8,.1,.08,1.5));
        assertEquals(0,line.overload);
        assertTrue(line.paid>8);
        boolean broken=false;
        for(int i=0;i<60;i++) broken|=line.tick(8,2,.08,1.5);
        assertTrue(broken);
        assertEquals(.5,LinePhysics.stretch(6,4));
    }

    @Test void clothRespondsInThreeDimensionsAndRemainsFinite() {
        var m=new CanvasMesh();
        byte[] profile=SailingMath.fullProfile();
        for(int i=0;i<300;i++)
            m.simulate(i/60.,16,1,12,5,7,5,1,0,profile,1,9.7,0,0,0);
        int middle=8*17+8;
        assertTrue(m.p.z[middle]>.3);
        assertTrue(Math.abs(m.p.x[middle])>.002);
        assertTrue(Math.abs(m.p.y[middle]-2.5)>.002);
        for(int x=0;x<=16;x++) assertEquals(0,m.p.z[x]);
        for(int shape=0;shape<5;shape++) {
            for(int i=0;i<180;i++) m.simulate(6+shape*3+i/60.,16,1,-22,10,3,10,1.5,shape,
                    profile,3,8,-2,1,0);
            for(int k=0;k<17*17;k++) {
                assertTrue(Double.isFinite(m.p.z[k]) && Math.abs(m.p.z[k])<13);
                assertEquals(1,m.nx[k]*m.nx[k]+m.ny[k]*m.ny[k]+m.nz[k]*m.nz[k],1e-5);
            }
        }
    }
}
