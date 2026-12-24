package com.toin.piratesableseas.giants.anim;

import com.toin.piratesableseas.giants.body.*;

/** A raft takes every wave as it comes. */
public final class RaftAnim extends Anim {
    private final int rag=body.bone("rag"),rag2=body.bone("rag2");
    public RaftAnim() { super("jangada"); }
    @Override public void pose(Rig r,Motion m) {
        r.root(m.yaw,3.4f*sin(m.age*.052)+m.pitch*.4f,3.8f*sin(m.age*.041+1)+m.roll);
        r.turn(rag,-9+7*sin(m.age*.08),0,2*sin(m.age*.05));
        r.turn(rag2,-10+12*sin(m.age*.11-1),0,0);
    }
}
