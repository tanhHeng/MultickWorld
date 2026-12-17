package com.multickworld.compat.carpet;

import carpet.patches.EntityPlayerMPFake;
//? if <1.19 {
/*import carpet.network.CarpetClient;
import net.minecraft.network.protocol.PacketUtils;
import net.minecraft.network.protocol.game.ServerGamePacketListener;
import net.minecraft.network.protocol.game.ServerboundCustomPayloadPacket;
*///?}
//? if >=1.20.2 {
import carpet.CarpetServer;
import net.minecraft.network.chat.Component;
//?}
import com.multickworld.social.Presence;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.server.network.ServerGamePacketListenerImpl;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(ServerGamePacketListenerImpl.class)
abstract class ServerGamePacketListenerMixin {
    @Shadow public ServerPlayer player;

    //? if <1.19 {
    /*// Run before Carpet's cancellable HEAD injection. The thread hop throws past the packet's
    // release(), so Carpet can still copy its data when the owning server replays it.
    @Inject(method = "handleCustomPayload", at = @At("HEAD"), order = 900)
    private void multickworld$dispatchCarpet(ServerboundCustomPayloadPacket packet, CallbackInfo ci) {
        if (CarpetClient.CARPET_CHANNEL.equals(packet.getIdentifier())) {
            PacketUtils.ensureRunningOnSameThread(packet, (ServerGamePacketListener) this, player.getLevel());
        }
    }
    *///?}

    // Carpet calls the play listener directly, bypassing Connection.handleDisconnection.
    @Inject(method = "onDisconnect", at = @At("RETURN"))
    private void multickworld$forgetFake(CallbackInfo ci) {
        if (player instanceof EntityPlayerMPFake) {
            //? if <1.20 {
            /*Presence.disconnected(player.connection.connection, player.server);
            *///?} else {
            Presence.disconnected(player.connection.connection, player.level().getServer());
            //?}
        }
    }

    //? if >=1.20.2 {
    @Inject(method = "switchToConfig", at = @At("HEAD"))
    private void multickworld$logoutBeforeMove(CallbackInfo ci) {
        CarpetServer.onPlayerLoggedOut(player, Component.translatable("disconnect.transfer"));
    }
    //?}
}
