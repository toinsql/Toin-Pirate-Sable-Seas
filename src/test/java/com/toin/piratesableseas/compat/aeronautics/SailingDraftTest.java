package com.toin.piratesableseas.compat.aeronautics;

import static com.toin.piratesableseas.compat.aeronautics.SableSubLevelHandler.sailingDraft;
import static org.junit.jupiter.api.Assertions.*;
import org.junit.jupiter.api.Test;

class SailingDraftTest {
    @Test void raisingTheYardCannotPitchTheBowDown() {
        var center=new org.joml.Vector3d(51,65,-200);
        for(int height:new int[]{-5,0,5,20,64}) {
            var point=new org.joml.Vector3d(53,65+height,-204);
            var impulse=new org.joml.Vector3d(3,0,-12);
            var torque=SableSubLevelHandler.sailTorque(point,center,impulse);
            assertEquals(0,torque.x,1e-10);
            assertEquals(0,torque.z,1e-10);
            assertEquals(12,torque.y,1e-10);
        }
    }

    @Test void weightAndVolumeIncreaseImmersionWithoutDrowningFlatRafts() {
        assertTrue(sailingDraft(200,12,250)>sailingDraft(200,12,100));
        assertTrue(sailingDraft(200,12,250)>sailingDraft(200,6,250));
        assertEquals(.7,sailingDraft(600,1,900),1e-6);
        assertTrue(sailingDraft(242,19,316)>3);
        assertEquals(.6,sailingDraft(1,1,1));
    }
}
