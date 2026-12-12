package com.multickworld.net.mixin;

import com.multickworld.net.LoginRouter;
import com.mojang.authlib.GameProfile;
import java.util.Objects;
import java.util.UUID;
import net.minecraft.network.Connection;
import net.minecraft.network.protocol.login.ServerboundLoginAcknowledgedPacket;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.network.CommonListenerCookie;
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
    @Shadow @Final private boolean transferred;
    @Shadow private GameProfile authenticatedProfile;
    @Shadow private volatile ServerLoginPacketListenerImpl.State state;

    @Inject(method = "handleLoginAcknowledgement", at = @At(value = "INVOKE", shift = At.Shift.AFTER,
            target = "Lnet/minecraft/network/Connection;setupOutboundProtocol(Lnet/minecraft/network/ProtocolInfo;)V"), cancellable = true)
    private void multickworld$routeLogin(ServerboundLoginAcknowledgedPacket packet, CallbackInfo ci) {
        ci.cancel();
        state = ServerLoginPacketListenerImpl.State.ACCEPTED;
        LoginRouter.route(server, connection, CommonListenerCookie.createInitial(Objects.requireNonNull(authenticatedProfile), transferred));
    }

    @Inject(method = "tick", at = @At("HEAD"), cancellable = true)
    private void multickworld$waitInConfiguration(CallbackInfo ci) {
        if (state == ServerLoginPacketListenerImpl.State.ACCEPTED) ci.cancel();
    }

    @Redirect(method = "verifyLoginAndFinishConnectionSetup", at = @At(value = "INVOKE",
            target = "Lnet/minecraft/server/players/PlayerList;disconnectAllPlayersWithProfile(Ljava/util/UUID;)Z"))
    private boolean multickworld$disconnectDuplicate(PlayerList players, UUID id) {
        boolean inMain = players.disconnectAllPlayersWithProfile(id);
        return LoginRouter.disconnectChildDuplicate(server, id) || inMain;
    }

    @Inject(method = "isPlayerAlreadyInWorld", at = @At("RETURN"), cancellable = true)
    private void multickworld$waitForDuplicate(GameProfile profile, CallbackInfoReturnable<Boolean> result) {
        if (LoginRouter.isOnline(profile.id())) result.setReturnValue(true);
    }
}
