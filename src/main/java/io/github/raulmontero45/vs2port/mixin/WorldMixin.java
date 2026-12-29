package io.github.raulmontero45.vs2port.mixin;

import com.llamalad7.mixinextras.sugar.Local;
import org.valkyrienskies.core.api.ships.Ship;
import io.github.raulmontero45.vs2port.ship.Ships;
import io.github.raulmontero45.vs2port.ship.ShipyardEntities;
import io.github.raulmontero45.vs2port.CoreManager;
import java.util.ArrayList;
import io.github.raulmontero45.vs2port.ship.PhysicsTiles;
import io.github.raulmontero45.vs2port.api.PhysicsEntity;
import io.github.raulmontero45.vs2port.ship.ShipRider;
import com.google.common.base.Predicate;
import com.llamalad7.mixinextras.injector.wrapmethod.WrapMethod;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import io.github.raulmontero45.vs2port.ship.SavedOnShip;
import io.github.raulmontero45.vs2port.ship.ShipBlocksNearby;
import io.github.raulmontero45.vs2port.ship.ShipBuilder;
import io.github.raulmontero45.vs2port.ship.ShipEntities;
import io.github.raulmontero45.vs2port.ship.ShipRayTracer;
import java.util.List;
import net.minecraft.block.material.Material;
import net.minecraft.entity.Entity;
import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.util.math.AxisAlignedBB;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.RayTraceResult;
import net.minecraft.util.math.Vec3d;
import net.minecraft.world.EnumSkyBlock;
import net.minecraft.world.World;
import net.minecraft.world.biome.Biome;
import io.github.raulmontero45.vs2port.ship.ShipWeather;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(World.class)
public abstract class WorldMixin {

    /** Wraps the whole method, because the game overwrites {@code from} on the way. */
    @WrapMethod(method = "rayTraceBlocks(Lnet/minecraft/util/math/Vec3d;Lnet/minecraft/util/math/Vec3d;ZZZ)Lnet/minecraft/util/math/RayTraceResult;")
    private RayTraceResult vs2port$includeShips(Vec3d from, Vec3d to, boolean liquids, boolean skipSoft, boolean returnMiss, Operation<RayTraceResult> original) {
        RayTraceResult hit = original.call(from, to, liquids, skipSoft, returnMiss);
        return ShipRayTracer.nearest((World) (Object) this, from, to, liquids, skipSoft, returnMiss, hit);
    }

    /** The game wants everything around an entity loaded before it moves, but there is nothing around a ship's blocks. */
    @WrapOperation(method = "updateEntityWithOptionalForce", at = @At(value = "INVOKE", target = "Lnet/minecraft/world/World;isAreaLoaded(IIIIIIZ)Z"))
    private boolean vs2port$moveOnShips(World world, int minX, int minY, int minZ, int maxX, int maxY, int maxZ, boolean empty, Operation<Boolean> original) {
        BlockPos middle = new BlockPos((minX + maxX) / 2, 0, (minZ + maxZ) / 2);
        if (CoreManager.isShipyard(middle.getX() >> 4, middle.getZ() >> 4)) return world.isBlockLoaded(middle);
        return original.call(world, minX, minY, minZ, maxX, maxY, maxZ, empty);
    }

    /** Whether someone stands where a ship block shall go. From VS2's block_placement, for all entities instead of only the player. */
    @WrapOperation(method = "mayPlace", at = @At(value = "INVOKE", target = "Lnet/minecraft/world/World;checkNoEntityCollision(Lnet/minecraft/util/math/AxisAlignedBB;)Z"))
    private boolean vs2port$placeOnShip(World world, AxisAlignedBB box, Operation<Boolean> original, @Local(argsOnly = true) BlockPos pos) {
        Ship ship = Ships.owning(world, pos);
        if (ship == null) return original.call(world, box);
        for (Entity entity : world.getEntitiesWithinAABBExcludingEntity(null, box)) {
            if (!entity.isDead && entity.preventEntitySpawning && (ShipyardEntities.isThere(entity) || ShipBlocksNearby.overlaps(box, ship, entity.getEntityBoundingBox().shrink(0.1)))) return false;
        }
        return true;
    }

    /** Before the game decides which chunk the entity is in. */
    @WrapMethod(method = "spawnEntity")
    private boolean vs2port$bringToWorld(Entity entity, Operation<Boolean> original) {
        if (entity != null) ShipEntities.bringToWorld((World) (Object) this, entity);
        return original.call(entity);
    }

    // From VS2's get_entities: ship blocks such as pressure plates and hoppers look for entities among the ship's blocks

    @WrapMethod(method = "getEntitiesInAABBexcluding")
    private List<Entity> vs2port$entitiesAtShip(Entity except, AxisAlignedBB box, Predicate<? super Entity> who, Operation<List<Entity>> original) {
        if (ShipBlocksNearby.isTooBig(box)) return new ArrayList<>();
        List<Entity> found = original.call(except, box, who);
        AxisAlignedBB inWorld = ShipBlocksNearby.toWorld((World) (Object) this, box);
        // Item frames, minecarts and the like are really there, all others are where the ship is
        if (inWorld != box) found.addAll(original.call(except, inWorld, who));
        else ShipyardEntities.findOnShips((World) (Object) this, box, found, onShip -> original.call(except, onShip, who));
        return found;
    }

    @WrapMethod(method = "getEntitiesWithinAABB(Ljava/lang/Class;Lnet/minecraft/util/math/AxisAlignedBB;Lcom/google/common/base/Predicate;)Ljava/util/List;")
    private <T extends Entity> List<T> vs2port$entitiesOfTypeAtShip(Class<? extends T> type, AxisAlignedBB box, Predicate<? super T> who, Operation<List<T>> original) {
        if (ShipBlocksNearby.isTooBig(box)) return new ArrayList<>();
        List<T> found = original.call(type, box, who);
        AxisAlignedBB inWorld = ShipBlocksNearby.toWorld((World) (Object) this, box);
        if (inWorld != box) found.addAll(original.call(type, inWorld, who));
        else ShipyardEntities.findOnShips((World) (Object) this, box, found, onShip -> original.call(type, onShip, who));
        return found;
    }

    /** For enchanting tables, for example. */
    @WrapMethod(method = "getClosestPlayer(DDDDLcom/google/common/base/Predicate;)Lnet/minecraft/entity/player/EntityPlayer;")
    private EntityPlayer vs2port$closestToShipBlock(double x, double y, double z, double distance, Predicate<Entity> who, Operation<EntityPlayer> original) {
        Vec3d at = ShipEntities.toWorld((World) (Object) this, x, y, z);
        return original.call(at.x, at.y, at.z, distance, who);
    }

    /** For monster spawners. */
    @WrapMethod(method = "isAnyPlayerWithinRangeAt")
    private boolean vs2port$anyoneNearShipBlock(double x, double y, double z, double range, Operation<Boolean> original) {
        Vec3d at = ShipEntities.toWorld((World) (Object) this, x, y, z);
        return original.call(at.x, at.y, at.z, range);
    }

    // Water, lava and fire on ships

    @WrapMethod(method = "handleMaterialAcceleration")
    private boolean vs2port$swimOnShips(AxisAlignedBB box, Material material, Entity entity, Operation<Boolean> original) {
        // Closed rooms keep out the water around the ship, but not water on the ship itself
        boolean dry = material == Material.WATER && entity != null && ((ShipRider) entity).vs2port$isSealed();
        return !dry && original.call(box, material, entity) || ShipBlocksNearby.anyShip((World) (Object) this, box, onShip -> original.call(onShip, material, entity));
    }

    @WrapMethod(method = "isMaterialInBB")
    private boolean vs2port$materialOnShips(AxisAlignedBB box, Material material, Operation<Boolean> original) {
        return original.call(box, material) || ShipBlocksNearby.anyShip((World) (Object) this, box, onShip -> original.call(onShip, material));
    }

    @WrapMethod(method = "isFlammableWithin")
    private boolean vs2port$burnOnShips(AxisAlignedBB box, Operation<Boolean> original) {
        return original.call(box) || ShipBlocksNearby.anyShip((World) (Object) this, box, original::call);
    }

    /**
     * The game only spreads light where all chunks around are loaded. The core doesn't load the corners around a ship, and a
     * player's game never gets them, so lamps placed on ships would stay dark. Newer versions don't ask for that.
     */
    @WrapOperation(method = "checkLightFor", at = @At(value = "INVOKE", target = "Lnet/minecraft/world/World;isAreaLoaded(Lnet/minecraft/util/math/BlockPos;IZ)Z"))
    private boolean vs2port$lightOnShips(World world, BlockPos pos, int radius, boolean allowEmpty, Operation<Boolean> original) {
        return CoreManager.isShipyard(pos.getX() >> 4, pos.getZ() >> 4) ? world.isBlockLoaded(pos, false) : original.call(world, pos, radius, allowEmpty);
    }

    @WrapMethod(method = "checkLightFor")
    private boolean vs2port$lightLater(EnumSkyBlock kind, BlockPos pos, Operation<Boolean> original) {
        return !ShipBuilder.isMoving((World) (Object) this) && original.call(kind, pos);
    }

    // Whether it is cold enough for snow and ice depends on where the ship is. From VS2's MixinBiome

    @WrapOperation(method = {"canSnowAtBody", "canBlockFreezeBody"}, remap = false, at = @At(value = "INVOKE", remap = true, target = "Lnet/minecraft/world/World;getBiome(Lnet/minecraft/util/math/BlockPos;)Lnet/minecraft/world/biome/Biome;"))
    private Biome vs2port$biomeAtShip(World world, BlockPos pos, Operation<Biome> original) { return original.call(world, ShipWeather.toWorld(world, pos)); }

    @WrapOperation(method = {"canSnowAtBody", "canBlockFreezeBody"}, remap = false, at = @At(value = "INVOKE", remap = true, target = "Lnet/minecraft/world/biome/Biome;getTemperature(Lnet/minecraft/util/math/BlockPos;)F"))
    private float vs2port$temperatureAtShip(Biome biome, BlockPos pos, Operation<Float> original) { return original.call(biome, ShipWeather.toWorld((World) (Object) this, pos)); }

    @WrapOperation(method = "canBlockFreezeBody", remap = false, at = @At(value = "INVOKE", remap = true, target = "Lnet/minecraft/world/World;getLightFor(Lnet/minecraft/world/EnumSkyBlock;Lnet/minecraft/util/math/BlockPos;)I"))
    private int vs2port$lampsNearShip(World world, EnumSkyBlock kind, BlockPos pos, Operation<Integer> original) { return ShipWeather.light(world, kind, pos, original.call(world, kind, pos)); }

    /** Rain stops at ships. From VS2's getWorldHeightIncludingShips. */
    @WrapMethod(method = "getPrecipitationHeight")
    private BlockPos vs2port$rainOnShips(BlockPos pos, Operation<BlockPos> original) {
        return ShipBlocksNearby.rainHeight((World) (Object) this, original.call(pos));
    }

    @Inject(method = "onEntityAdded", at = @At("HEAD"))
    private void vs2port$mobBackOnShip(Entity entity, CallbackInfo ci) {
        if (entity instanceof SavedOnShip && !entity.world.isRemote) ((SavedOnShip) entity).vs2port$backToShip();
        if (entity instanceof PhysicsEntity one) PhysicsTiles.add(one, (World) (Object) this);
    }

    @Inject(method = "onEntityRemoved", at = @At("HEAD"))
    private void vs2port$physicsEntityGone(Entity entity, CallbackInfo ci) { if (entity instanceof PhysicsEntity one) PhysicsTiles.remove(one); }
}
