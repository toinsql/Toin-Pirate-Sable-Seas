package com.toin.piratesableseas.crew;

/** A sea song in six-eight, written for the party barge: 32 bars of tune, bass and drums, two ticks to a quaver. */
final class Shanty {
    /** One letter per quaver, in G. Capitals are the notes above the octave, a dot holds the note, a dash rests. */
    private static final String[] TUNE={
        "d.dg.a b.bg.. a.gf.d g..--d","d.dg.a b.bD.b a.gf.a g..---",
        "b.DD.b g.bb.g a.ba.f d..--d","b.DD.b E.DD.b a.gf.a g..---",
        "E.EE.D b.DD.. a.bD.b a..--d","E.EE.D b.Db.g a.gf.a g..---",
        "gbDgbD ecgecg fadfad gbDD..","gbDE.D b.gb.D a.gf.a g..---"};
    private static final String[] BASS={
        "g..d.. g..d.. d..a.. g..d..","g..d.. g..b.. d..a.. g..g..",
        "g..d.. e..b.. a..d.. d..f..","g..d.. c..g.. d..a.. g..g..",
        "c..g.. g..d.. a..e.. d..f..","c..g.. g..e.. d..a.. g..g..",
        "g..d.. c..e.. d..f.. g..b..","g..c.. g..e.. d..a.. g..g.."};
    static final int BAR=6,LENGTH=TUNE.length*4*BAR;
    private static final String melody=join(TUNE),bass=join(BASS);
    private Shanty() {}

    private static String join(String[] lines) { return String.join("",lines).replace(" ",""); }
    private static final String LOW="defgabcDEF",DEEP="gabcdef";
    /** Semitones above F sharp, the lowest key of a note block. The tune starts on the D below its G. */
    private static final int[] TUNE_KEYS={8,10,12,13,15,17,18,20,22,24},BASS_KEYS={1,3,5,6,8,10,12};
    private static float pitch(int key) { return (float)Math.pow(2,(key-12)/12.); }
    /** Pitch of the tune at that quaver, or 0 for silence. */
    static float tune(int quaver) {
        char c=melody.charAt(Math.floorMod(quaver,LENGTH));
        if(c=='.' || c=='-') return 0;
        return pitch(TUNE_KEYS[LOW.indexOf(c)]);
    }
    static float bass(int quaver) {
        char c=bass.charAt(Math.floorMod(quaver,LENGTH));
        return c=='.' || c=='-'?0:pitch(BASS_KEYS[DEEP.indexOf(c)]);
    }
    /** 2 on the first beat, 1 on the second, 0 in between. */
    static int beat(int quaver) { int q=Math.floorMod(quaver,BAR); return q==0?2:q==3?1:0; }
    static int size() { return melody.length()==bass.length()?melody.length():-1; }
}
