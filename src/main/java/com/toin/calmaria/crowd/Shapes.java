package com.toin.calmaria.crowd;

import dev.ryanhcode.sable.companion.math.*;
import java.util.*;
import net.minecraft.world.phys.shapes.VoxelShape;

/**
 * The boxes that a block's shape is made of. Sable takes the shape apart every time a creature is checked against it; the
 * answer never changes, and nearly every block of a ship shares its shape with thousands of others.
 */
public final class Shapes {
    private record Known(VoxelShape shape,BoundingBox3dc[] boxes) {}
    /** Written by whoever comes first. An entry never changes once it is there, so two threads cannot confuse each other. */
    private static final Known[] known=new Known[1024];
    private static final int MANY=64;

    public interface Source { Iterator<BoundingBox3dc> boxes(); }
    public static Iterator<BoundingBox3dc> of(VoxelShape shape,Source source) {
        int at=System.identityHashCode(shape)*0x9E3779B9>>>22;
        var k=known[at];
        if(k==null || k.shape!=shape) {
            var list=new ArrayList<BoundingBox3dc>();
            for(var it=source.boxes();it.hasNext();) list.add(new BoundingBox3d(it.next()));
            if(list.size()>MANY) return list.iterator();
            known[at]=k=new Known(shape,list.toArray(BoundingBox3dc[]::new));
        }
        return k.boxes.length==0?Collections.emptyIterator():new Walk(k.boxes);
    }
    private static final class Walk implements Iterator<BoundingBox3dc> {
        private final BoundingBox3dc[] boxes; private int next;
        Walk(BoundingBox3dc[] boxes) { this.boxes=boxes; }
        @Override public boolean hasNext() { return next<boxes.length; }
        @Override public BoundingBox3dc next() { return boxes[next++]; }
    }
    private Shapes() {}
}
