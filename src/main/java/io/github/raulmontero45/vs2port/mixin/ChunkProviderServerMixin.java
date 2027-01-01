package io.github.raulmontero45.vs2port.mixin;

import io.github.raulmontero45.vs2port.ship.ShipyardChunk;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import io.github.raulmontero45.vs2port.CoreManager;
import net.minecraft.world.chunk.Chunk;
import net.minecraft.world.gen.ChunkProviderServer;
import net.minecraft.world.gen.IChunkGenerator;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

@Mixin(ChunkProviderServer.class)
public abstract class ChunkProviderServerMixin {

    /** New chunks in the place where ship blocks are kept start out empty instead of with terrain. */
    @WrapOperation(method = "provideChunk", at = @At(value = "INVOKE",
        target = "Lnet/minecraft/world/gen/IChunkGenerator;generateChunk(II)Lnet/minecraft/world/chunk/Chunk;"))
    private Chunk vs2port$emptyShipyard(IChunkGenerator generator, int x, int z, Operation<Chunk> original) {
        if (!CoreManager.isShipyard(x, z)) return original.call(generator, x, z);
        Chunk chunk = new Chunk(((ChunkProviderServer) (Object) this).world, x, z);
        chunk.setTerrainPopulated(true);
        chunk.setLightPopulated(true);
        ((ShipyardChunk) chunk).vs2port$setNew(true);
        return chunk;
    }
}
