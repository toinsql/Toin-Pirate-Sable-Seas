package com.toin.piratesableseas.anchor;

import static org.junit.jupiter.api.Assertions.*;
import java.util.HashMap;
import java.util.Map;
import org.junit.jupiter.api.Test;
import com.toin.piratesableseas.anchor.CableGuideMath.*;

class CableGuideMathTest {
    private final Cell mount = new Cell(0, 10, 0);
    private static Ports straight(Face axis) { return new Ports(axis, axis.opposite()); }

    @Test void visualConnectionsRequireMatchingOpeningsOnBothBlocks() {
        Ports vertical=straight(Face.UP);
        assertTrue(CableGuideMath.connects(vertical,Face.DOWN,vertical));
        assertTrue(CableGuideMath.connects(vertical,Face.DOWN,new Ports(Face.UP,Face.EAST)));
        assertFalse(CableGuideMath.connects(vertical,Face.DOWN,straight(Face.EAST)));
        assertFalse(CableGuideMath.connects(vertical,Face.EAST,new Ports(Face.WEST,Face.DOWN)));
        assertFalse(CableGuideMath.connects(vertical,Face.UP,null));
    }

    @Test void curvedConnectionsWorkInBothDirectionsAndDisconnectIndependently() {
        Ports elbow=new Ports(Face.UP,Face.EAST);
        Ports neighbor=new Ports(Face.WEST,Face.DOWN);
        assertTrue(CableGuideMath.connects(elbow,Face.EAST,neighbor));
        assertTrue(CableGuideMath.connects(neighbor,Face.WEST,elbow));
        assertFalse(CableGuideMath.connects(elbow,Face.EAST,new Ports(Face.UP,Face.NORTH)));
        assertTrue(CableGuideMath.connects(elbow,Face.UP,straight(Face.UP)));
    }

    @Test void emptyRouteKeepsOriginalMountAndMinimum() {
        Route route = CableGuideMath.trace(mount, 48, p -> null);
        assertTrue(route.valid());
        assertEquals(new Point(0.5, 10, 0.5), route.outlet());
        assertEquals(0, route.length());
        assertEquals(1, CableGuideMath.minimumLength(route.length()));
    }

    @Test void verticalChainStopsAtLastBlockAndConsumesExistingRange() {
        Map<Cell, Ports> blocks = Map.of(new Cell(0,9,0), straight(Face.UP), new Cell(0,8,0), straight(Face.UP));
        Route route = CableGuideMath.trace(mount, 48, blocks::get);
        assertTrue(route.valid());
        assertEquals(new Point(0.5,8,0.5),route.outlet());
        assertEquals(2,route.length(),1e-9);
        assertEquals(3,CableGuideMath.minimumLength(route.length()));
        assertEquals(46,CableGuideMath.freeLength(48,route.length()));
        assertEquals(48,route.length()+CableGuideMath.freeLength(48,route.length()));
    }

    @Test void elbowSupportsVerticalToHorizontalAndBackToVertical() {
        Map<Cell,Ports> blocks=Map.of(new Cell(0,9,0),new Ports(Face.UP,Face.EAST),
                new Cell(1,9,0),straight(Face.EAST),new Cell(2,9,0),new Ports(Face.WEST,Face.DOWN));
        Route route=CableGuideMath.trace(mount,48,blocks::get);
        assertTrue(route.valid());
        assertEquals(Face.DOWN,route.exit());
        assertEquals(new Point(2.5,9,0.5),route.outlet());
        assertEquals(3,route.length(),1e-9);
        assertEquals(45,CableGuideMath.freeLength(48,route.length()));
    }

    @Test void mismatchedPortsCannotRouteThroughASolidFace() {
        Route route=CableGuideMath.trace(mount,48,p->p.equals(new Cell(0,9,0))?straight(Face.EAST):null);
        assertFalse(route.valid());
        assertTrue(route.guides().isEmpty());
    }

    @Test void loopReturningToMountIsRejected() {
        Map<Cell,Ports> blocks=Map.of(new Cell(0,9,0),new Ports(Face.UP,Face.EAST),
                new Cell(1,9,0),new Ports(Face.WEST,Face.UP),new Cell(1,10,0),new Ports(Face.DOWN,Face.WEST));
        assertFalse(CableGuideMath.trace(mount,48,blocks::get).valid());
    }

    @Test void guidesNeverGrantExtraCableAndLeaveOneBlockForHead() {
        Map<Cell,Ports> blocks=new HashMap<>();
        for(int i=1;i<=47;i++) blocks.put(new Cell(0,10-i,0),straight(Face.UP));
        Route route=CableGuideMath.trace(mount,48,blocks::get);
        assertTrue(route.valid());
        assertEquals(48,CableGuideMath.minimumLength(route.length()));
        blocks.put(new Cell(0,-38,0),straight(Face.UP));
        assertFalse(CableGuideMath.trace(mount,48,blocks::get).valid());
    }

    @Test void everyPortAndOrientationCanBeTraversedInReverse() {
        for(Face a:Face.values()) for(Face b:Face.values()) {
            if(a==b) continue;
            Ports ports=new Ports(a,b);
            assertEquals(b,ports.exit(a));
            assertEquals(a,ports.exit(b));
        }
    }

    @Test void placingAgainstAnyFaceKeepsAnOpeningTowardTheSupportingBlock() {
        for (Face clicked : Face.values()) for (double height : new double[] {0.25, 0.75}) {
            Ports ports = CableGuideMath.elbowPlacement(clicked, Face.NORTH, height);
            assertNotNull(ports.exit(clicked.opposite()));
        }
        assertEquals(Face.UP, CableGuideMath.elbowPlacement(Face.DOWN, Face.NORTH, 0.0).first());
        assertEquals(Face.DOWN, CableGuideMath.elbowPlacement(Face.UP, Face.NORTH, 1.0).first());
        assertEquals(Face.UP, CableGuideMath.elbowPlacement(Face.EAST, Face.NORTH, 0.75).first());
        assertEquals(Face.DOWN, CableGuideMath.elbowPlacement(Face.EAST, Face.NORTH, 0.25).first());
    }
}
