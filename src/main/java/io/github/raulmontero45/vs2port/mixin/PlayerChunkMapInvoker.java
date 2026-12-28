package io.github.raulmontero45.vs2port.mixin;

import net.minecraft.server.management.PlayerChunkMap;
import net.minecraft.server.management.PlayerChunkMapEntry;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.gen.Invoker;

@Mixin(PlayerChunkMap.class)
public interface PlayerChunkMapInvoker {

    @Invoker("getOrCreateEntry")
    PlayerChunkMapEntry vs2port$getOrCreateEntry(int chunkX, int chunkZ);
}
