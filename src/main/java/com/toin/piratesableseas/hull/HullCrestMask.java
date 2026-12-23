package com.toin.piratesableseas.hull;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;

/** Top surfaces of the protected hull and outer edges that can receive a wave. */
public final class HullCrestMask {
    public record Rim(double x, double y, double z, int dx, int dz) {
        public double inwardX(double distance) { return x - dx * distance; }
        public double inwardZ(double distance) { return z - dz * distance; }
    }
    private final int minX, minZ, sx, sz;
    private final double[] top;
    // Only columns with a fractional footprint need multiple water heights.
    private final java.util.Map<Integer,List<HullInteriorMap.Box>> detailed = new java.util.HashMap<>();
    private double preciseTop(int index,double x,double z) {
        double height=Double.NEGATIVE_INFINITY;
        for(var box:detailed.get(index)) {
            if(x>=box.minX() && x<box.maxX() && z>=box.minZ() && z<box.maxZ())
                height=Math.max(height,box.maxY());
        }
        return height;
    }
    private void addColumn(int index,List<ContactSurface> surfaces) {
        int x=index%sx+minX,z=index/sx+minZ;
        var xs=new java.util.TreeSet<Double>();
        var zs=new java.util.TreeSet<Double>();
        var pieces=detailed.get(index);
        for(var b:pieces) {
            xs.add(Math.max(x,b.minX())); xs.add(Math.min(x+1,b.maxX()));
            zs.add(Math.max(z,b.minZ())); zs.add(Math.min(z+1,b.maxZ()));
        }
        for(double left:xs) for(double near:zs) {
            var right=xs.higher(left);
            var far=zs.higher(near);
            if(right==null || far==null) continue;
            double y=preciseTop(index,left,near);
            if(!Double.isFinite(y)) continue;
            double bottom=y;
            for(var b:pieces) if (b.maxY()==y && left>=b.minX() && left<b.maxX() && near>=b.minZ() && near<b.maxZ())
                bottom=Math.min(bottom,b.minY());
            surfaces.add(new ContactSurface(left,right,y,near,far,y-bottom));
        }
    }
    private final List<Rim> rims;
    public record ContactSurface(double minX, double maxX, double y, double minZ, double maxZ, double depth) {}
    private final List<ContactSurface> contactSurfaces;

    public HullCrestMask(HullInteriorMap map) {
        minX = map.minX(); minZ = map.minZ();
        sx = map.maxX() - minX + 1; sz = map.maxZ() - minZ + 1;
        top = new double[sx * sz]; Arrays.fill(top, Double.NEGATIVE_INFINITY);
        for (var b : map.contactBoxes()) {
            for (int z = Math.max(minZ, (int) Math.floor(b.minZ())); z < Math.min(minZ + sz, Math.ceil(b.maxZ())); z++)
                for (int x = Math.max(minX, (int) Math.floor(b.minX())); x < Math.min(minX + sx, Math.ceil(b.maxX())); x++)
                {
                    int i=(z-minZ)*sx+x-minX;
                    top[i]=Math.max(top[i],b.maxY());
                    if (b.minX()>x || b.maxX()<x+1 || b.minZ()>z || b.maxZ()<z+1)
                        detailed.computeIfAbsent(i,k->new ArrayList<>());
                }
        }
        List<Rim> edges = new ArrayList<>();
        int[][] faces = {{1, 0}, {-1, 0}, {0, 1}, {0, -1}};
        for (int z = 0; z < sz; z++) for (int x = 0; x < sx; x++) {
            double y = top[z * sx + x];
            if (!Double.isFinite(y)) continue;
            for (int[] d : faces) if (!Double.isFinite(topAt(minX + x + d[0], minZ + z + d[1])))
                edges.add(new Rim(minX + x + 0.5 + d[0] * 0.5, y, minZ + z + 0.5 + d[1] * 0.5, d[0], d[1]));
        }
        rims = List.copyOf(edges);

        // Include the ceiling of protected air as well as the actual block shapes.
        // The crest folds into this finite volume before occlusion removes it.
        List<ContactSurface> surfaces = new ArrayList<>();
        for (var box : map.contactBoxes()) {
            for (int z = Math.max(minZ, (int) Math.floor(box.minZ())); z < Math.min(minZ + sz, box.maxZ()); z++) {
                int endX = Math.min(minX + sx, (int) Math.ceil(box.maxX()));
                for (int x = Math.max(minX, (int) Math.floor(box.minX())); x < endX;) {
                    int start = x++;
                    var shapes=detailed.get((z-minZ)*sx+start-minX);
                    if(shapes!=null) { shapes.add(box); continue; }
                    if (topAt(start, z) != box.maxY()) continue;
                    while (x < endX && topAt(x, z) == box.maxY() && !detailed.containsKey((z-minZ)*sx+x-minX)) x++;
                    surfaces.add(new ContactSurface(Math.max(start, box.minX()), Math.min(x, box.maxX()),
                            box.maxY(), Math.max(z, box.minZ()), Math.min(z + 1, box.maxZ()), box.maxY() - box.minY()));
                }
            }
        }
        for (int i:detailed.keySet()) addColumn(i,surfaces);
        contactSurfaces = List.copyOf(surfaces);
    }
    public double topAt(int x, int z) {
        int a = x - minX, b = z - minZ;
        return a < 0 || a >= sx || b < 0 || b >= sz ? Double.NEGATIVE_INFINITY : top[b * sx + a];
    }
    public boolean protects(double x, double y, double z) {
        int ix=(int)Math.floor(x),iz=(int)Math.floor(z);
        double rim=topAt(ix,iz);
        int index=(iz-minZ)*sx+ix-minX;
        if(Double.isFinite(rim) && detailed.containsKey(index)) rim=preciseTop(index,x,z);
        return Double.isFinite(rim) && y >= rim && y < rim + 4;
    }
    public List<Rim> rims() { return rims; }
    public List<ContactSurface> contactSurfaces() { return contactSurfaces; }
}
