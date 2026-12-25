package com.toin.piratesableseas.navigation;

import net.minecraft.core.BlockPos;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.AABB;

/** Sample solid obstacles on the same ship grid. Clamp nodes outside the closest face. */
final class LineContact {
    private final BlockPos.MutableBlockPos cursor=new BlockPos.MutableBlockPos();
    private final AABB[] bounds=new AABB[32];
    private int count;
    private double next;

    /** Finds the blocks along the rope. Reads the world, so it belongs to the thread that draws. */
    void look(Level level, BlockPos origin,double[] x,double[] y,double[] z,int length,double now) {
        if (now>=next || now<next-.25) {
            next=now+.2;
            count=0;
            for(int i=1;i<length;i++) {
                cursor.set(origin.getX()+.5+x[i],origin.getY()+.5+y[i],origin.getZ()+.5+z[i]);
                if (origin.equals(cursor) || !level.hasChunkAt(cursor)) continue;
                var state=level.getBlockState(cursor);
                if (state.isAir() || state.getBlock() instanceof RigBlock rig && rig.kind!=Rig.MAST
                        && rig.kind!=Rig.MAST_BASE && rig.kind!=Rig.MAST_BAND) continue;
                var shape=state.getCollisionShape(level,cursor);
                if (!shape.isEmpty()) bounds[count++]=shape.bounds().move(cursor.getX()-origin.getX()-.5,
                        cursor.getY()-origin.getY()-.5,cursor.getZ()-origin.getZ()-.5).inflate(.025);
            }
        }
    }

    /** Keeps the rope outside of what {@link #look} found. */
    void press(Particles p,int length) {
        for(int b=0;b<count;b++) {
            var box=bounds[b];
            for (int i=1;i<length;i++) {
                double x=p.x[i],y=p.y[i],z=p.z[i];
                if (!box.contains(x,y,z)) continue;
                double dx=x-box.minX<box.maxX-x?box.minX-x:box.maxX-x;
                double dy=y-box.minY<box.maxY-y?box.minY-y:box.maxY-y;
                double dz=z-box.minZ<box.maxZ-z?box.minZ-z:box.maxZ-z;
                if (Math.abs(dx)<Math.min(Math.abs(dy),Math.abs(dz))) p.x[i]=p.px[i]=x+dx;
                else if (Math.abs(dy)<Math.abs(dz)) p.y[i]=p.py[i]=y+dy;
                else p.z[i]=p.pz[i]=z+dz;
            }
        }
    }
}
