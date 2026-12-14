package com.multickworld.social.mixin;

import com.multickworld.social.Presence;
import io.netty.channel.ChannelHandlerContext;
import net.minecraft.network.Connection;
import net.minecraft.server.network.ServerCommonPacketListenerImpl;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(Connection.class)
abstract class ConnectionMixin {
    @Inject(method = "handleDisconnection", at = @At(value = "INVOKE", shift = At.Shift.AFTER,
            //? if >=1.20.5 {
            target = "Lnet/minecraft/network/PacketListener;onDisconnect(Lnet/minecraft/network/DisconnectionDetails;)V"))
            //?} else {
            /*target = "Lnet/minecraft/network/PacketListener;onDisconnect(Lnet/minecraft/network/chat/Component;)V"))
            *///?}
    private void multickworld$forgetDisconnected(CallbackInfo ci) {
        Connection connection = (Connection) (Object) this;
        if (connection.getPacketListener() instanceof ServerCommonPacketListenerImpl listener) {
            Presence.disconnected(connection, listener.server);
        }
    }

    @Inject(method = "channelInactive", at = @At("RETURN"))
    private void multickworld$forgetAfterShutdown(ChannelHandlerContext context, CallbackInfo ci) {
        Connection connection = (Connection) (Object) this;
        // Vanilla shutdown can close play sockets after it stops ticking the connection list.
        if (connection.getPacketListener() instanceof ServerCommonPacketListenerImpl listener
                && (!listener.server.isRunning() || !listener.server.getConnection().running)) {
            Presence.disconnected(connection, listener.server);
        }
    }
}
