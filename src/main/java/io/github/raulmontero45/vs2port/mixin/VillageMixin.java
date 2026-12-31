package io.github.raulmontero45.vs2port.mixin;

import com.llamalad7.mixinextras.injector.ModifyReturnValue;
import com.llamalad7.mixinextras.injector.wrapmethod.WrapMethod;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import io.github.raulmontero45.vs2port.CoreManager;
import io.github.raulmontero45.vs2port.ship.ShipVillages;
import net.minecraft.util.math.BlockPos;
import net.minecraft.village.Village;
import net.minecraft.world.World;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.gen.Accessor;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.ModifyVariable;

/** A village on a ship is where the ship appears. */
@Mixin(Village.class)
public abstract class VillageMixin {

    @Accessor("world") abstract World vs2port$getWorld();
    @Accessor("center") abstract BlockPos vs2port$getOwnCenter();

    @ModifyReturnValue(method = "getCenter", at = @At("RETURN"))
    private BlockPos vs2port$whereItAppears(BlockPos center) { return ShipVillages.toWorld(vs2port$getWorld(), center); }

    @ModifyVariable(method = {"isBlockPosWithinSqVillageRadius", "getNearestDoor", "getDoorInfo", "getExistedDoor"}, at = @At("HEAD"), argsOnly = true)
    private BlockPos vs2port$seenFromShip(BlockPos pos) { return ShipVillages.toShipOf(vs2port$getWorld(), vs2port$getOwnCenter(), pos); }

    /** Doors of ships that are far away are forgotten after a while, like others, but looking at them would load the ship. */
    @WrapMethod(method = "isWoodDoor")
    private boolean vs2port$keepUnloadedDoors(BlockPos pos, Operation<Boolean> original) {
        return CoreManager.isShipyard(pos.getX() >> 4, pos.getZ() >> 4) && !vs2port$getWorld().isBlockLoaded(pos) || original.call(pos);
    }

    /** For iron golems. */
    @WrapMethod(method = "isAreaClearAround")
    private boolean vs2port$onlyLoadedPlaces(BlockPos size, BlockPos pos, Operation<Boolean> original) {
        return (!CoreManager.isShipyard(pos.getX() >> 4, pos.getZ() >> 4) || vs2port$getWorld().isBlockLoaded(pos)) && original.call(size, pos);
    }
}
