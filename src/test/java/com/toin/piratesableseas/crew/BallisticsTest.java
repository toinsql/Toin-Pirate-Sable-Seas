package com.toin.piratesableseas.crew;

import static org.junit.jupiter.api.Assertions.*;
import org.junit.jupiter.api.Test;

class BallisticsTest {
    private static final double LOW=Math.toRadians(-20),HIGH=Math.toRadians(35);

    /** Same integration as the projectile entity, in three dimensions. */
    private static double miss(Ballistics.Aim aim,double speed,double[] ship,double[] mark,double[] drift) {
        double[] p=new double[3];
        double c=Math.cos(aim.pitch());
        double[] v={-Math.sin(aim.yaw())*c*speed+ship[0],Math.sin(aim.pitch())*speed+ship[1],Math.cos(aim.yaw())*c*speed+ship[2]};
        double best=1e9;
        for(int t=0;t<300;t++) {
            double n=Math.sqrt(v[0]*v[0]+v[1]*v[1]+v[2]*v[2]);
            for(int s=0;s<10;s++) {
                double k=s/10.,sum=0;
                for(int i=0;i<3;i++) sum+=Math.pow(p[i]+v[i]*k-(mark[i]+drift[i]*(t+k)),2);
                best=Math.min(best,Math.sqrt(sum));
            }
            for(int i=0;i<3;i++) {
                double a=-v[i]/n*Math.min(n,.01*n)+(i==1?-.05:0);
                p[i]+=v[i]+.5*a;
                v[i]+=a;
            }
        }
        return best;
    }

    @Test void reachesStillAndMovingMarks() {
        double[][] marks={{40,0,3},{-90,-4,20},{10,6,-120},{70,1,70}};
        double[][] drifts={{0,0,0},{.3,0,.1},{-.25,0,.3}};
        for(var mark:marks) for(var drift:drifts) {
            var aim=Ballistics.solve(mark[0],mark[1],mark[2],drift[0],drift[1],drift[2],0,0,0,4,Ballistics.Shell.SHOT,LOW,HIGH);
            assertNotNull(aim);
            assertTrue(miss(aim,4,new double[3],mark,drift)<1.2,"missed by "+miss(aim,4,new double[3],mark,drift));
        }
    }
    @Test void keepsOwnWayOfTheShip() {
        double[] ship={.2,0,-.25},mark={-60,2,45},drift={.1,0,.2};
        var aim=Ballistics.solve(mark[0],mark[1],mark[2],drift[0],drift[1],drift[2],ship[0],ship[1],ship[2],4,Ballistics.Shell.SHOT,LOW,HIGH);
        assertNotNull(aim);
        assertTrue(miss(aim,4,ship,mark,drift)<2.5);
    }
    @Test void refusesWhatItCannotReach() {
        assertNull(Ballistics.solve(900,0,0,0,0,0,0,0,0,4,Ballistics.Shell.SHOT,LOW,HIGH));
        assertTrue(Double.isNaN(Ballistics.pitch(20,40,1,Ballistics.Shell.SHOT,LOW,HIGH)));
    }
    @Test void lowArcFirst() {
        double pitch=Ballistics.pitch(60,0,4,Ballistics.Shell.SHOT,LOW,Math.toRadians(80));
        assertTrue(pitch>0 && pitch<Math.toRadians(12));
    }
    @Test void reachGrowsWithPowder() {
        double one=Ballistics.reach(2,Ballistics.Shell.SHOT,HIGH),two=Ballistics.reach(4,Ballistics.Shell.SHOT,HIGH);
        assertTrue(two>2.5*one);
        assertTrue(two>120 && two<320,"reach "+two);
    }
}
