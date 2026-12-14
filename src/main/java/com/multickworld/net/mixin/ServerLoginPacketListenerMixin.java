package com.multickworld.net.mixin;

import com.multickworld.net.LoginRouter;
import com.mojang.authlib.GameProfile;
import com.multickworld.social.Presence;
import java.util.Objects;
//? if >=1.21.2 {
import java.util.UUID;
//?}
import net.minecraft.network.Connection;
//? if >=1.20.2 {
import net.minecraft.network.protocol.login.ServerboundLoginAcknowledgedPacket;
//?}
import net.minecraft.server.MinecraftServer;
//? if >=1.20.2 {
import net.minecraft.server.network.CommonListenerCookie;
//?} else {
/*import net.minecraft.network.PacketSendListener;
import net.minecraft.network.protocol.login.ClientboundGameProfilePacket;
import net.minecraft.network.protocol.login.ClientboundLoginCompressionPacket;
import org.spongepowered.asm.mixin.Unique;
*///?}
import net.minecraft.server.network.ServerLoginPacketListenerImpl;
import net.minecraft.server.players.PlayerList;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.Redirect;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Mixin(ServerLoginPacketListenerImpl.class)
abstract class ServerLoginPacketListenerMixin {
    @Shadow @Final private MinecraftServer server;
    @Shadow @Final private Connection connection;
    //? if >=1.20.5 {
    @Shadow @Final private boolean transferred;
    //?}
    //? if >=1.20.2 {
    @Shadow private GameProfile authenticatedProfile;
    @Shadow private volatile ServerLoginPacketListenerImpl.State state;

    //? if >=1.20.5 {
    @Inject(method = "handleLoginAcknowledgement", at = @At(value = "INVOKE", shift = At.Shift.AFTER,
            target = "Lnet/minecraft/network/Connection;setupOutboundProtocol(Lnet/minecraft/network/ProtocolInfo;)V"), cancellable = true)
    //?} else {
    /*@Inject(method = "handleLoginAcknowledgement", at = @At(value = "INVOKE",
            target = "Lnet/minecraft/server/network/CommonListenerCookie;createInitial(Lcom/mojang/authlib/GameProfile;)Lnet/minecraft/server/network/CommonListenerCookie;"), cancellable = true)
    *///?}
    private void multickworld$routeLogin(ServerboundLoginAcknowledgedPacket packet, CallbackInfo ci) {
        ci.cancel();
        //? if <1.20.5 {
        /*connection.suspendInboundAfterProtocolChange();
        *///?}
        state = ServerLoginPacketListenerImpl.State.ACCEPTED;
        //? if >=1.20.5 {
        LoginRouter.route(server, connection, CommonListenerCookie.createInitial(Objects.requireNonNull(authenticatedProfile), transferred));
        //?} else {
        /*LoginRouter.route(server, connection, CommonListenerCookie.createInitial(Objects.requireNonNull(authenticatedProfile)));
        *///?}
    }

    @Inject(method = "tick", at = @At("HEAD"), cancellable = true)
    private void multickworld$waitInConfiguration(CallbackInfo ci) {
        if (state == ServerLoginPacketListenerImpl.State.ACCEPTED) ci.cancel();
    }

    @Redirect(method = "verifyLoginAndFinishConnectionSetup", at = @At(value = "INVOKE",
    //? if >=1.21.2 {
            target = "Lnet/minecraft/server/players/PlayerList;disconnectAllPlayersWithProfile(Ljava/util/UUID;)Z"))
    private boolean multickworld$disconnectDuplicate(PlayerList players, UUID id) {
        return Presence.disconnectDuplicates(id);
    //?} else {
            /*target = "Lnet/minecraft/server/players/PlayerList;disconnectAllPlayersWithProfile(Lcom/mojang/authlib/GameProfile;)Z"))
    private boolean multickworld$disconnectDuplicate(PlayerList players, GameProfile profile) {
        return Presence.disconnectDuplicates(profile.getId());
    *///?}
    }

    @Inject(method = "isPlayerAlreadyInWorld", at = @At("HEAD"), cancellable = true)
    private void multickworld$waitForDuplicate(GameProfile profile, CallbackInfoReturnable<Boolean> result) {
        //? if >=1.21.2 {
        result.setReturnValue(Presence.isOnline(profile.id()));
        //?} else {
        /*result.setReturnValue(Presence.isOnline(profile.getId()));
        *///?}
    }
    //?} else {
    /*@Shadow private GameProfile gameProfile;
    @Unique private boolean multickworld$waiting;

    @Inject(method = "handleAcceptedLogin", at = @At(value = "INVOKE", ordinal = 0,
            target = "Lnet/minecraft/server/MinecraftServer;getCompressionThreshold()I"), cancellable = true)
    private void multickworld$admitted(CallbackInfo ci) {
        ci.cancel();
        multickworld$waiting = true;
        Presence.disconnectDuplicates(gameProfile.getId());
    }

    @Inject(method = "tick", at = @At("RETURN"))
    private void multickworld$accept(CallbackInfo ci) {
        if (!multickworld$waiting || Presence.isOnline(gameProfile.getId()) || !connection.isConnected()) return;
        multickworld$waiting = false;
        connection.setReadOnly();
        int threshold = server.getCompressionThreshold();
        if (threshold >= 0 && !connection.isMemoryConnection()) {
            connection.send(new ClientboundLoginCompressionPacket(threshold),
                    PacketSendListener.thenRun(() -> connection.setupCompression(threshold, true)));
        }
        connection.send(new ClientboundGameProfilePacket(gameProfile));
        Presence.reserve(connection, gameProfile.getId());
        // The connection list is still being iterated by ServerConnectionListener.tick.
        server.tell(new net.minecraft.server.TickTask(server.getTickCount(),
                () -> LoginRouter.route(server, connection, gameProfile)));
    }
    *///?}
}
