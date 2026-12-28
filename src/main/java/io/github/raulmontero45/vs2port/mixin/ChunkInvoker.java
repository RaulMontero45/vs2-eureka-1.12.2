package io.github.raulmontero45.vs2port.mixin;

import net.minecraft.world.chunk.Chunk;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.gen.Accessor;
import org.spongepowered.asm.mixin.gen.Invoker;

@Mixin(Chunk.class)
public interface ChunkInvoker {

    /** Spreads light sideways from the columns that changed. */
    @Invoker("recheckGaps") void vs2port$recheckGaps(boolean onlyOne);

    /** The columns that wait for that. */
    @Accessor("updateSkylightColumns") boolean[] vs2port$getSkylightColumns();
}
