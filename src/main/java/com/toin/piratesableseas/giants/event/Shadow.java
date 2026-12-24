package com.toin.piratesableseas.giants.event;

import com.toin.piratesableseas.giants.*;
import com.toin.piratesableseas.giants.creature.*;
import net.minecraft.server.level.*;
import net.minecraft.world.phys.Vec3;

/** Everything goes quiet, because of what is passing below. Stay quiet too. */
final class Shadow extends SeaEvent {
    private Sombra beast;
    private boolean spared;
    Shadow(ServerLevel level,ServerPlayer p) { super(level,p,2600); radius=130; }
    @Override protected SeaMood.Kind mood() { return SeaMood.Kind.SHADOW; }
    @Override protected boolean begin() {
        var at=place(120,150,12);
        if(at==null) return false;
        var to=centre.subtract(at);
        beast=(Sombra)Giants.spawn(level,Creatures.SOMBRA,at,(float)Math.toDegrees(Math.atan2(-to.x,to.z)),true);
        if(beast==null) return false;
        beast.prey=who;
        say("sombra.start");
        return true;
    }
    @Override protected void tick() {
        follow(1);
        power=beast.woken?1:.55f+.45f*beast.noise/100;
        if(t%20==0 && !beast.woken && beast.noise>25) say("sombra.noise",Math.round(beast.noise));
        if(beast.isRemoved()) {
            if(!beast.woken && beast.gone && !spared) {
                spared=true;
                for(var p:crowd()) { p.displayClientMessage(net.minecraft.network.chat.Component.translatable("message.sableseas.sombra.spared"),false); p.giveExperiencePoints(110); Feats.give(p,"sombra"); }
                var p=target();
                // Things it had on its back come up in its wake.
                if(p!=null) for(int i=0;i<3;i++) { var at=on(p.getX()+dice.nextGaussian()*7,p.getZ()+dice.nextGaussian()*7); Fx.send(level,Fx.Kind.BUBBLES,at,new Vec3(0,1,0),3,0x9fd8e0,40); loot("sombra",at.add(0,.3,0),new Vec3(0,.2,0),.05); }
            }
            stop();
        }
    }
    @Override protected void end() { if(!beast.isRemoved()) beast.discard(); }
}
