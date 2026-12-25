package com.toin.calmaria.rest;

/** Put on every ship: whether the engine has let go of her body. Asking it about a body that it no longer has ends the server. */
public interface Body {
    boolean calmaria$out();
    void calmaria$out(boolean out);
}
