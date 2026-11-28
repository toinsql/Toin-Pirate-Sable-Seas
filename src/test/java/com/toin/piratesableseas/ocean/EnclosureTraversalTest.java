package com.toin.piratesableseas.ocean;

import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.Callable;
import java.util.concurrent.Executors;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.*;

class EnclosureTraversalTest {

    @Test
    void nestedSearchKeepsOuterQueueAndVisitedColumns() {
        EnclosureMath.SolidGridQuery line = (x, z) -> x >= 0 && x < 9 && z == 0;
        EnclosureMath.SolidGridQuery nested = (x, z) -> {
            if (x == 2 && z == -1) {
                assertTrue(EnclosureMath.hasConnectedCluster((a, b) -> true, -32, 16, 70));
            }
            return line.isSolid(x, z);
        };
        assertTrue(EnclosureMath.hasConnectedCluster(nested, 0, 0, 9));
        assertFalse(EnclosureMath.hasConnectedCluster(nested, 0, 0, 10));
    }

    @Test
    void depthLimitAndCoordinateWrapMatchCardinalNeighbours() {
        EnclosureMath.SolidGridQuery line = (x, z) -> x >= 0 && z == 0;
        assertTrue(EnclosureMath.hasConnectedCluster(line, 0, 0, 33));
        assertFalse(EnclosureMath.hasConnectedCluster(line, 0, 0, 34));
        assertTrue(EnclosureMath.hasConnectedCluster((x, z) -> z == -15
                && (x == Integer.MAX_VALUE || x == Integer.MIN_VALUE), Integer.MAX_VALUE, -15, 2));
    }

    @Test
    void cardinalOrderAndEarlyExitStayStableAcrossIndependentQueries() {
        List<String> visited = new ArrayList<>();
        EnclosureMath.SolidGridQuery grid = (x, z) -> {
            visited.add(x + "," + z);
            return true;
        };
        assertTrue(EnclosureMath.hasConnectedCluster(grid, -16, 31, 5));
        assertEquals(List.of("-16,31", "-16,30", "-16,32", "-15,31", "-17,31"), visited);
        assertFalse(EnclosureMath.hasConnectedCluster((x, z) -> x == 0 && z == 0, 0, 0, 2));
        visited.clear();
        assertTrue(EnclosureMath.hasConnectedCluster(grid, -16, 31, 5));
        assertEquals(5, visited.size());
    }

    @Test
    void concurrentCoastsDoNotShareTraversalState() throws Exception {
        List<Callable<Boolean>> queries = new ArrayList<>();
        for (int i = 0; i < 64; i++) {
            int origin = i * 100 - 3200;
            queries.add(() -> {
                EnclosureMath.SolidGridQuery nine = (x, z) -> x >= origin && x < origin + 3 && z >= -3 && z < 0;
                EnclosureMath.SolidGridQuery eight = (x, z) -> nine.isSolid(x, z) && !(x == origin + 2 && z == -1);
                return EnclosureMath.hasConnectedCluster(nine, origin, -3, 9)
                        && !EnclosureMath.hasConnectedCluster(eight, origin, -3, 9);
            });
        }
        try (var executor = Executors.newFixedThreadPool(4)) {
            for (var result : executor.invokeAll(queries)) assertTrue(result.get());
        }
    }
}
