package com.toin.piratesableseas.hull;

import net.minecraft.core.Direction;
import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;

class HullRepairStateTest {
    @Test void everyPlankTurnsAndEveryNewBlowWidensTheHole() {
        var out=Direction.NORTH;
        var d=new HullDamageData.Damage(7,"ship",out,0,"minecraft:oak_planks");
        for(int i=0;i<200;i++){
            int before=d.rotation(out),inner=d.rotation(out.getOpposite());
            var fixed=d.repair(out,i%2==0);
            assertTrue(fixed.patched(out));
            assertFalse(fixed.leaks());
            assertEquals(i%2==0,fixed.thermal(out));
            assertNotEquals(before,fixed.rotation(out));
            assertTrue(Math.abs(fixed.rotation(out))<=21);
            assertEquals(inner,fixed.rotation(out.getOpposite()));
            assertEquals(0,fixed.patches()&~0x3fffc);
            d=fixed.reopen();
            assertTrue(d.leaks());
            assertEquals(Math.min(3,i+1),d.grade());
            assertEquals(fixed.rotation(out),d.rotation(out));
        }
    }
}
