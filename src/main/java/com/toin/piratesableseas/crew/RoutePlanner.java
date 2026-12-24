package com.toin.piratesableseas.crew;

import it.unimi.dsi.fastutil.longs.*;
import java.util.*;

/** A* over coarse sea cells. The caller decides what a cell is and how much it costs. */
public final class RoutePlanner {
    @FunctionalInterface public interface Cost {
        /** Extra cost of entering a cell, or infinity for land. */
        double at(int x,int z);
    }
    private record Node(long cell,double total) {}
    private static final int[][] AROUND={{1,0},{-1,0},{0,1},{0,-1},{1,1},{1,-1},{-1,1},{-1,-1}};
    private RoutePlanner() {}

    static long key(int x,int z) { return (long)x<<32 | z&0xffffffffL; }
    static int x(long key) { return (int)(key>>32); }
    static int z(long key) { return (int)key; }

    /** Cells from start to goal without the start. When the goal is out of reach, leads to the nearest cell found. */
    public static List<int[]> find(int sx,int sz,int gx,int gz,Cost cost,int budget) {
        var from=new Long2LongOpenHashMap();
        var spent=new Long2DoubleOpenHashMap();
        spent.defaultReturnValue(Double.POSITIVE_INFINITY);
        var queue=new PriorityQueue<Node>(Comparator.comparingDouble(Node::total));
        long start=key(sx,sz),goal=key(gx,gz),nearest=start;
        double close=distance(sx,sz,gx,gz);
        spent.put(start,0);
        queue.add(new Node(start,close));
        var closed=new LongOpenHashSet();
        while(!queue.isEmpty() && budget-->0) {
            long cell=queue.poll().cell;
            if(!closed.add(cell)) continue;
            if(cell==goal) { nearest=goal; break; }
            int x=x(cell),z=z(cell);
            double left=distance(x,z,gx,gz);
            if(left<close) { close=left; nearest=cell; }
            for(var d:AROUND) {
                int nx=x+d[0],nz=z+d[1];
                double enter=cost.at(nx,nz);
                if(!Double.isFinite(enter)) continue;
                // A hull cannot squeeze between two corners of land.
                if(d[0]!=0 && d[1]!=0 && (!Double.isFinite(cost.at(x+d[0],z)) || !Double.isFinite(cost.at(x,z+d[1])))) continue;
                long next=key(nx,nz);
                double total=spent.get(cell)+(d[0]!=0 && d[1]!=0?1.4142:1)+enter;
                if(total>=spent.get(next)) continue;
                spent.put(next,total);
                from.put(next,cell);
                queue.add(new Node(next,total+distance(nx,nz,gx,gz)));
            }
        }
        var path=new ArrayDeque<int[]>();
        for(long c=nearest;c!=start;c=from.get(c)) path.addFirst(new int[]{x(c),z(c)});
        return new ArrayList<>(path);
    }
    private static double distance(int ax,int az,int bx,int bz) {
        int dx=Math.abs(ax-bx),dz=Math.abs(az-bz);
        return Math.max(dx,dz)+.4142*Math.min(dx,dz);
    }

    /** Drops waypoints that a straight line already covers. */
    public static List<int[]> straighten(List<int[]> path,int sx,int sz,Cost cost) {
        var out=new ArrayList<int[]>();
        int x=sx,z=sz;
        for(int i=0;i<path.size();) {
            int far=i;
            for(int j=path.size()-1;j>i;j--) if(clear(x,z,path.get(j)[0],path.get(j)[1],cost)) { far=j; break; }
            out.add(path.get(far));
            x=path.get(far)[0]; z=path.get(far)[1];
            i=far+1;
        }
        return out;
    }
    public static boolean clear(int ax,int az,int bx,int bz,Cost cost) {
        int steps=2*Math.max(Math.abs(bx-ax),Math.abs(bz-az));
        for(int i=0;i<=steps;i++) {
            double t=steps==0?0:(double)i/steps;
            if(!(cost.at((int)Math.round(ax+(bx-ax)*t),(int)Math.round(az+(bz-az)*t))<1.5)) return false;
        }
        return true;
    }
}
