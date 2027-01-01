package io.github.raulmontero45.vs2port.mixin;

import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import io.github.raulmontero45.vs2port.ship.ShipPaths;
import io.github.raulmontero45.vs2port.ship.Ships;
import net.minecraft.block.BlockDoor;
import net.minecraft.block.material.Material;
import net.minecraft.entity.EntityLiving;
import net.minecraft.entity.ai.EntityAIDoorInteract;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.Vec3d;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.gen.Accessor;
import org.spongepowered.asm.mixin.injection.At;
import org.valkyrienskies.core.api.ships.Ship;

/** Villagers open doors on ships and zombies break them. VS2 doesn't have this. */
@Mixin(EntityAIDoorInteract.class)
public abstract class EntityAIDoorInteractMixin {

    @Accessor("entity") abstract EntityLiving vs2port$getEntity();
    @Accessor("doorPosition") abstract BlockPos vs2port$getDoor();
    @Accessor("doorPosition") abstract void vs2port$setDoor(BlockPos pos);

    /** From then on, the door is the one among the ship's blocks. */
    @WrapOperation(method = "shouldExecute", at = @At(value = "INVOKE", target = "Lnet/minecraft/entity/ai/EntityAIDoorInteract;getBlockDoor(Lnet/minecraft/util/math/BlockPos;)Lnet/minecraft/block/BlockDoor;"))
    private BlockDoor vs2port$doorOnShip(EntityAIDoorInteract self, BlockPos pos, Operation<BlockDoor> original) {
        BlockDoor own = original.call(self, pos);
        if (own != null) return own;
        var world = vs2port$getEntity().world;
        BlockPos onShip = ShipPaths.shipBlock(world, pos, there -> world.getBlockState(there).getBlock() instanceof BlockDoor && world.getBlockState(there).getMaterial() == Material.WOOD);
        if (onShip == null) return null;
        vs2port$setDoor(onShip);
        return original.call(self, onShip);
    }

    @WrapOperation(method = {"startExecuting", "updateTask"}, at = @At(value = "FIELD", target = "Lnet/minecraft/entity/EntityLiving;posX:D"))
    private double vs2port$xOnShip(EntityLiving entity, Operation<Double> original) {
        Vec3d at = vs2port$whereOnShip(entity);
        return at == null ? original.call(entity) : vs2port$round(vs2port$getDoor().getX(), at.x);
    }

    @WrapOperation(method = {"startExecuting", "updateTask"}, at = @At(value = "FIELD", target = "Lnet/minecraft/entity/EntityLiving;posZ:D"))
    private double vs2port$zOnShip(EntityLiving entity, Operation<Double> original) {
        Vec3d at = vs2port$whereOnShip(entity);
        return at == null ? original.call(entity) : vs2port$round(vs2port$getDoor().getZ(), at.z);
    }

    private Vec3d vs2port$whereOnShip(EntityLiving entity) {
        Ship ship = Ships.owning(entity.world, vs2port$getDoor());
        return ship == null ? null : Ships.transform(ship.getWorldToShip(), entity.getPositionVector());
    }

    /** The game subtracts this from the door's place as a float, which is off by up to two blocks where ship blocks are kept. */
    private static double vs2port$round(int door, double at) { return (double) ((float) door + 0.5F) - (door + 0.5 - at); }
}
