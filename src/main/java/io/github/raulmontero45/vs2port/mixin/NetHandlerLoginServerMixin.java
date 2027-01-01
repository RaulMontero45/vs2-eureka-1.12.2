package io.github.raulmontero45.vs2port.mixin;

import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import net.minecraft.network.NetworkManager;
import net.minecraft.network.Packet;
import net.minecraft.server.network.NetHandlerLoginServer;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

/**
 * The game only queues the last packet of the login for the network thread, and goes on. That thread is slow when the first player joins, because
 * it still loads classes, and then the connection can already be in the playing state, which doesn't know this packet: the player is sent away
 * with "Can't serialize unregistered packet". So wait until it is sent.
 */
@Mixin(NetHandlerLoginServer.class)
public abstract class NetHandlerLoginServerMixin {

    private static final long MAX_WAIT_MILLIS = 5000;

    @WrapOperation(method = "tryAcceptPlayer", at = @At(value = "INVOKE", target = "Lnet/minecraft/network/NetworkManager;sendPacket(Lnet/minecraft/network/Packet;)V"))
    private void vs2port$loginFirst(NetworkManager connection, Packet<?> success, Operation<Void> original) {
        // For a test of exactly this
        int slow = Integer.getInteger("vs2port.test.slowLogin", 0);
        if (slow > 0) connection.channel().eventLoop().execute(() -> {
            try { Thread.sleep(slow); } catch (InterruptedException e) { Thread.currentThread().interrupt(); }
        });
        original.call(connection, success);
        if (connection.channel().eventLoop().inEventLoop() || Boolean.getBoolean("vs2port.test.noLoginFix")) return;
        connection.channel().eventLoop().submit(() -> { }).awaitUninterruptibly(MAX_WAIT_MILLIS);
    }
}
