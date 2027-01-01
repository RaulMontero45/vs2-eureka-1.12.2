package io.github.raulmontero45.vs2port.ship;

/** The game only prints it when it can't write a chunk. This remembers it for whoever needs to know. */
public final class FileErrors {

    private static final ThreadLocal<Boolean> HAPPENED = ThreadLocal.withInitial(() -> false);

    /** For tests: as if the disk was full. */
    public static volatile boolean pretend;

    private FileErrors() { }

    public static void happened() { HAPPENED.set(true); }

    /** Runs it and returns whether everything was written. */
    static boolean without(Runnable writing) {
        HAPPENED.set(false);
        writing.run();
        return !HAPPENED.get() && !pretend;
    }
}
