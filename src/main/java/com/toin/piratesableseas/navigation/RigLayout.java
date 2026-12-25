package com.toin.piratesableseas.navigation;

import net.minecraft.core.*;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;

/** Lengths are measured on the ship grid. The mast may pass through the centre or lie one block aft. */
record RigLayout(int port,int starboard,int clearance,int height,RigEntity band,boolean occupied) {
    int span() { return port+starboard+1; }
    int capacity() { return 2*Math.min(port,starboard)+1; }

    static boolean yard(Level l,BlockPos p,Direction d) {
        if (!l.hasChunkAt(p)) return false;
        var state=l.getBlockState(p);
        return state.is(Rig.YARD.block.get()) && state.getValue(BlockStateProperties.HORIZONTAL_FACING).getAxis()==d.getAxis();
    }
    static boolean column(Level l,BlockPos p) {
        if (!l.hasChunkAt(p) || !(l.getBlockState(p).getBlock() instanceof RigBlock b)) return false;
        return b.kind.mast();
    }

    static RigEntity pivot(RigEntity segment) {
        var level=segment.getLevel();
        Direction face=segment.supportFacing();
        RigEntity mount=segment;
        var origin=segment.getBlockPos();
        for(int side=-1;side<=1;side+=2) {
            for(int i=0;i<=16;i++) {
                var pos=origin.relative(face.getClockWise(),side*i);
                if(!yard(level,pos,face) || !(level.getBlockEntity(pos) instanceof RigEntity candidate)) break;
                if(candidate.hasSail) return candidate;
                if(column(level,pos.relative(face)) || column(level,pos.relative(face.getOpposite()))
                        || column(level,pos.below())) mount=candidate;
            }
        }
        return mount;
    }

    static RigLayout inspect(RigEntity r) {
        Level l=r.getLevel();
        BlockPos p=r.getBlockPos();
        Direction facing=r.supportFacing();
        int left=0,right=0;
        boolean busy=false;
        for(Direction d:new Direction[]{facing.getCounterClockWise(),facing.getClockWise()}) {
            for(int k=1;k<=16;k++) {
                var q=p.relative(d,k);
                if (!yard(l,q,facing)) break;
                if (l.getBlockEntity(q) instanceof RigEntity other && other.hasSail) busy=true;
                if (d==facing.getClockWise()) right++; else left++;
            }
        }
        BlockPos aft=p.relative(facing.getOpposite());
        BlockPos fore=p.relative(facing);
        BlockPos mast=column(l,aft) ? aft : column(l,fore) ? fore : p;
        int below=0,above=0,clear=0;
        RigEntity band=null;
        for (int i=0;i<=64;i++) {
            var q=mast.below(i);
            if (!column(l,q) && !yard(l,q,facing)) break;
            if (l.getBlockEntity(q) instanceof RigEntity b && b.kind==Rig.MAST_BAND && band==null) band=b;
            if (i>0) below++;
        }
        for (int i=1;i<=64;i++) {
            var q=mast.above(i);
            if (!column(l,q) && !yard(l,q,facing)) break;
            if (l.getBlockEntity(q) instanceof RigEntity b && b.kind==Rig.MAST_BAND && band==null) band=b;
            above++;
        }
        for(int i=1;i<=Math.min(12,below);i++) {
            var q=p.below(i);
            if (!l.hasChunkAt(q) || yard(l,q,facing) || l.getBlockState(q).is(Rig.MAST_BASE.block.get())
                    || !column(l,q) && !l.getBlockState(q).canBeReplaced()) break;
            clear++;
        }
        return new RigLayout(left,right,clear,below==0?0:below+above+1,band,busy);
    }

    // Check the actual cut in the neutral yard plane, including fractional edge cells.
    static boolean fits(RigEntity r,int width,int height,int cut,byte[] profile) {
        return fits(r,width,height,cut,profile,r.facing());
    }
    private static boolean fits(RigEntity r,int width,int height,int cut,byte[] profile,Direction face) {
        var level=r.getLevel();
        Direction across=face.getCounterClockWise();
        for (int y=1;y<=height;y++) {
            double v=(y-.5)/height;
            double half=.5*width*SailingMath.span(cut,v,profile);
            double centre=width*SailingMath.offset(cut,v,profile);
            for (int x=-width/2;x<=width/2;x++) {
                if (x==0 || Math.abs(x-centre)>=half+.5) continue;
                BlockPos q=r.getBlockPos().below(y).relative(across,x);
                if (!level.hasChunkAt(q) || !level.getBlockState(q).canBeReplaced()) return false;
            }
        }
        return true;
    }

    void describe(Player p) {
        RigEntity.tell(p,"Mastro "+height+" • verga "+span()+" ("+port+" + 1 + "+starboard+
                ") • vela até "+Math.min(12,capacity())+" × "+clearance);
    }

    static boolean install(RigEntity r, Player p, CompoundTag plan,Direction front) {
        var layout=inspect(r);
        int w=plan.contains("Width") ? Math.clamp(plan.getInt("Width"),2,12) : 5;
        int h=plan.contains("Height") ? Math.clamp(plan.getInt("Height"),2,12) : 4;
        if (layout.occupied) RigEntity.tell(p,"A verga já sustenta uma vela");
        else if (layout.height==0) RigEntity.tell(p,"Coloque a verga no mastro ou um bloco à frente dele");
        else if (w>layout.capacity() || h>layout.clearance) layout.describe(p);
        else {
            byte[] profile=plan.getByteArray("Profile");
            if (fits(r,w,h,plan.getInt("Cut"),SailingMath.validProfile(profile)?profile:SailingMath.fullProfile(),front)) return true;
            RigEntity.tell(p,"Libere as laterais da vela sob a verga");
        }
        return false;
    }

    static void check(RigEntity r) {
        var layout=inspect(r);
        boolean was=r.blocked;
        r.blocked=layout.clearance<r.height || layout.capacity()<r.width
                || !fits(r,r.width,r.height,r.cut,r.profile);
        if (r.blocked) {
            if (r.target!=0 || !was) { r.target=0; r.sync(); }
            r.mastHeight=0;
            return;
        }
        if (was) r.sync();
        r.mastHeight=layout.height;
        if (layout.band!=null) {
            double area=r.area();
            // Share the mast moment across independent stays. Sparse or damaged rigs carry more load.
            int supports=Math.max(1,Integer.bitCount(layout.band.supportMask));
            double stress=area*Math.abs(r.pressure)*layout.height/(6000.*Math.sqrt(supports));
            layout.band.shroudLoad=Math.max(layout.band.shroudLoad,stress);
            r.supportMask=layout.band.supportMask;
        } else r.supportMask=0;
    }
}
