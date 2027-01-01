package io.github.raulmontero45.vs2port.mixin;

import com.llamalad7.mixinextras.injector.wrapmethod.WrapMethod;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import io.github.raulmontero45.vs2port.CoreManager;
import io.github.raulmontero45.vs2port.ship.ShipyardChunk;
import io.github.raulmontero45.vs2port.ship.ChunkFiles;
import java.io.IOException;
import java.util.Collection;
import net.minecraft.nbt.NBTTagCompound;
import net.minecraft.util.math.ChunkPos;
import net.minecraft.world.MinecraftException;
import net.minecraft.world.World;
import net.minecraft.world.chunk.Chunk;
import net.minecraft.world.chunk.storage.AnvilChunkLoader;
import net.minecraft.world.chunk.storage.ExtendedBlockStorage;
import org.spongepowered.asm.mixin.Mixin;

/**
 * Ships are so far apart that each has its own region files. This game version is slow at opening those, and makes one even for asking whether
 * a chunk is in it. So leave the empty chunks around ships out.
 *
 * <p>The game takes a chunk out of its line before it writes it. Who asks for it in that moment gets an older one, and a newer one is dropped.
 * Ships' chunks are often loaded again right after they were unloaded, so they wait for the file thread instead.
 */
@Mixin(AnvilChunkLoader.class)
public abstract class AnvilChunkLoaderMixin implements ChunkFiles {

    /** Always taken before the one of RegionFileCache. */
    private final Object vs2port$lock = new Object();

    @WrapMethod(method = "writeNextIO")
    private boolean vs2port$oneAtATime(Operation<Boolean> original) {
        synchronized (vs2port$lock) { return original.call(); }
    }

    @WrapMethod(method = "loadChunk__Async", remap = false)
    private Object[] vs2port$onlyIfThere(World world, int x, int z, Operation<Object[]> original) {
        if (!CoreManager.isShipyard(x, z)) return original.call(world, x, z);
        synchronized (vs2port$lock) {
            if (!((AnvilChunkLoaderAccessor) this).vs2port$getWaiting().containsKey(new ChunkPos(x, z)) && !((AnvilChunkLoader) (Object) this).chunkExists(world, x, z)) return null;
            return original.call(world, x, z);
        }
    }

    @WrapMethod(method = "saveChunk")
    private void vs2port$notEmpty(World world, Chunk chunk, Operation<Void> original) {
        ShipyardChunk own = (ShipyardChunk) chunk;
        if (own.vs2port$isNew() && vs2port$isEmpty(chunk)) return;
        own.vs2port$setNew(false);
        AnvilChunkLoaderAccessor files = (AnvilChunkLoaderAccessor) this;
        // Only if there is an older one that isn't written yet
        if (CoreManager.isShipyard(chunk.x, chunk.z) && (files.vs2port$getWaiting().containsKey(chunk.getPos()) || files.vs2port$getBeingWritten().contains(chunk.getPos()))) {
            synchronized (vs2port$lock) { original.call(world, chunk); }
        } else original.call(world, chunk);
    }

    @Override
    public boolean vs2port$writeNow(World world, Chunk chunk) throws IOException, MinecraftException {
        AnvilChunkLoaderAccessor files = (AnvilChunkLoaderAccessor) this;
        synchronized (vs2port$lock) {
            ((AnvilChunkLoader) (Object) this).saveChunk(world, chunk);
            NBTTagCompound data = files.vs2port$getWaiting().remove(chunk.getPos());
            // Empty and in no file, so there is nothing to write. Otherwise the game has logged why it failed
            if (data == null) return ((ShipyardChunk) chunk).vs2port$isNew();
            files.vs2port$write(chunk.getPos(), data);
            return true;
        }
    }

    private static boolean vs2port$isEmpty(Chunk chunk) {
        for (ExtendedBlockStorage storage : chunk.getBlockStorageArray()) if (storage != Chunk.NULL_BLOCK_STORAGE && !storage.isEmpty()) return false;
        for (Collection<?> entities : chunk.getEntityLists()) if (!entities.isEmpty()) return false;
        return chunk.getTileEntityMap().isEmpty();
    }
}
