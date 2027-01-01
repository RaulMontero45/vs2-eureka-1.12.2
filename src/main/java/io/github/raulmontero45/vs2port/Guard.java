package io.github.raulmontero45.vs2port;

import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;

/** Runs what belongs to other mods, so that their errors are logged instead of stopping the physics or the server. */
public final class Guard {

    private static final long REPEAT_NANOS = 60_000_000_000L;
    private static final Map<String, Long> LOGGED = new ConcurrentHashMap<>();

    private Guard() { }

    /** @param who for the log. The same one is logged at most once a minute, because some of this runs 60 times a second */
    public static void run(Object who, Runnable what) {
        try {
            what.run();
        } catch (RuntimeException | LinkageError e) {
            String name = (who instanceof Class<?> type ? type : who.getClass()).getName();
            long now = System.nanoTime();
            Long last = LOGGED.get(name);
            if (last != null && now - last < REPEAT_NANOS) return;
            LOGGED.put(name, now);
            VS2Port.LOGGER.error("{} failed. This is most likely not an error of VS2", name, e);
        }
    }
}
