package com.toin.piratesableseas.giants.body;

import java.util.Arrays;
import org.joml.*;
import org.joml.Math;

/**
 * Where an animation puts the bones. Turns are in degrees around the joint, on top of the pose the body was
 * sculpted in; a bone can also be placed outright. The result maps sculpture space to blocks around the entity.
 */
public final class Rig {
    public final Body body;
    public final int count;
    private final float[] turn,move,size;
    private final boolean[] placed;
    /** Frame of each joint around the entity, valid after {@link #bake}. */
    public final Matrix4f[] joint;
    private final Matrix4f root=new Matrix4f(),skin=new Matrix4f();
    private final Quaternionf spin=new Quaternionf();

    public Rig(Body body) {
        this.body=body;
        count=body.bones.length;
        turn=new float[count*3];
        move=new float[count*3];
        size=new float[count];
        placed=new boolean[count];
        joint=new Matrix4f[count];
        for(int i=0;i<count;i++) joint[i]=new Matrix4f();
        reset();
    }
    public void reset() {
        Arrays.fill(turn,0);
        Arrays.fill(move,0);
        Arrays.fill(size,1);
        Arrays.fill(placed,false);
        root.identity();
    }
    /** Heading like the game's: yaw 0 looks to +Z and grows to the right. Pitch above zero looks down. */
    public Rig root(float yaw,float pitch,float roll) { return root(0,0,0,yaw,pitch,roll); }
    public Rig root(float x,float y,float z,float yaw,float pitch,float roll) {
        root.translation(x,y,z).rotateYXZ(rad(-yaw),rad(pitch),rad(roll));
        return this;
    }
    public Matrix4f root() { return root; }
    public Rig turn(int bone,float x,float y,float z) {
        turn[bone*3]+=x; turn[bone*3+1]+=y; turn[bone*3+2]+=z;
        return this;
    }
    public Rig turn(String bone,float x,float y,float z) { return turn(body.bone(bone),x,y,z); }
    public Rig move(int bone,float x,float y,float z) {
        move[bone*3]+=x; move[bone*3+1]+=y; move[bone*3+2]+=z;
        return this;
    }
    public Rig size(int bone,float s) { size[bone]*=s; return this; }
    /** The joint goes exactly here, with these axes. Children keep hanging from it. */
    public Matrix4f place(int bone) { placed[bone]=true; return joint[bone]; }

    /** Frame of one joint while the animation is still being made. Its parents must be final. */
    public Matrix4f settle(int b) {
        var m=joint[b];
        if(placed[b]) return m;
        int p=body.parent[b];
        float x=body.pivot[b*3],y=body.pivot[b*3+1],z=body.pivot[b*3+2];
        if(p<0) m.set(root);
        else {
            m.set(joint[p]);
            x-=body.pivot[p*3]; y-=body.pivot[p*3+1]; z-=body.pivot[p*3+2];
        }
        m.translate(x+move[b*3],y+move[b*3+1],z+move[b*3+2]);
        if(turn[b*3]!=0 || turn[b*3+1]!=0 || turn[b*3+2]!=0)
            m.rotate(spin.rotationYXZ(rad(turn[b*3+1]),rad(turn[b*3]),rad(turn[b*3+2])));
        if(size[b]!=1) m.scale(size[b]);
        return m;
    }
    /** Settles a bone after everything it hangs from. */
    public Matrix4f settleAll(int b) { if(body.parent[b]>=0) settleAll(body.parent[b]); return settle(b); }
    /** Twelve numbers per bone, rows of a 3x4 matrix. */
    public float[] bake(float[] out) {
        if(out==null) out=new float[count*12];
        for(int b=0;b<count;b++) {
            skin.set(settle(b)).translate(-body.pivot[b*3],-body.pivot[b*3+1],-body.pivot[b*3+2]);
            int o=b*12;
            out[o]=skin.m00(); out[o+1]=skin.m10(); out[o+2]=skin.m20(); out[o+3]=skin.m30();
            out[o+4]=skin.m01(); out[o+5]=skin.m11(); out[o+6]=skin.m21(); out[o+7]=skin.m31();
            out[o+8]=skin.m02(); out[o+9]=skin.m12(); out[o+10]=skin.m22(); out[o+11]=skin.m32();
        }
        return out;
    }

    /**
     * Lays bones along a line of joints, first bone at the first point, each one looking back up the line.
     * Points are x,y,z around the entity.
     */
    public void string(int[] bones,float[] points,float roll) {
        var ahead=new Vector3f();
        var up=new Vector3f(0,1,0);
        var side=new Vector3f();
        for(int i=0;i<bones.length;i++) {
            int a=Math.max(0,i-1)*3,c=Math.min(points.length/3-1,i+1)*3;
            ahead.set(points[a]-points[c],points[a+1]-points[c+1],points[a+2]-points[c+2]);
            if(ahead.lengthSquared()<1e-8f) ahead.set(0,0,1);
            ahead.normalize();
            // The up of the previous bone carries on, so that a loop doesn't twist the body.
            up.fma(-up.dot(ahead),ahead);
            up.fma(.12f,new Vector3f(0,1,0).fma(-ahead.y,ahead));
            if(up.lengthSquared()<1e-6f) up.set(ahead.y,-ahead.x,0);
            up.normalize();
            up.cross(ahead,side).normalize();
            place(bones[i]).set(side.x,side.y,side.z,0,up.x,up.y,up.z,0,ahead.x,ahead.y,ahead.z,0,points[i*3],points[i*3+1],points[i*3+2],1);
            if(roll!=0) joint[bones[i]].rotateZ(rad(roll));
        }
    }

    /** Aims the +Z axis of a limb of two bones so that its end reaches the goal (given around the entity). bend: where the knee goes. */
    public static float rad(float degrees) { return degrees*(float)(java.lang.Math.PI/180); }
    public static float clamp(float v,float lo,float hi) { return v<lo?lo:v>hi?hi:v; }
    public static float smooth(float t) { t=clamp(t,0,1); return t*t*(3-2*t); }
    public static float smooth(float a,float b,float t) { return smooth((t-a)/(b-a)); }
    /** 0 before a, up to 1 at b, stays, and back to 0 between c and d. */
    public static float hill(float t,float a,float b,float c,float d) { return smooth(a,b,t)*(1-smooth(c,d,t)); }
    public static float sin(double t) { return (float)java.lang.Math.sin(t); }
    public static float lerp(float a,float b,float t) { return a+(b-a)*t; }
    public static float wrap(float d) { d%=360; return d>180?d-360:d<-180?d+360:d; }
}
