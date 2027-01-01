package io.github.raulmontero45.vs2port.ship;

/** Every chunk of the game is one. */
public interface ShipyardChunk {
    /** True if it was made empty among the ships and is in no file yet. */
    boolean vs2port$isNew();
    void vs2port$setNew(boolean isNew);
}
