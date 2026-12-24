package com.toin.piratesableseas.giants.anim;

import com.toin.piratesableseas.giants.body.*;

/** Breu. It hardly moves, which is the worst part. */
public final class MonkAnim extends Anim {
    public static final int LURK=0,RISE=1,ASK=2,POUR=3,SLAP=4,STARE=5,CLAP=6,BOW=7,SCOOP=8,DEATH=9;
    public static final int SLAP_HIT=30,POUR_HIT=46,CLAP_HIT=32;
    private final int chest=body.bone("chest"),neck=body.bone("neck"),head=body.bone("head"),ladle=body.bone("ladle");
    private final int[] arm={body.bone("arm_l"),body.bone("arm_r")},fore={body.bone("fore_l"),body.bone("fore_r")},hand={body.bone("hand_l"),body.bone("hand_r")},thumb={body.bone("thumb_l"),body.bone("thumb_r")},eye={body.bone("eye_l"),body.bone("eye_r")};
    private final int[][] fin=new int[2][8];
    private final int[] bead=bones("bead",0,6);
    public MonkAnim() {
        super("breu");
        for(int q=0;q<2;q++) for(int f=0;f<4;f++) { fin[q][f*2]=body.bone("fin"+f+(q==0?"_l":"_r")); fin[q][f*2+1]=body.bone("fin"+f+"b"+(q==0?"_l":"_r")); }
    }
    @Override public void pose(Rig r,Motion m) {
        float alive=1-m.dead,ask=m.in(ASK,26),pour=m.in(POUR,14),p=m.time(POUR),slap=m.in(SLAP,10),s=m.time(SLAP),stare=m.in(STARE,24),clap=m.in(CLAP,12),c=m.time(CLAP),bow=m.in(BOW,40),scoop=m.in(SCOOP,16);
        r.root(m.yaw,m.pitch*.3f,m.roll);
        float breath=sin(m.age*.028);
        // Which hand slaps comes from where the prey is
        float wx=m.aim.x,wz=m.aim.z,to=Rig.clamp(Rig.wrap((float)Math.toDegrees(Math.atan2(-wx,wz))-m.yaw),-60,60),far=(float)Math.sqrt(wx*wx+wz*wz);
        float lean=Rig.clamp((far-14)*1.2f,0,34);
        float hit=slap*Rig.hill(s,22,SLAP_HIT,40,60),lift=slap*Rig.hill(s,0,18,24,28);
        r.turn(chest,3+2*breath*alive+26*hit*lean/34+(-9*lift)+14*pour*Rig.hill(p,30,POUR_HIT,70,90)+10*ask+20*clap*Rig.hill(c,20,CLAP_HIT,44,60)+38*bow+12*scoop*sin(m.age*.09)-8*stare,to*.35f*(hit+lift)+10*sin(m.age*.011)*alive*(1-ask)*(1-stare),2*sin(m.age*.017)*alive);
        r.turn(neck,8*ask-6*stare+16*bow+4*breath*alive,to*.3f,0);
        r.turn(head,Rig.clamp((float)Math.toDegrees(Math.atan2(34-m.aim.y,far)),-10,44)*(1-bow)*alive*.6f+14*bow+30*m.dead,to*.4f,ask*12+3*sin(m.age*.021)*alive);
        for(int q=0;q<2;q++) {
            float side=q==0?1:-1,idle=sin(m.age*.023+q*2)*4*alive;
            boolean right=q==1;
            float ax=-14+idle,ay=0,az=side*(-6),fx=-24,fz=0,hx=0,curl=16+6*sin(m.age*.03+q);
            // Hangs at its side, half shut
            if(!right) {
                ax+=ask*-46; fx+=ask*-34; hx+=ask*-66; curl-=ask*22;
                ax+=lift*-122+hit*(-52+lean*.3f); fx+=lift*10+hit*14; hx+=hit*-18-lift*30; curl-=(lift+hit)*18; az+=side*(lift*14-hit*8);
            } else {
                float raise=pour*Rig.hill(p,4,30,74,96),tip=pour*Rig.hill(p,34,POUR_HIT,74,92);
                ax+=raise*-88; fx+=raise*-30+scoop*(-30+24*sin(m.age*.18)); hx+=raise*30+tip*8; ax+=scoop*(-24+20*sin(m.age*.18+1));
                r.turn(ladle,raise*34,0,-150*tip);
            }
            if(clap>0) { float o=clap*Rig.hill(c,0,20,26,CLAP_HIT),sh=clap*Rig.hill(c,26,CLAP_HIT,44,62); ax+=o*-88+sh*-88; az+=side*(o*52-sh*26); fx+=o*4+sh*2; curl-=20*(o+sh); hx+=(o+sh)*-10; }
            ax+=bow*-30; fx+=bow*-60;
            r.turn(arm[q],ax*alive,ay,az+side*4*breath);
            r.turn(fore[q],fx*alive,0,-side*(ask+bow)*14);
            r.turn(hand[q],hx,0,0);
            for(int f=0;f<4;f++) { r.turn(fin[q][f*2],curl+(right?30:0),0,(f-1.5f)*side*(5-curl*.1f)); r.turn(fin[q][f*2+1],curl*1.3f+(right?34:0),0,0); }
            r.turn(thumb[q],right?-14:curl*.4f,0,-side*(right?22:curl*.6f));
            r.size(eye[q],(sin(m.age*.019)>.992f?.25f:1)*(1+.35f*stare+.08f*sin(m.age*.3)*stare)*(1-m.dead*.98f));
        }
        for(int i=0;i<7;i++) r.turn(bead[i],6*sin(m.age*.05-i*.5)*alive,0,0);
    }
}
