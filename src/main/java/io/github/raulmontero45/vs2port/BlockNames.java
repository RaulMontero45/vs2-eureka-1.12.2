package io.github.raulmontero45.vs2port;

import java.util.Map;
import java.util.Set;
import java.util.WeakHashMap;
import net.minecraft.block.Block;
import net.minecraft.util.ResourceLocation;

/** Lists of blocks in the settings, which this game version has instead of tags. */
public final class BlockNames {

    /** By the list itself. The settings get a new one when they change. Only for the server's game thread. */
    private static final Map<String[], Set<ResourceLocation>> READ = new WeakHashMap<>();

    private BlockNames() { }

    public static boolean has(String[] names, Block block) {
        if (names.length == 0) return false;
        return READ.computeIfAbsent(names, all -> java.util.Arrays.stream(all).map(name -> new ResourceLocation(name.trim())).collect(java.util.stream.Collectors.toSet()))
            .contains(block.getRegistryName());
    }
}
