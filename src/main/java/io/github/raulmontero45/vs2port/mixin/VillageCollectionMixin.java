package io.github.raulmontero45.vs2port.mixin;

import com.llamalad7.mixinextras.injector.wrapmethod.WrapMethod;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import io.github.raulmontero45.vs2port.CoreManager;
import io.github.raulmontero45.vs2port.ship.ShipBlocksNearby;
import io.github.raulmontero45.vs2port.ship.ShipVillages;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.Vec3d;
import net.minecraft.village.Village;
import net.minecraft.village.VillageCollection;
import net.minecraft.world.World;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.gen.Accessor;
import org.spongepowered.asm.mixin.injection.At;

/** Villagers also find the doors of ships. From VS2's MixinPOIManager. */
@Mixin(VillageCollection.class)
public abstract class VillageCollectionMixin {

    @Accessor("world") abstract World vs2port$getWorld();

    @WrapMethod(method = "addDoorsAround")
    private void vs2port$doorsOfShips(BlockPos villager, Operation<Void> original) {
        original.call(villager);
        for (Vec3d onShip : ShipBlocksNearby.toNearbyShips(vs2port$getWorld(), villager.getX(), villager.getY(), villager.getZ(), 16)) original.call(new BlockPos(onShip));
    }

    /** The villager may stand next to the ship, where it has no chunks. */
    @WrapOperation(method = "addDoorsAround", at = @At(value = "INVOKE", target = "Lnet/minecraft/world/World;isAreaLoaded(Lnet/minecraft/util/math/BlockPos;I)Z"))
    private boolean vs2port$besideShip(World world, BlockPos pos, int radius, Operation<Boolean> original) {
        return CoreManager.isShipyard(pos.getX() >> 4, pos.getZ() >> 4) || original.call(world, pos, radius);
    }

    @WrapMethod(method = "isWoodDoor")
    private boolean vs2port$onlyLoadedDoors(BlockPos pos, Operation<Boolean> original) {
        return (!CoreManager.isShipyard(pos.getX() >> 4, pos.getZ() >> 4) || vs2port$getWorld().isBlockLoaded(pos)) && original.call(pos);
    }

    @WrapOperation(method = "addNewDoorsToVillageOrCreateVillage", at = @At(value = "INVOKE",
        target = "Lnet/minecraft/village/VillageCollection;getNearestVillage(Lnet/minecraft/util/math/BlockPos;I)Lnet/minecraft/village/Village;"))
    private Village vs2port$ownVillage(VillageCollection villages, BlockPos door, int distance, Operation<Village> original) {
        return ShipVillages.forDoor(vs2port$getWorld(), villages.getVillageList(), door, distance);
    }

    @WrapMethod(method = "getNearestVillage")
    private Village vs2port$nearestToShipBlock(BlockPos pos, int distance, Operation<Village> original) {
        return original.call(ShipVillages.toWorld(vs2port$getWorld(), pos), distance);
    }
}
