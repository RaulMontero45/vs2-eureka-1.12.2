package io.github.raulmontero45.vs2port.mixin;

import com.llamalad7.mixinextras.injector.wrapmethod.WrapMethod;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import io.github.raulmontero45.vs2port.CoreManager;
import io.github.raulmontero45.vs2port.ship.ShipyardChunk;
import java.util.Collection;
import net.minecraft.util.math.ChunkPos;
import net.minecraft.world.World;
import net.minecraft.world.chunk.Chunk;
import net.minecraft.world.chunk.storage.AnvilChunkLoader;
import net.minecraft.world.chunk.storage.ExtendedBlockStorage;
import org.spongepowered.asm.mixin.Mixin;

/**
 * Ships are so far apart that each has its own region files. This game version is slow at opening those, and makes one even for asking whether
 * a chunk is in it. So leave the empty chunks around ships out.
 */
@Mixin(AnvilChunkLoader.class)
public abstract class AnvilChunkLoaderMixin {

    @WrapMethod(method = "loadChunk__Async", remap = false)
    private Object[] vs2port$onlyIfThere(World world, int x, int z, Operation<Object[]> original) {
        if (CoreManager.isShipyard(x, z) && !((AnvilChunkLoaderAccessor) this).vs2port$getWaiting().containsKey(new ChunkPos(x, z))
            && !((AnvilChunkLoader) (Object) this).chunkExists(world, x, z)) return null;
        return original.call(world, x, z);
    }

    @WrapMethod(method = "saveChunk")
    private void vs2port$notEmpty(World world, Chunk chunk, Operation<Void> original) {
        ShipyardChunk own = (ShipyardChunk) chunk;
        if (own.vs2port$isNew() && vs2port$isEmpty(chunk)) return;
        own.vs2port$setNew(false);
        original.call(world, chunk);
    }

    private static boolean vs2port$isEmpty(Chunk chunk) {
        for (ExtendedBlockStorage storage : chunk.getBlockStorageArray()) if (storage != Chunk.NULL_BLOCK_STORAGE && !storage.isEmpty()) return false;
        for (Collection<?> entities : chunk.getEntityLists()) if (!entities.isEmpty()) return false;
        return chunk.getTileEntityMap().isEmpty();
    }
}
