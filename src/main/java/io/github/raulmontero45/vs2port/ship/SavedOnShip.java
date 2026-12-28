package io.github.raulmontero45.vs2port.ship;


/** A mob that was saved on a ship, before it is back in the world. */
public interface SavedOnShip {

    /** Puts the mob back on its ship, which may have moved meanwhile. */
    void vs2port$backToShip();
}
