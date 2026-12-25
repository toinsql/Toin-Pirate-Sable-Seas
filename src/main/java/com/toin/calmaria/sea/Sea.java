package com.toin.calmaria.sea;

import com.toin.calmaria.CalmariaMod;
import dev.ryanhcode.sable.companion.math.BoundingBox3dc;
import dev.ryanhcode.sable.sublevel.ServerSubLevel;
import java.util.List;
import net.minecraft.server.level.ServerLevel;
import net.neoforged.fml.ModList;

/** The water that resting ships move with. */
public interface Sea {
    /** Height of the water's surface here and now. Not a number where the water of this world has no waves. */
    double height(ServerLevel level,double x,double z);
    /** Why this ship has to stay awake whatever it does, or null. */
    String busy(ServerLevel level,ServerSubLevel ship);
    /** What is going on in the water around here that a resting ship could not follow, or null. */
    String rough(ServerLevel level,BoundingBox3dc box);

    /** Ships on the other end of ropes that only this sea knows. */
    default List<ServerSubLevel> tied(ServerSubLevel ship) { return List.of(); }

    Sea FLAT=new Sea() {
        @Override public double height(ServerLevel level,double x,double z) { return Double.NaN; }
        @Override public String busy(ServerLevel level,ServerSubLevel ship) { return null; }
        @Override public String rough(ServerLevel level,BoundingBox3dc box) { return null; }
    };
    final class Holder {
        private static Sea sea;
        private static Sea find() {
            if(!ModList.get().isLoaded("sableseas")) return FLAT;
            try { return new SableSeasSea(); }
            catch(LinkageError e) { CalmariaMod.LOG.warn("O Toin Pirate Sable Seas instalado não combina com este Calmaria. Navio nenhum vai dormir no mar dele.",e); return new Closed(); }
        }
    }
    static Sea get() { if(Holder.sea==null) Holder.sea=Holder.find(); return Holder.sea; }
    /** The bridge broke while in use: from here on every ship stays awake, which is always right. */
    static void broken(LinkageError e) { if(Holder.sea instanceof Closed) return; CalmariaMod.LOG.warn("A ligação com o Toin Pirate Sable Seas falhou. Navio nenhum dorme até reiniciar.",e); Holder.sea=new Closed(); }
    final class Closed implements Sea {
        @Override public double height(ServerLevel level,double x,double z) { return Double.NaN; }
        @Override public String busy(ServerLevel level,ServerSubLevel ship) { return "Sable Seas diferente"; }
        @Override public String rough(ServerLevel level,BoundingBox3dc box) { return "Sable Seas diferente"; }
    }
}
