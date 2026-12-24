package com.toin.piratesableseas.crew;

import static org.junit.jupiter.api.Assertions.*;
import org.junit.jupiter.api.Test;

class ShantyTest {
    @Test void tuneAndBassEndTogether() {
        assertEquals(Shanty.LENGTH,Shanty.size());
        assertEquals(32*Shanty.BAR,Shanty.LENGTH);
    }
    @Test void everyNoteFitsANoteBlock() {
        int sung=0,played=0;
        for(int q=0;q<Shanty.LENGTH*2;q++) {
            float t=Shanty.tune(q),b=Shanty.bass(q);
            if(t>0) { sung++; assertTrue(t>=.5f && t<=2.001f,"note "+q+" is "+t); }
            if(b>0) { played++; assertTrue(b>=.5f && b<=2.001f,"bass "+q+" is "+b); }
        }
        assertTrue(sung>200 && played>100,sung+" notes, "+played+" in the bass");
    }
    @Test void aBarHasOneStrongAndOneWeakBeat() {
        int strong=0,weak=0;
        for(int q=0;q<Shanty.BAR;q++) { if(Shanty.beat(q)==2) strong++; if(Shanty.beat(q)==1) weak++; }
        assertEquals(1,strong);
        assertEquals(1,weak);
    }
}
