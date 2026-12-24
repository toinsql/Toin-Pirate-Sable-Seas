package com.toin.piratesableseas.giants.creature;

import com.toin.piratesableseas.giants.Kind;

/** The bestiary. Numbers: health, weight in the draw, water it needs, clear radius, handfuls of meat and of bone per cut. */
public final class Creatures {
    public static final Kind
            BOIUNA=Kind.of("boiuna",true,480,10,16,30,3,3,Boiuna::new),
            TAMARUTACA=Kind.of("tamarutaca",true,420,10,16,22,3,3,Tamarutaca::new),
            BALEIA=Kind.of("baleia",false,700,10,22,44,6,4,Baleia::new);
    private Creatures() {}
    public static void init() {}
}
