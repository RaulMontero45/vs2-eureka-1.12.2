package io.github.raulmontero45.vs2port.mixin;

import java.io.IOException;
import java.util.Map;
import java.util.Set;
import net.minecraft.nbt.NBTTagCompound;
import net.minecraft.util.math.ChunkPos;
import net.minecraft.world.chunk.storage.AnvilChunkLoader;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.gen.Accessor;
import org.spongepowered.asm.mixin.gen.Invoker;

@Mixin(AnvilChunkLoader.class)
public interface AnvilChunkLoaderAccessor {

    @Accessor("chunksToSave") Map<ChunkPos, NBTTagCompound> vs2port$getWaiting();
    @Accessor("chunksBeingSaved") Set<ChunkPos> vs2port$getBeingWritten();
    @Invoker("writeChunkData") void vs2port$write(ChunkPos pos, NBTTagCompound chunk) throws IOException;
}
