package com.toin.piratesableseas.giants.creature;

import com.toin.piratesableseas.giants.Kind;

/** The bestiary. Numbers: health, weight in the draw, water it needs, clear radius, handfuls of meat and of bone per cut. */
public final class Creatures {
    public static final Kind
            BOIUNA=Kind.of("boiuna",true,480,10,16,30,3,3,Boiuna::new),
            TAMARUTACA=Kind.of("tamarutaca",true,420,10,16,22,3,3,Tamarutaca::new),
            KRAKHUL=Kind.of("krakhul",true,640,8,22,36,3,1,Krakhul::new),
            BERNARDO=Kind.of("bernardo",true,520,8,18,30,3,2,Bernardo::new),
            BREU=Kind.of("breu",true,520,7,22,24,2,2,Breu::new),
            RAIJURA=Kind.of("raijura",true,400,8,16,26,2,2,Raijura::new),
            CANDEEIRO=Kind.of("candeeiro",true,480,8,22,24,3,2,Candeeiro::new),
            SORVEDOURO=Kind.of("sorvedouro",true,560,6,24,34,2,2,Sorvedouro::new),
            CIPACTRA=Kind.of("cipactra",true,640,8,16,30,4,3,Cipactra::new),
            CARRANCA=Kind.of("carranca",true,820,5,18,32,4,3,Carranca::new),
            COMELUA=Kind.of("comelua",true,1000,3,20,40,4,3,ComeLua::new),
            TARTARUGA=Kind.of("tartaruga",false,900,8,16,40,4,3,Tartaruga::new),
            ARRAIA=Kind.of("arraia",false,220,12,15,26,3,1,Arraia::new),
            TUBARAO=Kind.of("tubarao",false,420,10,16,28,4,2,Tubarao::new),
            PEIXELUA=Kind.of("peixelua",false,240,10,16,18,3,2,PeixeLua::new),
            BAIACU=Kind.of("baiacu",false,180,8,14,18,2,1,Baiacu::new),
            MEDUSA=Kind.of("medusa",false,150,9,16,18,1,0,Medusa::new),
            NAUTILO=Kind.of("nautilo",false,300,6,16,18,2,3,Nautilo::new),
            CAVALO=Kind.of("cavalo",false,260,7,16,16,2,2,Cavalo::new),
            BALEIA=Kind.of("baleia",false,700,10,22,44,6,4,Baleia::new),
            // Never drawn by itself: the inside of the whale.
            BARRIGA=Kind.of("barriga",false,1000,0,999,0,0,0,Barriga::new),
            // These come with their events.
            FANTASMA=Kind.of("fantasma",false,1000,0,999,20,0,0,Fantasma::new),
            SOMBRA=Kind.of("sombra",false,1000,0,999,30,0,0,Sombra::new),
            JANGADA=Kind.of("jangada",false,1000,0,999,8,0,0,Jangada::new);
    private Creatures() {}
    public static void init() {}
}
