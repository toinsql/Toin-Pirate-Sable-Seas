package com.toin.piratesableseas.navigation;

import org.joml.Vector3d;

/**
 * Sails that lie along the ship. Lengths are in blocks. The rig frame has x to port, y up and z to the bow, with the
 * origin in the block that carries the sail: a hoop on the mast, or the foot of a stay. A boom at a positive angle
 * points to port. Pure geometry and polars, shared by physics, hits, ropes and rendering.
 */
enum ForeAft {
    // name, on a stay, brailed up to its spar, share of width x height, camber, speeds at 0 30 45 60 90 120 150 180 degrees off the wind
    GAFF("Carangueja",false,false,.92,.13, .05,.30,.46,.56,.66,.62,.50,.42),
    BERMUDA("Bermuda",false,false,.56,.10, .05,.42,.58,.64,.64,.55,.42,.34),
    LATEEN("Latina",false,true,.72,.12, .05,.36,.52,.60,.66,.58,.46,.38),
    LUG("Pendão",false,false,.97,.12, .05,.26,.42,.54,.62,.60,.54,.48),
    JUNK("Junco",false,false,1.05,.06, .05,.28,.42,.52,.58,.56,.52,.50),
    SPRIT("Espicha",false,true,.93,.14, .05,.24,.40,.52,.62,.58,.48,.40),
    CLAW("Garra de caranguejo",false,true,.49,.16, .05,.26,.44,.60,.76,.70,.54,.42),
    JIB("Bujarrona",true,false,.43,.13, .05,.42,.56,.60,.58,.48,.32,.20),
    STAYSAIL("Vela de estai",true,false,.48,.11, .05,.40,.54,.60,.60,.50,.34,.24);

    /** Cuts below this number are the square ones, hung from a yard. */
    static final int FIRST=5;
    static final int LAST=FIRST+values().length-1;
    static final int LOOSE=80,CLOSE=6;
    /** Share of the best trim that the sheet finds on its own. */
    static final double AUTO=.93;
    final String title;
    final boolean stay,brail;
    final double fill,camber;
    private final double[] polar;

    ForeAft(String title,boolean stay,boolean brail,double fill,double camber,double... polar) {
        this.title=title; this.stay=stay; this.brail=brail; this.fill=fill; this.camber=camber; this.polar=polar;
    }
    static boolean is(int cut) { return cut>=FIRST && cut<=LAST; }
    static ForeAft of(int cut) { return values()[Math.clamp(cut-FIRST,0,values().length-1)]; }
    int cut() { return FIRST+ordinal(); }
    boolean boom() { return this==GAFF || this==BERMUDA || this==LUG || this==JUNK || this==STAYSAIL; }

    // ------------------------------------------------------------ polars
    private static final double[] BEARINGS={0,30,45,60,90,120,150,180};
    /** Degrees between the bow and the place the wind comes from. */
    static double bearing(double along,double across) { return 180-Math.toDegrees(Math.atan2(Math.abs(across),along)); }
    double push(double bearing) {
        double b=Math.clamp(bearing,0,180);
        int i=1;
        while(i<7 && b>BEARINGS[i]) i++;
        double t=(b-BEARINGS[i-1])/(BEARINGS[i]-BEARINGS[i-1]);
        t=t*t*(3-2*t);
        return polar[i-1]+(polar[i]-polar[i-1])*t;
    }
    /** Boom angle that fills the sail best on this course. */
    static double best(double bearing) { return Math.clamp((bearing-24)*.53,CLOSE,LOOSE); }
    static double trimmed(double bearing,double angle) {
        double off=(Math.abs(angle)-best(bearing))/48;
        return Math.max(.3,1-off*off);
    }
    /** Strength of the pull on this course, around 1 with the wind abeam. */
    double power(double along,double across,double angle,boolean auto) {
        double b=bearing(along,across);
        return .45+.85*push(b)/.64*(auto?AUTO:trimmed(b,angle));
    }
    /** Speed this sail can hold, on the same scale as SailingMath.targetSpeed. */
    double targetSpeed(double mass,double along,double across,double angle,boolean auto) {
        double speed=Math.hypot(along,across);
        double b=bearing(along,across);
        double drive=push(b)*(auto?AUTO:trimmed(b,angle));
        // The tall yard of a lateen reaches the wind that a calm sea leaves above the deck.
        double breeze=this==LATEEN?speed+3*Math.exp(-speed/6):speed;
        return 1.35*(6-2*Math.clamp((mass-20)/1980,0,1))*(.45+Math.min(.85,breeze/10*drive));
    }

    // ------------------------------------------------------------ geometry
    /** s runs aft from the mast, y up. */
    private record P(double s,double y) {}
    private P corner(int k,double w,double h,double rake) {
        return switch(this) {
            case GAFF -> switch(k) { case 0->new P(.32,-.1); case 1->new P(.32+.52*w,.56*w); case 2->new P(.32,.35-h); default->new P(w,.35-h); };
            case BERMUDA -> switch(k) { case 0->new P(.3,-.05); case 1->new P(.55,0); case 2->new P(.3,.35-h); default->new P(w,.4-h); };
            case LATEEN -> switch(k) { case 0,2->new P(-.42*w,-.62*h); case 1->new P(.42*w,.62*h); default->new P(.58*w,.45-h); };
            case LUG -> switch(k) { case 0->new P(-.24*w,-.09*w); case 1->new P(.66*w,.25*w); case 2->new P(-.2*w,.4-h); default->new P(.8*w,.4-h); };
            case JUNK -> switch(k) { case 0->new P(-.2*w,-.02*w); case 1->new P(.62*w,.32*w); case 2->new P(-.2*w,.4-h); default->new P(.8*w,.45-h); };
            case SPRIT -> switch(k) { case 0->new P(.3,-.1); case 1->new P(.86*w,.34*w); case 2->new P(.3,.5-h); default->new P(w,.8-h); };
            case CLAW -> switch(k) { case 0,2->new P(-.12*w,.5-h); case 1->new P(.3*w,.32*h); default->new P(.88*w,-.42*h); };
            case JIB -> switch(k) { case 0,1->new P(rake*h,h); case 2->new P(.25*rake+.1,.25); default->new P(w,.65); };
            case STAYSAIL -> switch(k) { case 0->new P(rake*h*.62,h*.62); case 1->new P(rake*h+.12*w,h*.94); case 2->new P(.25*rake+.1,.3); default->new P(w,.45); };
        };
    }
    /** How far the free edge of the sail stands out from the straight line between its corners, in widths. */
    private double roach() {
        return switch(this) { case BERMUDA->.13; case JUNK->.10; case GAFF->.03; case CLAW->-.20; case LATEEN,JIB->-.035; default->0; };
    }
    /** The spars of a crab claw are bent. */
    private double bend(double u,double v) { return this==CLAW?.3*u*(1-u)*(1-2*v):0; }

    /** A point of the sail before any wind is in it. u from luff to leech, v from head to foot. */
    Vector3d point(double w,double h,double rake,double angle,double open,double u,double v,Vector3d out) {
        double o=.05+.95*Math.clamp(open,0,1);
        double row=brail?v*o:v;
        var a=corner(0,w,h,rake); var b=corner(1,w,h,rake); var c=corner(2,w,h,rake); var d=corner(3,w,h,rake);
        double ls=a.s+(c.s-a.s)*row,ly=a.y+(c.y-a.y)*row,rs=b.s+(d.s-b.s)*row,ry=b.y+(d.y-b.y)*row;
        double s=ls+(rs-ls)*u+roach()*w*u*u*4*row*(1-row),y=ly+(ry-ly)*u+bend(u,row)*h;
        if(!brail) {
            // Lowered, not rolled: everything above the foot comes down along the mast or the stay.
            double fs=c.s+(d.s-c.s)*u,fy=c.y+(d.y-c.y)*u;
            y=fy+(y-fy)*o;
            s=stay?fs+(s-fs)*o:s;
        }
        return swing(s,y,rake,angle,out);
    }
    /** Turns a point of the ship's centre plane with the boom, about the mast or about the stay. */
    Vector3d swing(double s,double y,double rake,double angle,Vector3d out) {
        double t=Math.toRadians(angle);
        out.set(0,y,-s);
        if(!stay) return out.set(s*Math.sin(t),y,-s*Math.cos(t));
        double n=Math.sqrt(1+rake*rake);
        // The stay leans aft going up: axis (0, 1, -rake).
        return out.rotateAxis(-t,0,1/n,-rake/n);
    }
    /** Unit normal of the sail plane, on the side that the boom points to. */
    static Vector3d normal(double angle,Vector3d out) {
        double t=Math.toRadians(angle),k=angle<0?-1:1;
        return out.set(k*Math.cos(t),0,k*Math.sin(t));
    }
    /** Ends of a straight spar, in the centre plane. Null when this sail has no such spar. */
    double[] spar(int k,double w,double h,double rake,double open) {
        double o=.05+.95*Math.clamp(open,0,1);
        P a=corner(0,w,h,rake),b=corner(1,w,h,rake),c=corner(2,w,h,rake),d=corner(3,w,h,rake);
        double drop=brail?1:o;
        return switch(k) {
            case 0 -> switch(this) {
                case GAFF,LUG,JUNK -> {
                    double ay=c.y+(a.y-c.y)*drop,by=d.y+(b.y-d.y)*drop;
                    // Stowed, the gaff rests along the boom.
                    yield new double[]{a.s-(this==GAFF?.3:.25),ay+.09,b.s+.3,by+.12};
                }
                case LATEEN -> new double[]{a.s*1.06,a.y*1.06,b.s*1.08,b.y*1.08};
                case SPRIT -> new double[]{.12,.45*(-h),b.s*(.35+.65*o)+.1,b.y+(-.2*h)*(1-o)};
                default -> null;
            };
            case 1 -> boom()?new double[]{this==LUG || this==JUNK?c.s-.2:stay?.2:0,c.y-.14,d.s+.35,d.y-.14}:null;
            default -> null;
        };
    }

    // ------------------------------------------------------------ hits
    /** Where a segment goes through the cloth: {t,u,v}, or null. Positions in the rig frame. */
    double[] hit(double w,double h,double rake,double angle,double open,Vector3d from,Vector3d step) {
        final int n=4;
        double best=2;
        double[] found=null;
        var a=new Vector3d(); var b=new Vector3d(); var c=new Vector3d(); var d=new Vector3d();
        for(int j=0;j<n;j++) for(int i=0;i<n;i++) {
            point(w,h,rake,angle,open,i/(double)n,j/(double)n,a);
            point(w,h,rake,angle,open,(i+1)/(double)n,j/(double)n,b);
            point(w,h,rake,angle,open,i/(double)n,(j+1)/(double)n,c);
            point(w,h,rake,angle,open,(i+1)/(double)n,(j+1)/(double)n,d);
            var one=triangle(a,b,c,from,step);
            if(one!=null && one[0]<best) { best=one[0]; found=new double[]{best,(i+one[1])/n,(j+one[2])/n}; }
            var two=triangle(d,c,b,from,step);
            if(two!=null && two[0]<best) { best=two[0]; found=new double[]{best,(i+1-two[1])/n,(j+1-two[2])/n}; }
        }
        return found;
    }
    private static double[] triangle(Vector3d a,Vector3d b,Vector3d c,Vector3d from,Vector3d step) {
        var e=new Vector3d(b).sub(a); var f=new Vector3d(c).sub(a);
        var p=new Vector3d(step).cross(f);
        double det=e.dot(p);
        if(Math.abs(det)<1e-9) return null;
        var s=new Vector3d(from).sub(a);
        double u=s.dot(p)/det;
        if(u<-1e-9 || u>1+1e-9) return null;
        s.cross(e);
        double v=step.dot(s)/det;
        if(v<-1e-9 || u+v>1+1e-9) return null;
        double t=f.dot(s)/det;
        return t<=0 || t>1?null:new double[]{t,u,v};
    }
    /** Surface of the open sail, from the same points that are drawn. */
    double measure(double w,double h,double rake) {
        final int n=12;
        double sum=0;
        var p=new Vector3d[(n+1)*(n+1)];
        for(int j=0;j<=n;j++) for(int i=0;i<=n;i++) p[j*(n+1)+i]=point(w,h,rake,0,1,i/(double)n,j/(double)n,new Vector3d());
        for(int j=0;j<n;j++) for(int i=0;i<n;i++) {
            int k=j*(n+1)+i;
            sum+=new Vector3d(p[k+n+2]).sub(p[k]).cross(new Vector3d(p[k+n+1]).sub(p[k+1])).length()*.5;
        }
        return sum;
    }
}
