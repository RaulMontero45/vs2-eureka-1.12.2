package io.github.raulmontero45.vs2port.mixin;

import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import io.github.raulmontero45.vs2port.ship.Ships;
import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.tileentity.TileEntity;
import net.minecraft.tileentity.TileEntityEnchantmentTable;
import net.minecraft.util.math.Vec3d;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.valkyrienskies.core.api.ships.Ship;

/** The book looks at the player. From VS2's class for the same block. */
@Mixin(TileEntityEnchantmentTable.class)
public abstract class TileEntityEnchantmentTableMixin {

    @WrapOperation(method = "update", at = @At(value = "FIELD", target = "Lnet/minecraft/entity/player/EntityPlayer;posX:D"))
    private double vs2port$playerX(EntityPlayer player, Operation<Double> original) { return vs2port$seenFromShip(player).x; }

    @WrapOperation(method = "update", at = @At(value = "FIELD", target = "Lnet/minecraft/entity/player/EntityPlayer;posZ:D"))
    private double vs2port$playerZ(EntityPlayer player, Operation<Double> original) { return vs2port$seenFromShip(player).z; }

    @Unique
    private Vec3d vs2port$seenFromShip(EntityPlayer player) {
        Ship ship = Ships.owning(player.world, ((TileEntity) (Object) this).getPos());
        return ship == null ? player.getPositionVector() : Ships.transform(ship.getWorldToShip(), player.getPositionVector());
    }
}
