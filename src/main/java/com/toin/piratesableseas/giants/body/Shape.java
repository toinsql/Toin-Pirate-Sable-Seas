package com.toin.piratesableseas.giants.body;

/**
 * A body in one pose, as something solid. Queries look at the triangles that are drawn, cut into thin columns with
 * exact heights, so any slope or moving fin behaves like small steps that a player walks up.
 */
public final class Shape {
    public static final double CELL=.25;
    public final Body body;
    /** Skin matrices, see {@link Rig#bake}. */
    public final float[] frame;
    public final double x,y,z;
    /** Cuts without meat, and cuts already carried away. */
    public final long flensed,gone;
    private final float[] middle;
    private final float[] reach;
    private final float[][] points;
    public final double minX,minY,minZ,maxX,maxY,maxZ;

    @FunctionalInterface public interface Boxes { void box(double x0,double y0,double z0,double x1,double y1,double z1); }

    public Shape(Body body,float[] frame,double x,double y,double z,long flensed,long gone) {
        this.body=body;
        this.frame=frame;
        this.x=x; this.y=y; this.z=z;
        this.flensed=flensed;
        this.gone=gone;
        int n=body.hunks.length;
        middle=new float[n*6];
        reach=new float[n];
        points=new float[n][];
        float x0=1e9f,y0=1e9f,z0=1e9f,x1=-1e9f,y1=-1e9f,z1=-1e9f;
        for(int i=0;i<n;i++) {
            var h=body.hunks[i];
            if(!there(h)) continue;
            put(h.from(),middle,i*6);
            put(h.to(),middle,i*6+3);
            if(h.air()) continue;
            int m=body.first[h.from()]*12;
            float scale=(float)Math.sqrt(frame[m]*frame[m]+frame[m+4]*frame[m+4]+frame[m+8]*frame[m+8]);
            float r=reach[i]=h.radius*Math.max(1,scale)+.05f;
            for(int k=0;k<6;k+=3) {
                x0=Math.min(x0,middle[i*6+k]-r); x1=Math.max(x1,middle[i*6+k]+r);
                y0=Math.min(y0,middle[i*6+k+1]-r); y1=Math.max(y1,middle[i*6+k+1]+r);
                z0=Math.min(z0,middle[i*6+k+2]-r); z1=Math.max(z1,middle[i*6+k+2]+r);
            }
        }
        if(x0>x1) x0=y0=z0=x1=y1=z1=0;
        minX=x+x0; minY=y+y0; minZ=z+z0;
        maxX=x+x1; maxY=y+y1; maxZ=z+z1;
    }

    /** Whether a piece is part of the body now. Bones only show where the meat is off. */
    public boolean there(Body.Hunk h) { return there(h,flensed,gone); }
    public static boolean there(Body.Hunk h,long flensed,long gone) {
        if(h.cut<0) return !h.bone();
        long bit=1L<<h.cut;
        return (gone&bit)==0 && h.bone()==((flensed&bit)!=0);
    }

    /** A vertex of the sculpture, around the entity. */
    private void put(int v,float[] out,int o) {
        float px=body.vertex[v*3],py=body.vertex[v*3+1],pz=body.vertex[v*3+2],w=body.weight[v];
        int a=body.first[v]*12,b=body.second[v]*12;
        for(int k=0;k<3;k++) {
            float q=frame[a]*px+frame[a+1]*py+frame[a+2]*pz+frame[a+3];
            if(w<1) q=q*w+(1-w)*(frame[b]*px+frame[b+1]*py+frame[b+2]*pz+frame[b+3]);
            out[o+k]=q;
            a+=4; b+=4;
        }
    }
    private float[] points(int i) {
        var p=points[i];
        if(p==null) {
            var h=body.hunks[i];
            p=new float[h.verts.length*3];
            for(int k=0;k<h.verts.length;k++) put(h.verts[k],p,k*3);
            points[i]=p;
        }
        return p;
    }
    private boolean near(int i,double x0,double y0,double z0,double x1,double y1,double z1) {
        float r=reach[i];
        if(r==0) return false;
        int o=i*6;
        return Math.min(middle[o],middle[o+3])-r<=x1 && Math.max(middle[o],middle[o+3])+r>=x0
                && Math.min(middle[o+1],middle[o+4])-r<=y1 && Math.max(middle[o+1],middle[o+4])+r>=y0
                && Math.min(middle[o+2],middle[o+5])-r<=z1 && Math.max(middle[o+2],middle[o+5])+r>=z0;
    }
    public boolean touches(double x0,double y0,double z0,double x1,double y1,double z1) {
        return x0<=maxX && x1>=minX && y0<=maxY && y1>=minY && z0<=maxZ && z1>=minZ;
    }

    /** Heights where the vertical line over (px,pz) enters and leaves piece i. False when it misses. */
    private boolean column(int i,double px,double pz,double[] out) {
        var p=points(i);
        var q=body.hunks[i].local;
        double lo=1e9,hi=-1e9;
        for(int f=0;f<q.length;f+=4) for(int s=0;s<2;s++) {
            int a=q[f]*3,b=q[f+1+s]*3,c=q[f+2+s]*3;
            double ax=p[a]-px,az=p[a+2]-pz,bx=p[b]-px,bz=p[b+2]-pz,cx=p[c]-px,cz=p[c+2]-pz;
            if(ax>0 && bx>0 && cx>0 || ax<0 && bx<0 && cx<0 || az>0 && bz>0 && cz>0 || az<0 && bz<0 && cz<0) continue;
            double u=bx*cz-bz*cx,v=cx*az-cz*ax,w=ax*bz-az*bx;
            if(!(u>=0 && v>=0 && w>=0 || u<=0 && v<=0 && w<=0)) continue;
            double sum=u+v+w;
            if(Math.abs(sum)<1e-9) continue;
            double h=(p[a+1]*u+p[b+1]*v+p[c+1]*w)/sum;
            if(h<lo) lo=h;
            if(h>hi) hi=h;
        }
        out[0]=lo;
        out[1]=hi;
        return hi>=lo;
    }

    /** Boxes that something moving inside this region could bump into. */
    public void collect(double x0,double y0,double z0,double x1,double y1,double z1,Boxes out) {
        if(!touches(x0,y0,z0,x1,y1,z1)) return;
        // Cells follow the world grid, so they don't crawl under someone who stands still.
        long gx0=(long)Math.floor(x0/CELL),gx1=(long)Math.floor(x1/CELL),gz0=(long)Math.floor(z0/CELL),gz1=(long)Math.floor(z1/CELL);
        if((gx1-gx0+1)*(gz1-gz0+1)>1600) return;
        double lx0=x0-x,ly0=y0-y,lz0=z0-z,lx1=x1-x,ly1=y1-y,lz1=z1-z;
        var at=new double[2];
        for(int i=0;i<reach.length;i++) {
            if(!near(i,lx0-CELL,ly0,lz0-CELL,lx1+CELL,ly1,lz1+CELL)) continue;
            int o=i*6;
            float r=reach[i];
            long cx0=Math.max(gx0,(long)Math.floor((x+Math.min(middle[o],middle[o+3])-r)/CELL)),cx1=Math.min(gx1,(long)Math.floor((x+Math.max(middle[o],middle[o+3])+r)/CELL));
            long cz0=Math.max(gz0,(long)Math.floor((z+Math.min(middle[o+2],middle[o+5])-r)/CELL)),cz1=Math.min(gz1,(long)Math.floor((z+Math.max(middle[o+2],middle[o+5])+r)/CELL));
            for(long gx=cx0;gx<=cx1;gx++) for(long gz=cz0;gz<=cz1;gz++) {
                double lo=1e9,hi=-1e9;
                // Four samples per cell, so that a thin fin isn't lost between two columns.
                for(int s=0;s<4;s++) if(column(i,(gx+.25+.5*(s&1))*CELL-x,(gz+.25+.5*(s>>1))*CELL-z,at)) { lo=Math.min(lo,at[0]); hi=Math.max(hi,at[1]); }
                if(hi<lo || hi<ly0 || lo>ly1) continue;
                if(hi-lo<.06) lo=hi-.06;
                out.box(gx*CELL,y+Math.max(lo,ly0-2),gz*CELL,(gx+1)*CELL,y+Math.min(hi,ly1+2),(gz+1)*CELL);
            }
        }
    }

    /** Highest surface under a footprint between two heights. Returns negative infinity when there is none; piece[0] gets the piece. */
    public double top(double x0,double z0,double x1,double z1,double minY,double maxY,int[] piece) {
        double best=Double.NEGATIVE_INFINITY;
        if(!touches(x0,minY,z0,x1,maxY,z1)) return best;
        var at=new double[2];
        for(int i=0;i<reach.length;i++) {
            if(!near(i,x0-x,minY-y,z0-z,x1-x,maxY-y,z1-z)) continue;
            for(int a=0;a<4;a++) for(int c=0;c<4;c++) {
                if(!column(i,x0+(x1-x0)*a/3-x,z0+(z1-z0)*c/3-z,at)) continue;
                double h=at[1]+y;
                if(h<=maxY && h>=minY && h>best) { best=h; if(piece!=null) piece[0]=i; }
            }
        }
        return best;
    }
    /** The piece that a box is inside of or touches, or -1. */
    public int solid(double x0,double y0,double z0,double x1,double y1,double z1) {
        if(!touches(x0,y0,z0,x1,y1,z1)) return -1;
        var at=new double[2];
        for(int i=0;i<reach.length;i++) {
            if(!near(i,x0-x,y0-y,z0-z,x1-x,y1-y,z1-z)) continue;
            for(int a=0;a<4;a++) for(int c=0;c<4;c++)
                if(column(i,x0+(x1-x0)*a/3-x,z0+(z1-z0)*c/3-z,at) && at[1]+y>y0 && at[0]+y<y1) return i;
        }
        return -1;
    }

    /** Where a line meets the skin. */
    public static final class Hit {
        /** Share of the way, 0 to 1. */
        public double at=2;
        public int hunk=-1;
        public double x,y,z,nx,ny,nz;
    }
    /** First piece on the way, or null. grow fattens the body a little, for things that aren't points. */
    public Hit ray(double fx,double fy,double fz,double tx,double ty,double tz) {
        if(!touches(Math.min(fx,tx),Math.min(fy,ty),Math.min(fz,tz),Math.max(fx,tx),Math.max(fy,ty),Math.max(fz,tz))) return null;
        double ox=fx-x,oy=fy-y,oz=fz-z,dx=tx-fx,dy=ty-fy,dz=tz-fz,len=dx*dx+dy*dy+dz*dz;
        if(len<1e-12) return null;
        Hit hit=null;
        for(int i=0;i<reach.length;i++) {
            if(reach[i]==0) continue;
            int o=i*6;
            double mx=(middle[o]+middle[o+3])*.5,my=(middle[o+1]+middle[o+4])*.5,mz=(middle[o+2]+middle[o+5])*.5;
            double half=.5*Math.sqrt(sq(middle[o]-middle[o+3])+sq(middle[o+1]-middle[o+4])+sq(middle[o+2]-middle[o+5]))+reach[i];
            double k=Math.clamp(((mx-ox)*dx+(my-oy)*dy+(mz-oz)*dz)/len,0,1);
            if(sq(ox+dx*k-mx)+sq(oy+dy*k-my)+sq(oz+dz*k-mz)>half*half) continue;
            var p=points(i);
            var q=body.hunks[i].local;
            for(int f=0;f<q.length;f+=4) for(int s=0;s<2;s++) {
                int a=q[f]*3,b=q[f+1+s]*3,c=q[f+2+s]*3;
                double ex=p[b]-p[a],ey=p[b+1]-p[a+1],ez=p[b+2]-p[a+2],gx=p[c]-p[a],gy=p[c+1]-p[a+1],gz=p[c+2]-p[a+2];
                double hx=dy*gz-dz*gy,hy=dz*gx-dx*gz,hz=dx*gy-dy*gx,det=ex*hx+ey*hy+ez*hz;
                if(Math.abs(det)<1e-12) continue;
                double inv=1/det,sx=ox-p[a],sy=oy-p[a+1],sz=oz-p[a+2],u=(sx*hx+sy*hy+sz*hz)*inv;
                if(u<-1e-6 || u>1+1e-6) continue;
                double qx=sy*ez-sz*ey,qy=sz*ex-sx*ez,qz=sx*ey-sy*ex,v=(dx*qx+dy*qy+dz*qz)*inv;
                if(v<-1e-6 || u+v>1+1e-6) continue;
                double t=(gx*qx+gy*qy+gz*qz)*inv;
                if(t<0 || t>1 || hit!=null && t>=hit.at) continue;
                if(hit==null) hit=new Hit();
                hit.at=t;
                hit.hunk=i;
                double nx=ey*gz-ez*gy,ny=ez*gx-ex*gz,nz=ex*gy-ey*gx,l=Math.sqrt(nx*nx+ny*ny+nz*nz);
                if(nx*dx+ny*dy+nz*dz>0) l=-l;
                hit.nx=nx/l; hit.ny=ny/l; hit.nz=nz/l;
            }
        }
        if(hit!=null) { hit.x=fx+dx*hit.at; hit.y=fy+dy*hit.at; hit.z=fz+dz*hit.at; }
        return hit;
    }
    private static double sq(double v) { return v*v; }

    /** Nearest piece to a point and how far its skin is (0 inside). */
    public int nearest(double px,double py,double pz,double[] distance) {
        double lx=px-x,ly=py-y,lz=pz-z,best=1e18;
        int found=-1;
        for(int i=0;i<reach.length;i++) {
            // The round hull around a piece is never further than the piece itself.
            if(reach[i]==0 || gap(i,lx,ly,lz)>=Math.max(best,0)) continue;
            double d=skin(i,lx,ly,lz);
            if(d<best) { best=d; found=i; }
        }
        if(distance!=null) distance[0]=Math.max(0,best);
        return found;
    }
    /** Distance to the faces of one piece, negative inside. */
    private double skin(int i,double lx,double ly,double lz) {
        var p=points(i);
        var q=body.hunks[i].local;
        int o=i*6;
        double mx=(middle[o]+middle[o+3])*.5,my=(middle[o+1]+middle[o+4])*.5,mz=(middle[o+2]+middle[o+5])*.5,deep=-1e18,out=1e18;
        for(int f=0;f<q.length;f+=4) for(int s=0;s<2;s++) {
            int a=q[f]*3,b=q[f+1+s]*3,c=q[f+2+s]*3;
            double ax=p[a],ay=p[a+1],az=p[a+2],ux=p[b]-ax,uy=p[b+1]-ay,uz=p[b+2]-az,vx=p[c]-ax,vy=p[c+1]-ay,vz=p[c+2]-az;
            double nx=uy*vz-uz*vy,ny=uz*vx-ux*vz,nz=ux*vy-uy*vx,l=Math.sqrt(nx*nx+ny*ny+nz*nz);
            if(l<1e-9) continue;
            if((ax-mx)*nx+(ay-my)*ny+(az-mz)*nz<0) l=-l;
            double wx=lx-ax,wy=ly-ay,wz=lz-az,h=(wx*nx+wy*ny+wz*nz)/l;
            deep=Math.max(deep,h);
            // Closest point of the triangle.
            double uu=ux*ux+uy*uy+uz*uz,uv=ux*vx+uy*vy+uz*vz,vv=vx*vx+vy*vy+vz*vz,wu=wx*ux+wy*uy+wz*uz,wv=wx*vx+wy*vy+wz*vz,det=uu*vv-uv*uv;
            double g=(wu*vv-wv*uv)/det,k=(wv*uu-wu*uv)/det;
            if(g<0 || k<0 || g+k>1) {
                double e1=uu<1e-12?0:Math.clamp(wu/uu,0,1),d1=sq(wx-ux*e1)+sq(wy-uy*e1)+sq(wz-uz*e1);
                double e2=vv<1e-12?0:Math.clamp(wv/vv,0,1),d2=sq(wx-vx*e2)+sq(wy-vy*e2)+sq(wz-vz*e2);
                double ex=vx-ux,ey=vy-uy,ez=vz-uz,ee=ex*ex+ey*ey+ez*ez,e3=ee<1e-12?0:Math.clamp(((wx-ux)*ex+(wy-uy)*ey+(wz-uz)*ez)/ee,0,1),d3=sq(wx-ux-ex*e3)+sq(wy-uy-ey*e3)+sq(wz-uz-ez*e3);
                g=k=0;
                double d=Math.min(d1,Math.min(d2,d3));
                out=Math.min(out,d);
            } else out=Math.min(out,h*h);
        }
        return deep<=0?deep:Math.sqrt(out);
    }
    private double gap(int i,double lx,double ly,double lz) {
        int o=i*6;
        double ax=middle[o],ay=middle[o+1],az=middle[o+2],bx=middle[o+3]-ax,by=middle[o+4]-ay,bz=middle[o+5]-az,l=bx*bx+by*by+bz*bz;
        double k=l<1e-9?0:Math.clamp(((lx-ax)*bx+(ly-ay)*by+(lz-az)*bz)/l,0,1);
        return Math.sqrt(sq(ax+bx*k-lx)+sq(ay+by*k-ly)+sq(az+bz*k-lz))-reach[i];
    }
    /** Rough distance from a point to one piece. */
    public double distance(int piece,double px,double py,double pz) { return Math.max(0,gap(piece,px-x,py-y,pz-z)); }
    /** Both ends of the axis of a piece in the world. */
    public double[] ends(int i) {
        int o=i*6;
        return new double[]{x+middle[o],y+middle[o+1],z+middle[o+2],x+middle[o+3],y+middle[o+4],z+middle[o+5]};
    }
    /** Middle of a piece in the world. */
    public double[] middle(int i) {
        int o=i*6;
        return new double[]{x+(middle[o]+middle[o+3])*.5,y+(middle[o+1]+middle[o+4])*.5,z+(middle[o+2]+middle[o+5])*.5};
    }
    public float reach(int i) { return reach[i]; }
    /** Corners of a piece around the entity. Read only. */
    public float[] corners(int i) { return points(i); }

    // ------------------------------------------------------------ riding
    /** Matrix of one end of a piece: the mix of its two bones. */
    private void end(int v,float[] out) {
        int a=body.first[v]*12,b=body.second[v]*12;
        float w=body.weight[v];
        for(int k=0;k<12;k++) out[k]=frame[a+k]*w+frame[b+k]*(1-w);
    }
    private static void apply(float[] m,double px,double py,double pz,double[] out) {
        for(int k=0;k<3;k++) out[k]=m[k*4]*px+m[k*4+1]*py+m[k*4+2]*pz+m[k*4+3];
    }
    private static void unapply(float[] m,double px,double py,double pz,double[] out) {
        double x=px-m[3],y=py-m[7],z=pz-m[11];
        double a=m[0],b=m[1],c=m[2],d=m[4],e=m[5],f=m[6],g=m[8],h=m[9],i=m[10];
        double A=e*i-f*h,B=f*g-d*i,C=d*h-e*g,det=a*A+b*B+c*C;
        if(Math.abs(det)<1e-9) det=1e-9;
        out[0]=(A*x+(c*h-b*i)*y+(b*f-c*e)*z)/det;
        out[1]=(B*x+(a*i-c*g)*y+(c*d-a*f)*z)/det;
        out[2]=(C*x+(b*g-a*h)*y+(a*e-b*d)*z)/det;
    }
    /** Where a point that rides on a piece ends up when this pose becomes the next one. out: x,y,z and the turn in degrees. */
    public double[] carry(Shape next,int piece,double px,double py,double pz) {
        var h=body.hunks[piece];
        int o=piece*6;
        double lx=px-x,ly=py-y,lz=pz-z;
        double bx=middle[o+3]-middle[o],by=middle[o+4]-middle[o+1],bz=middle[o+5]-middle[o+2],l=bx*bx+by*by+bz*bz;
        double k=l<1e-9?0:Math.clamp(((lx-middle[o])*bx+(ly-middle[o+1])*by+(lz-middle[o+2])*bz)/l,0,1);
        var m=new float[12];
        var n=new float[12];
        var q=new double[3];
        var out=new double[4];
        double heading=0;
        for(int e=0;e<2;e++) {
            double share=e==0?1-k:k;
            if(share<=0) continue;
            int v=e==0?h.from():h.to();
            end(v,m);
            next.end(v,n);
            unapply(m,lx,ly,lz,q);
            apply(n,q[0],q[1],q[2],q);
            for(int c=0;c<3;c++) out[c]+=q[c]*share;
            // Heading of whichever axis lies flatter.
            int axis=Math.abs(m[4])<Math.abs(m[6])?0:2;
            double a0=Math.atan2(m[8+axis],m[axis]),a1=Math.atan2(n[8+axis],n[axis]),d=Math.toDegrees(a1-a0);
            heading+=share*(d>180?d-360:d<-180?d+360:d);
        }
        out[0]+=next.x; out[1]+=next.y; out[2]+=next.z;
        out[3]=heading;
        return out;
    }
}
