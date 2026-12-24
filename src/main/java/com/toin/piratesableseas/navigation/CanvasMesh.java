package com.toin.piratesableseas.navigation;

/** Local coordinates: x along spar, y down, z toward the bow of a square rig. */
final class CanvasMesh {
    private static final int MAX=25*25;
    final Particles p=new Particles(MAX);
    final double[] nx=new double[MAX],ny=new double[MAX],nz=new double[MAX];
    private final double[] rx=new double[MAX], ry=new double[MAX], rz=new double[MAX];
    private final double[] links=new double[MAX*6];
    private int cells,stride;
    private double last=Double.NaN, height,width;
    double opening,frame=Double.NaN;
    int portLead,starboardLead;
    private double mastX,mastLimit=Double.POSITIVE_INFINITY;

    void mast(boolean inFront,double trim) {
        mastX=Math.sin(trim);
        mastLimit=inFront ? Math.max(0,Math.cos(trim)-.41-.325) : Double.POSITIVE_INFINITY;
    }
    private double aback;
    /** From 0, filled toward the bow, to 1, pressed flat against the mast. */
    void aback(double share) { aback=share; }
    int resolution() { return cells; }
    double port,starboard;
    int corner(int side) { return cells*stride+(side>0 ? cells:0); }
    private int cut;
    private byte[] profile=SailingMath.fullProfile();
    private double phase;

    double z(int x,int y) { return p.z[y*stride+x]; }

    void update(double now,int n,double target,double pressure,double height,double stiffness) {
        simulate(now,n,target,pressure,0,5,height,stiffness,0,profile,0,9.81,0,0,0);
    }

    void simulate(double now,int n,double target,double normalWind,double across,
                  double w,double h,double mass,int shape,byte[] pattern,double gx,double gy,double gz,
                  double wet,double seed) {
        if (n!=cells || width!=w || height!=h || shape!=cut || !java.util.Arrays.equals(profile,pattern)
                || !Double.isFinite(last)) {
            cells=n; stride=n+1; width=w; height=h; cut=shape; profile=pattern.clone(); phase=seed;
            opening=target;
            rest();
            for(int i=0;i<stride*stride;i++) p.place(i,rx[i],ry[i],rz[i]);
            last=now-1./60;
        }
        // Server time corrections and long frames must not erase the inflated surface.
        if (now<last || now-last>=.5) last=now-1./60;
        for(int step=0;step<6 && last+1./60<=now+1e-9;step++) {
            last+=1./60;
            double prev=opening;
            opening+=Math.clamp((target-opening)*.38,-.018,.018);
            if(Math.abs(target-opening)<.0001) opening=target;
            if (prev!=opening) rest();
            normals();
            integrate(normalWind,across,mass,wet,gx,gy,gz);
            for(int pass=0;pass<(n>12?5:3);pass++) solve(pass,aback>.3?-9:Math.clamp(-normalWind/3,0,1)*opening*.12);
        }
        if (now-last>.1) last=now;
        normals();
    }

    private void rest() {
        double drop=.27+(height-.27)*opening;
        double gathered=1-opening;
        for(int y=0;y<=cells;y++) {
            double v=(double)y/cells;
            double span=SailingMath.span(cut,v,profile);
            double offset=SailingMath.offset(cut,v,profile);
            for(int x=0;x<=cells;x++) {
                int i=y*stride+x;
                double u=(double)x/cells;
                rx[i]=width*((u-.5)*span+offset);
                ry[i]=drop*v + gathered*.07*Math.sin(u*5*Math.PI)*v;
                rz[i]=gathered*.086*(1-Math.cos(v*Math.PI*8));
                if (y==0) continue;
                if (x>0) link(i,i-1,0);
                link(i,i-stride,1);
                if (x>0) link(i,i-stride-1,2);
                if (x<cells) link(i,i-stride+1,3);
                if (x>1) link(i,i-2,4);
                if (y>1) link(i,i-2*stride,5);
            }
        }
    }

    private void link(int i,int j,int slot) {
        double a=rx[i]-rx[j], b=ry[i]-ry[j], c=rz[i]-rz[j];
        links[6*i+slot]=Math.sqrt(a*a+b*b+c*c)*(1+opening*(slot==0?.038:.014));
    }

    private void integrate(double wind,double across,double mass,double wet,double gx,double gy,double gz) {
        double inertia=mass*(1+.38*wet);
        double damping=.977-.019*(mass-1)-.012*wet;
        double flow=Math.min(22,Math.hypot(wind,across));
        double time=last+phase;
        for(int y=1;y<=cells;y++) {
            double v=(double)y/cells;
            for(int x=0;x<=cells;x++) {
                int i=y*stride+x;
                double u=(double)x/cells;
                double a=across-60*(p.x[i]-p.px[i]);
                double b=-60*(p.y[i]-p.py[i]);
                double c=wind-60*(p.z[i]-p.pz[i]);
                double incidence=Math.clamp(a*nx[i]+b*ny[i]+c*nz[i],-24,24);
                double ripple=Math.sin(time*2.4+u*4-v*3);
                double load=incidence*Math.abs(incidence)*.36*(1+.18*ripple)*opening/inertia;
                // Weak restoring pressure gives different frame rates the same equilibrium camber.
                double camber=.21*Math.min(width,height*opening)*Math.min(1,Math.max(0,wind)/6)
                        *Math.sin(Math.PI*u)*Math.sin(Math.PI*v);
                if (aback>0) camber=camber*Math.max(0,1-2*aback)
                        -.15*Math.min(width,height*opening)*Math.max(0,2*aback-1)*Math.sin(Math.PI*u)*Math.sin(Math.PI*v);
                double recovery=opening*(camber-p.z[i])*32;
                double edge=Math.pow(Math.abs(u*2-1),4)+v*v*v;
                double flutter=flow*edge*Math.sin(time*13-v*8+u*6)*(.42+.7*Math.abs(across)/(flow+1));
                p.advance(i,damping,gx+nx[i]*load+.13*a,gy+ny[i]*load+.13*b,
                        gz+nz[i]*load+.13*c+recovery+flutter*opening/inertia);
                // Head is sewn to the yard. The two lower clews are held by elastic sheets.
                double pull=x==0 ? port : starboard;
                double foot = y==cells && (x==0 || x==cells) ? .24+.58*pull : 0;
                double gather = .65*Math.pow(1-opening,4);
                double spring = Math.min(1,foot+gather);
                p.x[i]+=(rx[i]-p.x[i])*(spring+.009);
                p.y[i]+=(ry[i]*(1-(.095-.08*pull)*opening)-p.y[i])*(spring+.004);
                p.z[i]+=(rz[i]-p.z[i])*(spring+.0015);
                if (foot>0) {
                    int lead=x==0?portLead:starboardLead;
                    double travel=.18*pull*opening*spring;
                    p.x[i]+=travel*SailingMath.component(lead,0);
                    p.y[i]+=travel*SailingMath.component(lead,8);
                    p.z[i]+=travel*SailingMath.component(lead,16);
                }
            }
        }
    }

    private void solve(int pass,double minimum) {
        for(int y=1;y<=cells;y++) for(int col=0;col<=cells;col++) {
            int x=(pass%2==0?col:cells-col), i=y*stride+x;
            boolean pinned=y==1;
            p.constrain(i,i-stride,links[6*i+1],.98,pinned,false);
            if(x>0) {
                p.constrain(i,i-1,links[6*i],.96,false,false);
                p.constrain(i,i-stride-1,links[6*i+2],.49,pinned,false);
            }
            if(x<cells) p.constrain(i,i-stride+1,links[6*i+3],.49,pinned,false);
            if(x>1) p.constrain(i,i-2,links[6*i+4],.23,false,false);
            if(y>1) p.constrain(i,i-2*stride,links[6*i+5],.24,y==2,false);
        }
        // Project after all pair constraints: a later neighbour can move a previously clamped vertex.
        for (int i=stride;i<stride*stride;i++) {
            if(opening==0) p.place(i,rx[i],ry[i],rz[i]);
            double u=(i%stride)/(double)cells, v=(i/stride)/(double)cells;
            double belly=minimum*(4*u*(1-u))*(4*v*(1-v));
            if (minimum>=0 && p.z[i]<belly) p.z[i]=p.pz[i]=belly;
            // Laid aback the canvas wraps the mast behind it and goes no further.
            if (minimum<0 && Math.abs(p.x[i])<.45 && p.z[i]<-1.02) p.z[i]=p.pz[i]=-1.02;
            if (Math.abs(p.x[i]-mastX)<.32 && p.z[i]>mastLimit) p.z[i]=p.pz[i]=mastLimit;
            p.y[i]=Math.max(.01,p.y[i]);
        }
    }

    private void normals() {
        for(int y=0;y<=cells;y++) for(int x=0;x<=cells;x++) {
            int i=y*stride+x;
            int l=x==0?i:i-1, r=x==cells?i:i+1, t=y==0?i:i-stride, b=y==cells?i:i+stride;
            double ax=p.x[r]-p.x[l],ay=p.y[r]-p.y[l],az=p.z[r]-p.z[l];
            double bx=p.x[b]-p.x[t],by=p.y[b]-p.y[t],bz=p.z[b]-p.z[t];
            double a=ay*bz-az*by,d=az*bx-ax*bz,c=ax*by-ay*bx;
            double len=Math.sqrt(a*a+d*d+c*c);
            if(len<1e-9) { nx[i]=ny[i]=0; nz[i]=1; }
            else { nx[i]=a/len; ny[i]=d/len; nz[i]=c/len; }
        }
    }
}
