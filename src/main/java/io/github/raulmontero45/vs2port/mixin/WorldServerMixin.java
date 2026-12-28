package io.github.raulmontero45.vs2port.mixin;

import com.llamalad7.mixinextras.injector.wrapmethod.WrapMethod;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import io.github.raulmontero45.vs2port.CoreManager;
import io.github.raulmontero45.vs2port.ship.ShipEntities;
import java.util.ArrayList;
import java.util.List;
import net.minecraft.util.EnumParticleTypes;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.Vec3d;
import net.minecraft.world.Explosion;
import net.minecraft.world.World;
import net.minecraft.world.WorldProvider;
import net.minecraft.world.WorldServer;
import net.minecraft.world.chunk.Chunk;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

@Mixin(WorldServer.class)
public abstract class WorldServerMixin {

    /** Not only the distance: the packet's numbers are too rough for the place where ship blocks are kept. */
    @WrapMethod(method = "spawnParticle(Lnet/minecraft/util/EnumParticleTypes;ZDDDIDDDD[I)V")
    private void vs2port$onShips(EnumParticleTypes type, boolean far, double x, double y, double z, int count,
        double spreadX, double spreadY, double spreadZ, double speed, int[] parameters, Operation<Void> original) {
        Vec3d at = ShipEntities.toWorld((World) (Object) this, x, y, z);
        original.call(type, far, at.x, at.y, at.z, count, spreadX, spreadY, spreadZ, speed, parameters);
    }

    /** Players get these places as small distances from the explosion, which the shipyard is too far away for. They hear of ship blocks anyway. */
    @WrapOperation(method = "newExplosion", at = @At(value = "INVOKE", target = "Lnet/minecraft/world/Explosion;getAffectedBlockPositions()Ljava/util/List;"))
    private List<BlockPos> vs2port$onlyNearBlocks(Explosion explosion, Operation<List<BlockPos>> original) {
        List<BlockPos> near = new ArrayList<>(original.call(explosion));
        near.removeIf(pos -> CoreManager.isShipyard(pos.getX() >> 4, pos.getZ() >> 4));
        return near;
    }

    /** Weather among the ships' blocks would follow the climate of the place where those are kept. */
    @WrapOperation(method = "updateBlocks", at = @At(value = "INVOKE", target = "Lnet/minecraft/world/WorldProvider;canDoLightning(Lnet/minecraft/world/chunk/Chunk;)Z", remap = false))
    private boolean vs2port$noLightning(WorldProvider provider, Chunk chunk, Operation<Boolean> original) {
        return !CoreManager.isShipyard(chunk.x, chunk.z) && original.call(provider, chunk);
    }

    @WrapOperation(method = "updateBlocks", at = @At(value = "INVOKE", target = "Lnet/minecraft/world/WorldProvider;canDoRainSnowIce(Lnet/minecraft/world/chunk/Chunk;)Z", remap = false))
    private boolean vs2port$noSnow(WorldProvider provider, Chunk chunk, Operation<Boolean> original) {
        return !CoreManager.isShipyard(chunk.x, chunk.z) && original.call(provider, chunk);
    }
}
