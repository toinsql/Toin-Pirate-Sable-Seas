package com.toin.piratesableseas.navigation;

import com.mojang.blaze3d.vertex.*;
import net.minecraft.client.renderer.texture.OverlayTexture;

/** Light canvas run out on booms beyond both ends of a yard when the wind comes from behind. Drawn in the frame of the spar. */
final class StudSail {
    private static final int N=6;
    private static final float[] X=new float[(N+1)*(N+1)],Y=new float[X.length],Z=new float[X.length];
    private static final byte[] PLAIN=new byte[0];
    private StudSail() {}
    static void draw(RigRenderer renderer,RigEntity r,double now,double pressure,PoseStack pose,net.minecraft.client.renderer.MultiBufferSource source,int light) {
        double open=r.studOpen/(double)RigEntity.STUD_TIME,run=r.stud*open,drop=r.height*r.opening/60.;
        double full=Math.clamp(pressure/7,-.2,1)*.17*Math.min(r.stud,drop)*open;
        // Spars first: a buffer source closes one material when it opens the next.
        var wood=source.getBuffer(RigRenderer.FABRIC);
        for(int side=-1;side<=1;side+=2) {
            double in=side*(r.width*.5+.12),out=in+side*(run+.05);
            // The boom rides on iron rings along the yard.
            renderer.segment(pose,wood,light,in-side*1.6,.16,.05,out+side*.2,.16,.05,.11,0x9a6a3c);
            RigRenderer.box(wood,pose.last(),light,in-side*.25,.08,.03,.09,.36,.26,0x453833);
            if(open>=.05) renderer.segment(pose,wood,light,in,-drop-.1,.40,out+side*.2,-drop-.1,.44,.08,0x9a6a3c);
        }
        if(open<.05) return;
        var cloth=source.getBuffer(CanvasTexture.get(r,PLAIN));
        for(int side=-1;side<=1;side+=2) {
            double in=side*(r.width*.5+.12),out=in+side*(run+.05);
            for(int j=0;j<=N;j++) for(int i=0;i<=N;i++) {
                double u=i/(double)N,v=j/(double)N;
                int k=j*(N+1)+i;
                double belly=full*Math.sin(Math.PI*u)*Math.sin(Math.PI*(.05+.88*v))+.02*open*Math.sin(now*8+u*7+v*5+side);
                X[k]=(float)(in+(out-in)*u); Y[k]=(float)(-.05-drop*v); Z[k]=(float)(.41+belly);
            }
            for(int j=0;j<N;j++) for(int i=0;i<N;i++) {
                int a=j*(N+1)+i,b=a+N+1,c=b+1,d=a+1;
                quad(cloth,pose.last(),light,1,side>0?new int[]{a,b,c,d}:new int[]{d,c,b,a});
                quad(cloth,pose.last(),light,-1,side>0?new int[]{d,c,b,a}:new int[]{a,b,c,d});
            }
        }
    }
    private static void quad(VertexConsumer vc,PoseStack.Pose pose,int light,int way,int[] corners) {
        for(int k:corners) {
            int shade=way>0?236:214;
            vc.addVertex(pose,X[k],Y[k],Z[k]).setColor(shade,shade,shade,254).setUv(k%(N+1)/(float)N,k/(N+1)/(float)N)
                    .setOverlay(OverlayTexture.NO_OVERLAY).setLight(light).setNormal(pose,0,.1f*way,way);
        }
    }
}
