package com.toin.piratesableseas.giants;

import static org.junit.jupiter.api.Assertions.*;

import com.toin.piratesableseas.giants.body.*;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;

/** What is drawn is what is solid: checked for every body that ships with the mod, in the pose it was sculpted in. */
class GiantBodyTest {
    private static Shape rest(String name,long flensed,long gone) {
        var body=Body.of(name);
        return new Shape(body,new Rig(body).bake(null),1000,60,-2000,flensed,gone);
    }
    @ParameterizedTest
    @ValueSource(strings={"boiuna","tamarutaca","krakhul","bernardo","breu","raijura","candeeiro","sorvedouro","cipactra","carranca","comelua","baleia","tartaruga","arraia","tubarao","peixelua","baiacu","medusa","nautilo","cavalo","barriga","fantasma","sombra","jangada"})
    void everyVisibleFaceIsSolidAndHittable(String name) {
        var s=rest(name,0,0);
        int faces=0,floors=0,missedFloor=0,missedHit=0;
        for(var h:s.body.hunks) {
            if(h.bone() || h.air()) continue;
            var p=s.corners(h.index);
            for(int f=0;f<h.quads.length;f+=4) {
                double cx=0,cy=0,cz=0;
                for(int k=0;k<4;k++) { int v=h.local[f+k]*3; cx+=p[v]*.25; cy+=p[v+1]*.25; cz+=p[v+2]*.25; }
                double ax=p[h.local[f+2]*3]-p[h.local[f]*3],ay=p[h.local[f+2]*3+1]-p[h.local[f]*3+1],az=p[h.local[f+2]*3+2]-p[h.local[f]*3+2];
                double bx=p[h.local[f+3]*3]-p[h.local[f+1]*3],by=p[h.local[f+3]*3+1]-p[h.local[f+1]*3+1],bz=p[h.local[f+3]*3+2]-p[h.local[f+1]*3+2];
                double nx=ay*bz-az*by,ny=az*bx-ax*bz,nz=ax*by-ay*bx,l=Math.sqrt(nx*nx+ny*ny+nz*nz);
                if(l<.02) continue;
                nx/=l; ny/=l; nz/=l;
                faces++;
                double x=s.x+cx,y=s.y+cy,z=s.z+cz;
                // An arrow that comes straight at the face meets something no further than the face itself.
                var hit=s.ray(x+nx*2,y+ny*2,z+nz*2,x-nx*.5,y-ny*.5,z-nz*.5);
                if(hit==null) missedHit++;
                if(ny<.5) continue;
                // Whiskers thinner than a foot are left out.
                if(l*.5/Math.max(Math.hypot(ax,az),Math.hypot(bx,bz))<.4) continue;
                floors++;
                // Feet over a face that looks up find a floor at its height or above it.
                double top=s.top(x-.3,z-.3,x+.3,z+.3,y-.7,y+60,null);
                if(top<y-.7) missedFloor++;
            }
        }
        assertTrue(faces>40,name+" has only "+faces+" faces");
        assertTrue(missedHit<=faces*.01,name+": "+missedHit+" of "+faces+" faces can't be hit");
        assertTrue(missedFloor<=floors*.01,name+": "+missedFloor+" of "+floors+" faces can't be stood on");
    }
    @ParameterizedTest
    @ValueSource(strings={"boiuna","tamarutaca","krakhul","bernardo","breu","raijura","candeeiro","sorvedouro","cipactra","carranca","comelua","baleia","tartaruga","arraia","tubarao","peixelua","baiacu","cavalo"})
    void carvingLeavesBonesAndThenNothing(String name) {
        var body=Body.of(name);
        long all=body.cuts>=64?-1L:(1L<<body.cuts)-1;
        int bones=0,meat=0;
        for(var h:body.hunks) { if(h.bone()) bones++; else if(h.cut>=0) meat++; }
        assertTrue(meat>5 && bones>3,name+" meat "+meat+" bones "+bones);
        var bare=rest(name,all,0);
        int shown=0;
        for(var h:body.hunks) if(bare.reach(h.index)>0) { shown++; assertTrue(h.bone() || h.cut<0); }
        assertTrue(shown>=bones);
        var none=rest(name,all,all);
        for(var h:body.hunks) if(h.cut>=0) assertEquals(0,none.reach(h.index));
    }
    /** A blow at the middle of a piece lands on it, or on another one that covers that very spot. */
    @ParameterizedTest
    @ValueSource(strings={"boiuna","krakhul","bernardo","cipactra","baleia","fantasma"})
    void theNearestPieceIsTheOneThere(String name) {
        var s=rest(name,0,0);
        var gap=new double[1];
        for(var h:s.body.hunks) {
            if(h.bone() || h.air()) continue;
            var m=s.middle(h.index);
            assertTrue(s.nearest(m[0],m[1],m[2],gap)>=0);
            assertTrue(gap[0]<.35,name+" "+h.part+" is "+gap[0]+" from its own middle");
        }
        var far=s.nearest(s.x,s.maxY+40,s.z,gap);
        assertTrue(far>=0 && gap[0]>39 && gap[0]<140);
    }
    @org.junit.jupiter.api.Test
    void ridersComeAlongWithAPieceThatTurnsAndMoves() {
        var body=Body.of("tartaruga");
        var a=new Rig(body);
        a.root(0,0,0);
        var b=new Rig(body);
        b.root(90,0,0);
        var from=new Shape(body,a.bake(null),0,0,0,0,0);
        var to=new Shape(body,b.bake(null),10,2,-3,0,0);
        var at=new double[]{0,0};
        var piece=new int[]{-1};
        double top=from.top(-.3,-.3,.3,.3,-50,50,piece);
        assertTrue(piece[0]>=0);
        // Two blocks to one side of the middle; a quarter turn to the right takes that side somewhere else.
        var q=from.carry(to,piece[0],2,top,0);
        assertEquals(10,q[0],.05);
        assertEquals(top+2,q[1],.05);
        assertEquals(-1,q[2],.05);
        assertEquals(90,Math.abs(q[3]),.5);
    }
}
