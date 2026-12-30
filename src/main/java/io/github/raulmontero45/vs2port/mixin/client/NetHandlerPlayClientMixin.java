package io.github.raulmontero45.vs2port.mixin.client;

import net.minecraft.entity.Entity;
import io.github.raulmontero45.vs2port.ship.ShipyardEntities;
import io.github.raulmontero45.vs2port.CoreManager;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import net.minecraft.network.play.server.SPacketUnloadChunk;
import net.minecraft.world.World;
import net.minecraft.client.Minecraft;
import io.github.raulmontero45.vs2port.client.ShipClient;
import io.github.raulmontero45.vs2port.client.SeamlessChunksManager;
import net.minecraft.client.network.NetHandlerPlayClient;
import net.minecraft.network.play.server.SPacketBlockChange;
import net.minecraft.network.play.server.SPacketChunkData;
import net.minecraft.network.play.server.SPacketMultiBlockChange;
import net.minecraft.network.play.server.SPacketUpdateTileEntity;
import net.minecraft.util.math.BlockPos;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** Lets block changes wait while a ship is being made. From VS2's seamless_copy, plus the contents of blocks, which are separate packets here. */
@Mixin(NetHandlerPlayClient.class)
public abstract class NetHandlerPlayClientMixin {

    @Unique private static final String VS2PORT$ON_THREAD = "Lnet/minecraft/network/PacketThreadUtil;checkThreadAndEnqueue(Lnet/minecraft/network/Packet;Lnet/minecraft/network/INetHandler;Lnet/minecraft/util/IThreadListener;)V";

    @Inject(method = "handleChunkData", at = @At(value = "INVOKE", target = VS2PORT$ON_THREAD, shift = At.Shift.AFTER), cancellable = true)
    private void vs2port$waitWithChunk(SPacketChunkData packet, CallbackInfo ci) {
        if (SeamlessChunksManager.queue(packet.getChunkX(), packet.getChunkZ(), packet)) ci.cancel();
    }

    @Inject(method = "handleChunkData", at = @At("RETURN"))
    private void vs2port$chunkArrived(SPacketChunkData packet, CallbackInfo ci) {
        World world = Minecraft.getMinecraft().world;
        if (world != null && Minecraft.getMinecraft().isCallingFromMinecraftThread()) ShipClient.chunkArrived(world.getChunk(packet.getChunkX(), packet.getChunkZ()));
    }

    @Inject(method = "processChunkUnload", at = @At("RETURN"))
    private void vs2port$chunkLeft(SPacketUnloadChunk packet, CallbackInfo ci) {
        if (Minecraft.getMinecraft().isCallingFromMinecraftThread()) ShipClient.chunkLeft(packet.getX(), packet.getZ());
    }

    @Inject(method = "handleMultiBlockChange", at = @At(value = "INVOKE", target = VS2PORT$ON_THREAD, shift = At.Shift.AFTER), cancellable = true)
    private void vs2port$waitWithBlocks(SPacketMultiBlockChange packet, CallbackInfo ci) {
        if (packet.getChangedBlocks().length == 0) return;
        BlockPos pos = packet.getChangedBlocks()[0].getPos();
        if (SeamlessChunksManager.queue(pos.getX() >> 4, pos.getZ() >> 4, packet)) ci.cancel();
    }

    @Inject(method = "handleBlockChange", at = @At(value = "INVOKE", target = VS2PORT$ON_THREAD, shift = At.Shift.AFTER), cancellable = true)
    private void vs2port$waitWithBlock(SPacketBlockChange packet, CallbackInfo ci) {
        if (SeamlessChunksManager.queue(packet.getBlockPosition().getX() >> 4, packet.getBlockPosition().getZ() >> 4, packet)) ci.cancel();
    }

    @Inject(method = "handleUpdateTileEntity", at = @At(value = "INVOKE", target = VS2PORT$ON_THREAD, shift = At.Shift.AFTER), cancellable = true)
    private void vs2port$waitWithContents(SPacketUpdateTileEntity packet, CallbackInfo ci) {
        if (SeamlessChunksManager.queue(packet.getPos().getX() >> 4, packet.getPos().getZ() >> 4, packet)) ci.cancel();
    }

    /** Something moved onto a ship or off it. The game would let it glide there, all the way from where ship blocks are kept. */
    @WrapOperation(method = "handleEntityTeleport", at = @At(value = "INVOKE", target = "Lnet/minecraft/entity/Entity;setPositionAndRotationDirect(DDDFFIZ)V"))
    private void vs2port$switchAtOnce(Entity entity, double x, double y, double z, float yaw, float pitch, int steps, boolean teleport, Operation<Void> original) {
        if (ShipyardEntities.isThere(entity) != CoreManager.isShipyard((int) Math.floor(x) >> 4, (int) Math.floor(z) >> 4)) entity.setLocationAndAngles(x, y, z, yaw, pitch);
        original.call(entity, x, y, z, yaw, pitch, steps, teleport);
    }

    /**
     * While someone rides, the server only tells where they look. The game would still pull them to where they were before they sat
     * down, and there they push others away. Newer versions let them stay where they are.
     */
    @WrapOperation(method = "handleEntityMovement", at = @At(value = "INVOKE", target = "Lnet/minecraft/entity/Entity;setPositionAndRotationDirect(DDDFFIZ)V"))
    private void vs2port$stayOnSeat(Entity entity, double x, double y, double z, float yaw, float pitch, int steps, boolean teleport, Operation<Void> original) {
        if (entity.isRiding()) original.call(entity, entity.posX, entity.posY, entity.posZ, yaw, pitch, steps, teleport);
        else original.call(entity, x, y, z, yaw, pitch, steps, teleport);
    }
}
