package io.github.raulmontero45.vs2port.ship;

import java.io.IOException;
import net.minecraft.world.MinecraftException;
import net.minecraft.world.World;
import net.minecraft.world.chunk.Chunk;

/** The game's own way of saving chunks is one. */
public interface ChunkFiles {
    /** Writes this chunk before it returns, and not later in the game's file thread. Returns whether that worked. */
    boolean vs2port$writeNow(World world, Chunk chunk) throws IOException, MinecraftException;
}
