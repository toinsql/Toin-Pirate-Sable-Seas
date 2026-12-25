package com.toin.piratesableseas.navigation;

import com.mojang.blaze3d.vertex.*;
import net.minecraft.client.renderer.texture.OverlayTexture;

/**
 * Writes spars, ropes and canvas straight into a vertex buffer. Each corner goes through the pose once instead of once per
 * face, and what the eye cannot see is left out. For the thread that draws only.
 */
final class RigBrush {
    private static final int[] CORNERS={0,2,3,1,4,5,7,6,0,4,6,2,1,3,7,5,0,1,5,4,2,6,7,3};
    private static final float[] X=new float[625],Y=new float[625],Z=new float[625],NX=new float[625],NY=new float[625],NZ=new float[625];
    private static final int[] SHADE=new int[625];
    // The ring around a rope at its last point and at this one.
    private static final float[] ring=new float[12],before=new float[12];
    private RigBrush() {}

    /** A box around (x,y,z) with three half edges, all in the frame of the pose. */
    static void box(VertexConsumer vc,PoseStack.Pose pose,int light,double x,double y,double z,
                    double ax,double ay,double az,double bx,double by,double bz,double ex,double ey,double ez,int rgb) {
        var m=pose.pose();
        float a00=m.m00(),a01=m.m01(),a02=m.m02(),a10=m.m10(),a11=m.m11(),a12=m.m12(),a20=m.m20(),a21=m.m21(),a22=m.m22();
        float cx=(float)(a00*x+a10*y+a20*z)+m.m30(),cy=(float)(a01*x+a11*y+a21*z)+m.m31(),cz=(float)(a02*x+a12*y+a22*z)+m.m32();
        float ux=(float)(a00*ax+a10*ay+a20*az),uy=(float)(a01*ax+a11*ay+a21*az),uz=(float)(a02*ax+a12*ay+a22*az);
        float vx=(float)(a00*bx+a10*by+a20*bz),vy=(float)(a01*bx+a11*by+a21*bz),vz=(float)(a02*bx+a12*by+a22*bz);
        float wx=(float)(a00*ex+a10*ey+a20*ez),wy=(float)(a01*ex+a11*ey+a21*ez),wz=(float)(a02*ex+a12*ey+a22*ez);
        for(int b=0;b<8;b++) {
            int i=(b&1)*2-1,j=(b&2)-1,k=(b>>2)*2-1;
            X[b]=cx+i*ux+j*vx+k*wx; Y[b]=cy+i*uy+j*vy+k*wy; Z[b]=cz+i*uz+j*vz+k*wz;
        }
        // Poses only turn and scale evenly, so the edges are the normals too.
        float u=inverse(ux,uy,uz),v=inverse(vx,vy,vz),w=inverse(wx,wy,wz);
        int color=0xff000000|rgb;
        side(vc,0,color,light,-wx*w,-wy*w,-wz*w); side(vc,4,color,light,wx*w,wy*w,wz*w);
        side(vc,8,color,light,-ux*u,-uy*u,-uz*u); side(vc,12,color,light,ux*u,uy*u,uz*u);
        side(vc,16,color,light,-vx*v,-vy*v,-vz*v); side(vc,20,color,light,vx*v,vy*v,vz*v);
    }
    private static void side(VertexConsumer vc,int first,int color,int light,float nx,float ny,float nz) {
        for(int i=0;i<4;i++) {
            int b=CORNERS[first+i];
            vc.addVertex(X[b],Y[b],Z[b],color,(i>>1)&1,(i^(i>>1))&1,OverlayTexture.NO_OVERLAY,light,nx,ny,nz);
        }
    }
    private static float inverse(float x,float y,float z) {
        float d=x*x+y*y+z*z;
        return d<1e-20f?0:(float)(1/Math.sqrt(d));
    }

    static void stick(VertexConsumer vc,PoseStack.Pose pose,int light,double x,double y,double z,double bx,double by,double bz,double thick,int rgb) {
        double dx=bx-x,dy=by-y,dz=bz-z,length=Math.sqrt(dx*dx+dy*dy+dz*dz);
        if(length<1e-5) return;
        dx/=length; dy/=length; dz/=length;
        double half=thick*.5,along=length*.5+.004,k=1+dy;
        double ax=1,ay=0,az=0,ex=0,ey=0,ez=1;
        if(k>1e-4) {
            k=1/k;
            ax=1-dx*dx*k; ay=-dx; az=ex=-dx*dz*k; ey=-dz; ez=1-dz*dz*k;
        }
        box(vc,pose,light,(x+bx)*.5,(y+by)*.5,(z+bz)*.5,ax*half,ay*half,az*half,dx*along,dy*along,dz*along,ex*half,ey*half,ez*half,rgb);
    }

    /** Distance from the eye to a point of the pose, for levels that are drawn around the camera. */
    static double distance(PoseStack.Pose pose,double x,double y,double z) {
        var m=pose.pose();
        double a=m.m00()*x+m.m10()*y+m.m20()*z+m.m30(),b=m.m01()*x+m.m11()*y+m.m21()*z+m.m31(),c=m.m02()*x+m.m12()*y+m.m22()*z+m.m32();
        return Math.sqrt(a*a+b*b+c*c);
    }

    /**
     * A rope through count+1 points.
     * @param round four sides, or one ribbon that faces the eye
     * @param dark every third length has this color
     */
    static void rope(VertexConsumer vc,PoseStack.Pose pose,int light,double[] x,double[] y,double[] z,int count,int stride,
                     double thick,boolean round,int rgb,int dark) {
        if(count<1) return;
        var m=pose.pose();
        for(int i=0;i<=count;i++) {
            float a=(float)x[i],b=(float)y[i],c=(float)z[i];
            X[i]=m.m00()*a+m.m10()*b+m.m20()*c+m.m30(); Y[i]=m.m01()*a+m.m11()*b+m.m21()*c+m.m31(); Z[i]=m.m02()*a+m.m12()*b+m.m22()*c+m.m32();
        }
        // Rings are laid out from the lower end up, or a hanging rope would twist around itself.
        float way=Y[count]>=Y[0]?1:-1,half=(float)(thick*.5);
        for(int i=0,j=0,n=0;;i=j,n++) {
            j=Math.min(count,i+stride);
            int from=Math.max(0,i-1),to=Math.min(count,i+1);
            float dx=X[to]-X[from],dy=Y[to]-Y[from],dz=Z[to]-Z[from],s=inverse(dx,dy,dz)*way;
            dx*=s; dy*=s; dz*=s;
            System.arraycopy(ring,0,before,0,12);
            if(round) {
                float k=1+dy,ax=1,ay=0,az=0,ex=0,ey=0,ez=1;
                if(k>1e-4f) { k=1/k; ax=1-dx*dx*k; ay=-dx; az=ex=-dx*dz*k; ey=-dz; ez=1-dz*dz*k; }
                ax*=half; ay*=half; az*=half; ex*=half; ey*=half; ez*=half;
                corner(0,X[i]-ax-ex,Y[i]-ay-ey,Z[i]-az-ez); corner(3,X[i]+ax-ex,Y[i]+ay-ey,Z[i]+az-ez);
                corner(6,X[i]+ax+ex,Y[i]+ay+ey,Z[i]+az+ez); corner(9,X[i]-ax+ex,Y[i]-ay+ey,Z[i]-az+ez);
            } else {
                // Across the rope and across the line of sight.
                float ax=dy*Z[i]-dz*Y[i],ay=dz*X[i]-dx*Z[i],az=dx*Y[i]-dy*X[i],k=inverse(ax,ay,az)*half*1.15f;
                corner(0,X[i]-ax*k,Y[i]-ay*k,Z[i]-az*k); corner(3,X[i]+ax*k,Y[i]+ay*k,Z[i]+az*k);
            }
            if(n>0) {
                int color=0xff000000|((n-1)%3==0?dark:rgb);
                if(round) for(int q=0;q<12;q+=3) {
                    int e=(q+3)%12;
                    // Outward from the middle of this side.
                    float nx=ring[q]+ring[e]-2*X[i],ny=ring[q+1]+ring[e+1]-2*Y[i],nz=ring[q+2]+ring[e+2]-2*Z[i],k=inverse(nx,ny,nz);
                    strip(vc,q,e,color,light,nx*k,ny*k,nz*k);
                } else {
                    // Lit like the upper side of a round rope, whatever side it is seen from.
                    float nx=-dx*dy-X[i]*.3f*inverse(X[i],Y[i],Z[i]),ny=1-dy*dy-Y[i]*.3f*inverse(X[i],Y[i],Z[i]),nz=-dz*dy-Z[i]*.3f*inverse(X[i],Y[i],Z[i]),k=inverse(nx,ny,nz);
                    strip(vc,0,3,color,light,nx*k,ny*k,nz*k);
                }
            }
            if(i>=count) return;
        }
    }
    private static void corner(int at,float x,float y,float z) { ring[at]=x; ring[at+1]=y; ring[at+2]=z; }
    private static void strip(VertexConsumer vc,int a,int b,int color,int light,float nx,float ny,float nz) {
        vc.addVertex(before[a],before[a+1],before[a+2],color,0,0,OverlayTexture.NO_OVERLAY,light,nx,ny,nz);
        vc.addVertex(before[b],before[b+1],before[b+2],color,1,0,OverlayTexture.NO_OVERLAY,light,nx,ny,nz);
        vc.addVertex(ring[b],ring[b+1],ring[b+2],color,1,1,OverlayTexture.NO_OVERLAY,light,nx,ny,nz);
        vc.addVertex(ring[a],ring[a+1],ring[a+2],color,0,1,OverlayTexture.NO_OVERLAY,light,nx,ny,nz);
    }

    // ------------------------------------------------------------ canvas

    /** Puts a grid of n by n cells through the pose. The faces below draw it. */
    static void spread(PoseStack.Pose pose,int n,double[] x,double[] y,double[] z,double[] nx,double[] ny,double[] nz,
                       double flip,double down,double out) {
        var m=pose.pose();
        for(int i=(n+1)*(n+1)-1;i>=0;i--) {
            float a=(float)x[i],b=(float)(flip*y[i]+down),c=(float)(z[i]+out);
            X[i]=m.m00()*a+m.m10()*b+m.m20()*c+m.m30(); Y[i]=m.m01()*a+m.m11()*b+m.m21()*c+m.m31(); Z[i]=m.m02()*a+m.m12()*b+m.m22()*c+m.m32();
            a=(float)nx[i]; b=(float)(flip*ny[i]); c=(float)nz[i];
            float p=m.m00()*a+m.m10()*b+m.m20()*c,q=m.m01()*a+m.m11()*b+m.m21()*c,r=m.m02()*a+m.m12()*b+m.m22()*c,k=inverse(p,q,r);
            NX[i]=p*k; NY[i]=q*k; NZ[i]=r*k;
        }
    }
    private static float seen(int a,int b,int c) {
        float ux=X[b]-X[a],uy=Y[b]-Y[a],uz=Z[b]-Z[a],vx=X[c]-X[a],vy=Y[c]-Y[a],vz=Z[c]-Z[a];
        return (uy*vz-uz*vy)*X[a]+(uz*vx-ux*vz)*Y[a]+(ux*vy-uy*vx)*Z[a];
    }

    /** How bright each point is on one side of the cloth. */
    interface Light { int at(int point); }

    /**
     * One side of the spread canvas.
     * @param turned the corners run the other way round
     * @param side 1 for the side that the normals point to, -1 for the other
     * @param mirror u runs from right to left
     * @param all leave nothing out: the eye is not at the origin of the pose
     */
    static void face(VertexConsumer vc,int light,int n,boolean turned,float side,boolean mirror,boolean all,Light shade) {
        int row=n+1;
        for(int i=row*row-1;i>=0;i--) { int s=shade.at(i); SHADE[i]=0xfe000000|s<<16|s<<8|s; }
        float cell=1f/n;
        for(int j=0;j<n;j++) for(int i=0;i<n;i++) {
            int a=j*row+i,b=a+row,c=b+1,d=a+1;
            if(turned) { int swap=a; a=d; d=swap; swap=b; b=c; c=swap; }
            // The card drops what faces away. Better not to send it at all.
            if(!all && seen(a,b,c)>=0 && seen(c,d,a)>=0) continue;
            point(vc,a,light,n,row,cell,side,mirror); point(vc,b,light,n,row,cell,side,mirror);
            point(vc,c,light,n,row,cell,side,mirror); point(vc,d,light,n,row,cell,side,mirror);
        }
    }
    private static void point(VertexConsumer vc,int i,int light,int n,int row,float cell,float side,boolean mirror) {
        int u=i%row,v=i/row;
        vc.addVertex(X[i],Y[i],Z[i],SHADE[i],(mirror?n-u:u)*cell,v*cell,OverlayTexture.NO_OVERLAY,light,NX[i]*side,NY[i]*side,NZ[i]*side);
    }
}
