package com.multickworld.compat.carpet;

import carpet.patches.EntityPlayerMPFake;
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
