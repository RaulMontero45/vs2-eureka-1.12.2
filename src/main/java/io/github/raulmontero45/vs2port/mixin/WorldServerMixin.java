package io.github.raulmontero45.vs2port.mixin;

import com.llamalad7.mixinextras.injector.wrapmethod.WrapMethod;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import com.llamalad7.mixinextras.sugar.Local;
import io.github.raulmontero45.vs2port.CoreManager;
import io.github.raulmontero45.vs2port.ship.ShipEntities;
import io.github.raulmontero45.vs2port.ship.ShipWeather;
import java.util.ArrayList;
import java.util.List;
import net.minecraft.entity.effect.EntityLightningBolt;
import net.minecraft.util.EnumParticleTypes;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.Vec3d;
import net.minecraft.world.Explosion;
import net.minecraft.world.World;
import net.minecraft.world.WorldServer;
import net.minecraft.world.biome.Biome;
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

    // Snow and lightning on ships. From VS2's world_weather

    @WrapMethod(method = "adjustPosToNearbyEntity")
    private BlockPos vs2port$lightningTarget(BlockPos pos, Operation<BlockPos> original) {
        BlockPos onShip = ShipWeather.lightningTarget((World) (Object) this, pos);
        return onShip == null ? original.call(pos) : onShip;
    }

    @WrapOperation(method = "updateBlocks", at = @At(value = "NEW", target = "(Lnet/minecraft/world/World;DDDZ)Lnet/minecraft/entity/effect/EntityLightningBolt;"))
    private EntityLightningBolt vs2port$strikeShip(World world, double x, double y, double z, boolean effectOnly, Operation<EntityLightningBolt> original, @Local Chunk chunk) {
        EntityLightningBolt bolt = original.call(world, x, y, z, effectOnly);
        ShipWeather.attach(bolt, chunk, effectOnly);
        return bolt;
    }

    @WrapOperation(method = "updateBlocks", at = @At(value = "INVOKE", target = "Lnet/minecraft/world/WorldServer;getPrecipitationHeight(Lnet/minecraft/util/math/BlockPos;)Lnet/minecraft/util/math/BlockPos;"))
    private BlockPos vs2port$snowHeight(WorldServer world, BlockPos pos, Operation<BlockPos> original) { return ShipWeather.snowHeight(world, pos); }

    @WrapOperation(method = "updateBlocks", at = @At(value = "INVOKE", target = "Lnet/minecraft/world/WorldServer;getBiome(Lnet/minecraft/util/math/BlockPos;)Lnet/minecraft/world/biome/Biome;"))
    private Biome vs2port$biomeAtShip(WorldServer world, BlockPos pos, Operation<Biome> original) { return original.call(world, ShipWeather.toWorld(world, pos)); }
}
