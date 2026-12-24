package com.toin.piratesableseas.giants.anim;

import com.toin.piratesableseas.giants.body.*;

/** Tartaruga-Ilha. Rows with the front, steers with the back, and swings its palms. */
public final class TurtleAnim extends Anim {
    public static final int SWIM=0,CALL=1,SHAKE=2,CHOMP=3,DIVE=4,TUCK=5,DEATH=9;
    private final int neck=body.bone("neck"),neck2=body.bone("neck2"),head=body.bone("head"),jaw=body.bone("jaw"),tail=body.bone("tail");
    private final int[] arm={body.bone("arm_l"),body.bone("arm_r")},arm2={body.bone("arm2_l"),body.bone("arm2_r")},leg={body.bone("leg_l"),body.bone("leg_r")},leg2={body.bone("leg2_l"),body.bone("leg2_r")};
    private final int[] palm=bones("palm",0,2),top=bones("top",0,2);
    public TurtleAnim() { super("tartaruga"); }
    @Override public void pose(Rig r,Motion m) {
        float alive=1-m.dead,s=m.stroke,call=m.in(CALL,24),shake=m.in(SHAKE,8),chomp=m.in(CHOMP,8),c=m.time(CHOMP),tuck=m.in(TUCK,14),dive=m.in(DIVE,20);
        float quake=shake*sin(m.age*1.3)*Rig.hill(m.time(SHAKE),0,10,46,60);
        r.root(m.yaw+quake*3,m.pitch*.5f,m.roll+quake*7);
        float power=(.45f+Math.min(1,m.speed*3))*alive*(1-tuck);
        for(int q=0;q<2;q++) {
            float side=q==0?1:-1,row=sin(s),late=sin(s-.8);
            r.turn(arm[q],10*cos(s)*power,side*(18*sin(s+1.2)*power+8*m.bend*side-30*tuck),side*(26*row*power-9*m.dead));
            r.turn(arm2[q],14*cos(s-.6)*power,side*(10*late*power-34*tuck),side*(24*late*power));
            r.turn(leg[q],6*cos(s*.5+q*3)*alive,side*(8*sin(s*.5+q*2.6)*alive-26*tuck),side*14*sin(s*.5+q*2.6)*alive);
            r.turn(leg2[q],0,side*(8*sin(s*.5-1+q*2.6)*alive-20*tuck),side*12*sin(s*.5-1+q*2.6)*alive);
        }
        float look=sin(m.age*.013)*14*alive;
        r.move(neck,0,0,-6*tuck-3*chomp*Rig.hill(c,0,8,10,14));
        r.move(neck2,0,0,-4*tuck);
        r.turn(neck,-13*call+4*sin(m.age*.031)*alive+10*dive+7*m.dead-10*chomp*Rig.hill(c,0,9,11,16),look*.4f-m.bend*7,0);
        r.turn(neck2,-15*call+3*sin(m.age*.031-1)*alive+4*m.dead+12*chomp*Rig.hill(c,9,14,20,30),look*.4f-m.bend*6,0);
        r.turn(head,16*call+3*sin(m.age*.031-2)*alive-9*m.dead,look*.3f,sin(m.age*.017)*5*alive);
        r.turn(jaw,3+2*sin(m.age*.05)*alive+20*call*Rig.hill(m.time(CALL),18,30,110,130)+chomp*(34*Rig.hill(c,3,10,13,15))+9*m.dead,0,0);
        r.turn(tail,0,10*sin(s*.5)*alive,0);
        // The trees feel every stroke a moment later.
        for(int i=0;i<3;i++) {
            float w=sin(m.age*.06+i*2.1)*2.4f+quake*9;
            r.turn(palm[i],2*sin(s-1.5)*power+w*.4f,0,w-m.bend*4);
            r.turn(top[i],3*sin(s-2)*power,0,w*1.3f);
        }
    }
}
