package com.toin.piratesableseas.giants.event;

import com.toin.piratesableseas.giants.*;
import com.toin.piratesableseas.giants.creature.*;
import net.minecraft.server.level.*;

/** Brings the ghost ship and keeps the cold fog around it. */
final class GhostShip extends SeaEvent {
    private Fantasma ship;
    GhostShip(ServerLevel level,ServerPlayer p) { super(level,p,7200); radius=95; }
    @Override protected SeaMood.Kind mood() { return SeaMood.Kind.GHOST; }
    @Override protected boolean begin() {
        var at=place(62,84,9);
        if(at==null) return false;
        ship=(Fantasma)Giants.spawn(level,Creatures.FANTASMA,at,(float)(dice.nextDouble()*360),true);
        if(ship==null) return false;
        ship.prey=who;
        ship.act(1);
        centre=at;
        for(var p:crowd()) p.displayClientMessage(net.minecraft.network.chat.Component.translatable("message.sableseas.fantasma.near"),true);
        return true;
    }
    @Override protected void tick() {
        if(ship.isRemoved()) { stop(); return; }
        centre=ship.position();
        if(ship.leaving()) power=Math.max(0,power-.01f);
    }
    @Override protected void end() { if(!ship.isRemoved()) ship.leave(level); }
}
