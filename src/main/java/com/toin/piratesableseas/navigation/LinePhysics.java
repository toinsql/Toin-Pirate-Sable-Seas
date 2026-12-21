package com.toin.piratesableseas.navigation;

/** Rope in metres. The drum pays out to follow the moving yard and can be overloaded. */
final class LinePhysics {
    double paid;
    double tension;
    int overload;

    static double stretch(double run,double paid) {
        return Math.max(0,run-paid)/Math.max(1,paid);
    }

    boolean tick(double run,double load,double speed,double strength) {
        if (!(paid>0)) paid=run*1.025;
        double aim=run*(1+.048/(1+4*load));
        paid+=Math.clamp(aim-paid,-speed,speed);
        double stress=load+stretch(run,paid)*5;
        tension+=.22*(stress-tension);
        overload=tension>strength ? overload+1 : Math.max(0,overload-2);
        return overload>=40;
    }

    void reset() { paid=tension=0; overload=0; }

    static final class Span {
        final Particles p=new Particles(33);
        int count;
        private double last=Double.NaN;

        void solve(double now,double ax,double ay,double az,double bx,double by,double bz,
                   double slack,double gx,double gy,double gz) {
            double x=bx-ax,y=by-ay,z=bz-az;
            double d=Math.sqrt(x*x+y*y+z*z);
            if (count==0 || Math.abs(count-Math.min(32,d*3))>5) {
                count=Math.clamp((int)Math.ceil(d*3),4,32);
                last=now-1./60;
                for (int i=0;i<=count;i++) {
                    double t=(double)i/count;
                    p.place(i,ax+x*t,ay+y*t-d*Math.sqrt(slack)*2*t*(1-t),az+z*t);
                }
            }
            if (now<last || now-last>=.4) last=now-1./60;
            p.place(0,ax,ay,az);
            p.place(count,bx,by,bz);
            double unit=Math.max(.001,d*(1+slack)/count);
            for(int step=0;step<6 && last+1./60<=now+1e-9;step++) {
                last+=1./60;
                for (int i=1;i<count;i++) p.advance(i,.968,gx,gy,gz);
                for(int k=0;k<8;k++) {
                    for(int i=1;i<count;i++) {
                        int a=k%2==0 ? i : count-i;
                        p.constrain(a,a-1,unit,.96,a==1,true);
                        p.constrain(a,a+1,unit,.96,a==count-1,true);
                    }
                }
            }
            if (now-last>.1) last=now;
        }
    }
}
