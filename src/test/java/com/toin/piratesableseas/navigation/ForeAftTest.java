package com.toin.piratesableseas.navigation;

import org.joml.Vector3d;
import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;

class ForeAftTest {
    private static double rake(ForeAft k) { return k.stay?.6:0; }

    @Test void theDrawnSailHasTheAreaThatTheLoftCharges() {
        for(var k:ForeAft.values()) assertEquals(k.fill,k.measure(6,8,rake(k))/48,.075,k.name());
    }
    @Test void everySailStaysAboveItsFootWhileItComesDown() {
        var p=new Vector3d();
        for(var k:ForeAft.values()) for(double open=0;open<=1;open+=.125) for(int i=0;i<=8;i++) for(int j=0;j<=8;j++) {
            k.point(6,8,rake(k),0,open,i/8.,j/8.,p);
            assertTrue(p.isFinite());
            assertTrue(p.y>(k.stay?0:-8) && p.y<(k.stay?10:6),k+" "+p);
        }
    }
    @Test void theBoomSwingsToTheSideOfItsAngle() {
        var p=new Vector3d();
        for(var k:ForeAft.values()) {
            double rest=k.point(6,8,rake(k),0,1,1,1,p).z;
            assertTrue(k.point(6,8,rake(k),40,1,1,1,p).x>1,k.name());
            assertTrue(p.z>rest);
            assertTrue(k.point(6,8,rake(k),-40,1,1,1,p).x<-1,k.name());
            if(!k.stay) assertEquals(0,k.point(6,8,0,60,1,0,.5,new Vector3d()).x,k==ForeAft.LATEEN || k==ForeAft.LUG || k==ForeAft.JUNK || k==ForeAft.CLAW?3:.3);
        }
    }
    @Test void aShotThroughTheMiddleOfTheSailLandsThere() {
        for(var k:ForeAft.values()) {
            var middle=k.point(6,8,rake(k),0,1,.5,.5,new Vector3d());
            var found=k.hit(6,8,rake(k),0,1,new Vector3d(-9,middle.y,middle.z),new Vector3d(18,0,0));
            assertNotNull(found,k.name());
            assertEquals(.5,found[0],1e-6);
            assertEquals(.5,found[1],.08,k.name());
            assertEquals(.5,found[2],.08,k.name());
            assertNull(k.hit(6,8,rake(k),0,1,new Vector3d(-9,middle.y,middle.z+20),new Vector3d(18,0,0)));
        }
    }
    @Test void sailsAlongTheShipBeatSquareOnesUpwindAndLoseBeforeTheWind() {
        double square=SailingMath.targetSpeed(400,-7,7,Math.toRadians(45));
        for(var k:ForeAft.values()) {
            assertTrue(k.targetSpeed(400,-7,7,12,true)>square*1.1,k.name());
            assertTrue(k.targetSpeed(400,10,0,80,true)<SailingMath.targetSpeed(400,10,0,0),k.name());
        }
        assertTrue(ForeAft.BERMUDA.push(45)>ForeAft.GAFF.push(45));
        assertTrue(ForeAft.GAFF.push(120)>ForeAft.BERMUDA.push(120));
        assertTrue(ForeAft.LATEEN.targetSpeed(100,0,2,40,true)>ForeAft.CLAW.targetSpeed(100,0,2,40,true));
    }
    @Test void aHandOnTheSheetBeatsTheAutomaticOne() {
        for(double b=0;b<=180;b+=10) {
            assertEquals(1,ForeAft.trimmed(b,ForeAft.best(b)),1e-9);
            assertEquals(1,ForeAft.trimmed(b,-ForeAft.best(b)),1e-9);
            assertTrue(ForeAft.trimmed(b,ForeAft.best(b)+45)<ForeAft.AUTO);
        }
        assertEquals(0,ForeAft.bearing(-5,0),1e-9);
        assertEquals(90,ForeAft.bearing(0,5),1e-9);
        assertEquals(180,ForeAft.bearing(5,0),1e-9);
    }
    @Test void sternwayWorksInAnyWindAndIsSlowerThanHeadway() {
        for(int d=0;d<360;d+=15) {
            double a=Math.toRadians(d);
            double back=SailingMath.sternway(400,8*Math.cos(a),8*Math.sin(a));
            assertTrue(back>1,"direction "+d);
            assertTrue(back<.75*SailingMath.targetSpeed(400,8,0,0));
        }
        assertTrue(SailingMath.sternway(400,-8,0)>2*SailingMath.sternway(400,8,0));
        assertTrue(SailingMath.backing(400,60,4,2)>SailingMath.backing(400,60,0,2));
        assertEquals(0,SailingMath.backing(400,60,-2,2),1e-9);
    }
    @Test void theOarsAgreeOnTheOrder() {
        for(int side=-1;side<=1;side+=2) {
            assertEquals(1,Oars.stroke(1,0,side));
            assertEquals(-1,Oars.stroke(-1,0,side));
            assertEquals(side,Oars.stroke(0,1,side));
            assertEquals(-side,Oars.stroke(0,-1,side));
        }
        assertEquals(1,Oars.stroke(1,1,1));
        assertEquals(0,Oars.stroke(1,1,-1));
        assertEquals(0,Oars.stroke(0,0,1));
        assertTrue(Oars.grip(0)==1 && Oars.grip(Oars.PACE)==0 && Oars.grip(-1)>1);
        assertTrue(Oars.push(800)>Oars.push(100) && Oars.push(800)/800<Oars.push(100)/100);
    }
}
