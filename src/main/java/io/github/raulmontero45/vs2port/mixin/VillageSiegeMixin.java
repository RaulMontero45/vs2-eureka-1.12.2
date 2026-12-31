package io.github.raulmontero45.vs2port.mixin;

import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import io.github.raulmontero45.vs2port.ship.ShipVillages;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.Vec3d;
import net.minecraft.village.Village;
import net.minecraft.village.VillageSiege;
import net.minecraft.world.World;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.gen.Accessor;
import org.spongepowered.asm.mixin.injection.At;

/** Zombies that attack a village on a ship come from the ground around it, or else from the ship. From VS2's wave_spawning. */
@Mixin(VillageSiege.class)
public abstract class VillageSiegeMixin {

    @Accessor("world") abstract World vs2port$getWorld();
    @Accessor("village") abstract Village vs2port$getVillage();

    @WrapOperation(method = {"trySetupSiege", "spawnZombie"}, at = @At(value = "INVOKE",
        target = "Lnet/minecraft/village/VillageSiege;findRandomSpawnPos(Lnet/minecraft/util/math/BlockPos;)Lnet/minecraft/util/math/Vec3d;"))
    private Vec3d vs2port$aroundShip(VillageSiege siege, BlockPos pos, Operation<Vec3d> original) {
        Vec3d found = original.call(siege, pos);
        if (found != null || vs2port$getVillage().getVillageDoorInfoList().isEmpty()) return found;
        World world = vs2port$getWorld();
        BlockPos onShip = ShipVillages.toShipOf(world, vs2port$getVillage().getVillageDoorInfoList().get(0).getDoorBlockPos(), pos);
        return onShip == pos || !world.isBlockLoaded(onShip) ? null : original.call(siege, onShip);
    }
}
