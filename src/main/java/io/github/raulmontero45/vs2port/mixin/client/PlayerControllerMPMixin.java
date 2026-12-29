package io.github.raulmontero45.vs2port.mixin.client;

import com.llamalad7.mixinextras.injector.wrapmethod.WrapMethod;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import io.github.raulmontero45.vs2port.ship.Ships;
import io.github.raulmontero45.vs2port.ship.ShipyardEntities;
import net.minecraft.client.multiplayer.PlayerControllerMP;
import net.minecraft.entity.Entity;
import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.util.EnumActionResult;
import net.minecraft.util.EnumHand;
import net.minecraft.util.math.RayTraceResult;
import org.spongepowered.asm.mixin.Mixin;
import org.valkyrienskies.core.api.ships.Ship;

/** Which part of an armor stand on a ship the player clicks. */
@Mixin(PlayerControllerMP.class)
public abstract class PlayerControllerMPMixin {

    @WrapMethod(method = "interactWithEntity(Lnet/minecraft/entity/player/EntityPlayer;Lnet/minecraft/entity/Entity;Lnet/minecraft/util/math/RayTraceResult;Lnet/minecraft/util/EnumHand;)Lnet/minecraft/util/EnumActionResult;")
    private EnumActionResult vs2port$clickOnShip(EntityPlayer player, Entity target, RayTraceResult hit, EnumHand hand, Operation<EnumActionResult> original) {
        Ship ship = ShipyardEntities.isThere(target) ? Ships.owning(target.world, target.getPosition()) : null;
        return original.call(player, target, ship == null ? hit : new RayTraceResult(target, Ships.transform(Ships.worldToShip(ship), hit.hitVec)), hand);
    }
}
