package io.github.raulmontero45.vs2port.mixin;

import com.llamalad7.mixinextras.injector.wrapmethod.WrapMethod;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import io.github.raulmontero45.vs2port.ship.Ships;
import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.item.ItemStack;
import net.minecraft.util.EnumActionResult;
import net.minecraft.util.EnumFacing;
import net.minecraft.util.EnumHand;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.Vec3d;
import net.minecraft.world.World;
import org.joml.Vector3d;
import org.spongepowered.asm.mixin.Mixin;
import org.valkyrienskies.core.api.ships.Ship;

@Mixin(ItemStack.class)
public abstract class ItemStackMixin {

    /** Blocks turn towards the player who places them, so for a moment the player stands where the ship keeps its blocks. */
    @WrapMethod(method = "onItemUse")
    private EnumActionResult vs2port$placeOnShip(EntityPlayer player, World world, BlockPos pos, EnumHand hand, EnumFacing side,
        float hitX, float hitY, float hitZ, Operation<EnumActionResult> original) {
        Ship ship = Ships.owning(world, pos);
        if (ship == null) return original.call(player, world, pos, hand, side, hitX, hitY, hitZ);
        double x = player.posX;
        double y = player.posY;
        double z = player.posZ;
        float yaw = player.rotationYaw;
        float pitch = player.rotationPitch;
        Vec3d at = Ships.transform(ship.getWorldToShip(), new Vec3d(x, y, z));
        Vec3d look = player.getLookVec();
        Vector3d turned = ship.getWorldToShip().transformDirection(new Vector3d(look.x, look.y, look.z)).normalize();
        try {
            player.posX = at.x;
            player.posY = at.y;
            player.posZ = at.z;
            player.rotationYaw = (float) Math.toDegrees(Math.atan2(-turned.x, turned.z));
            player.rotationPitch = (float) -Math.toDegrees(Math.asin(Math.max(-1, Math.min(1, turned.y))));
            return original.call(player, world, pos, hand, side, hitX, hitY, hitZ);
        } finally {
            player.posX = x;
            player.posY = y;
            player.posZ = z;
            player.rotationYaw = yaw;
            player.rotationPitch = pitch;
        }
    }
}
