package com.multickworld.net.mixin;

import com.llamalad7.mixinextras.sugar.Share;
import com.llamalad7.mixinextras.sugar.ref.LocalRef;
import com.multickworld.net.LoginRouter;
import com.multickworld.social.Presence;
import net.minecraft.network.Connection;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
//? if >=1.20.2 {
import net.minecraft.server.network.CommonListenerCookie;
//?} else {
/*import java.util.Optional;
import net.minecraft.network.protocol.Packet;
import net.minecraft.network.protocol.game.ClientboundLoginPacket;
import net.minecraft.network.protocol.game.ClientboundRespawnPacket;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.network.ServerGamePacketListenerImpl;
*///?}
import net.minecraft.server.players.PlayerList;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.Redirect;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(PlayerList.class)
abstract class PlayerListMixin {
    @Redirect(method = "placeNewPlayer", at = @At(value = "INVOKE",
            //? if >=1.19 {
            target = "Lnet/minecraft/server/players/PlayerList;broadcastSystemMessage(Lnet/minecraft/network/chat/Component;Z)V"))
    private void multickworld$captureJoin(PlayerList list, Component message, boolean overlay,
            //?} else {
            /*target = "Lnet/minecraft/server/players/PlayerList;broadcastMessage(Lnet/minecraft/network/chat/Component;Lnet/minecraft/network/chat/ChatType;Ljava/util/UUID;)V"))
    private void multickworld$captureJoin(PlayerList list, Component message, net.minecraft.network.chat.ChatType type, java.util.UUID sender,
            *///?}
            @Share("join") LocalRef<Component> join) {
        join.set(message);
    }

    //? if <1.20.2 {
    /*@Redirect(method = "placeNewPlayer", at = @At(value = "INVOKE", ordinal = 0,
            target = "Lnet/minecraft/server/network/ServerGamePacketListenerImpl;send(Lnet/minecraft/network/protocol/Packet;)V"))
    private void multickworld$recreatePlayer(ServerGamePacketListenerImpl listener, Packet<?> packet) {
        listener.send(packet);
        if (!Presence.transferring(listener.connection)) return;
        var login = (ClientboundLoginPacket) packet;
        *///?}
        //? if <1.18 {
        /*listener.send(new ClientboundRespawnPacket(login.getDimensionType(), login.getDimension(), login.getSeed(),
                login.getGameType(), login.getPreviousGameType(), login.isDebug(), login.isFlat(), false));
        *///?} else if <1.20.2 {
        /*listener.send(new ClientboundRespawnPacket(login.dimensionType(), login.dimension(), login.seed(),
                *///?}
                //? if >=1.18 && <1.19 {
                /*login.gameType(), login.previousGameType(), login.isDebug(), login.isFlat(), false));
                *///?}
        //? if <1.19 {
        /*// These clients copy the previous player's metadata even when keepAllPlayerData is false.
        var player = listener.player;
        listener.send(new net.minecraft.network.protocol.game.ClientboundSetEntityDataPacket(
                player.getId(), player.getEntityData(), true));
                *///?} else if <1.20.2 {
                /*login.gameType(), login.previousGameType(), login.isDebug(), login.isFlat(), (byte) 0,
                *///?}
                //? if >=1.19 && <1.20 {
                /*login.lastDeathLocation()));
                *///?} else if >=1.20 && <1.20.2 {
                /*login.lastDeathLocation(), login.portalCooldown()));
                *///?}
    //? if <1.20.2 {
    /*}

    *///?}
    //? if <1.19 {
    /*@Redirect(method = "placeNewPlayer", at = @At(value = "INVOKE", ordinal = 0,
            target = "Lnet/minecraft/server/MinecraftServer;getResourcePack()Ljava/lang/String;"))
    private String multickworld$initialPack(MinecraftServer server, Connection connection, ServerPlayer player) {
        return Presence.transferring(connection) ? "" : server.getResourcePack();
    }
    *///?} else if <1.20.2 {
    /*@Redirect(method = "placeNewPlayer", at = @At(value = "INVOKE",
            target = "Lnet/minecraft/server/MinecraftServer;getServerResourcePack()Ljava/util/Optional;"))
    private Optional<MinecraftServer.ServerResourcePackInfo> multickworld$initialPack(MinecraftServer server,
            Connection connection, ServerPlayer player) {
        return Presence.transferring(connection) ? Optional.empty() : server.getServerResourcePack();
    }
    *///?}

    @Inject(method = "placeNewPlayer", at = @At("RETURN"))
    //? if >=1.20.2 {
    private void multickworld$recordPlacement(Connection connection, ServerPlayer player, CommonListenerCookie cookie,
    //?} else {
    /*private void multickworld$recordPlacement(Connection connection, ServerPlayer player,
    *///?}
            CallbackInfo ci, @Share("join") LocalRef<Component> join) {
        var server = ((PlayerList) (Object) this).getServer();
        Presence.placed(server, connection, player, join.get());
        //? if >=1.20.2 {
        LoginRouter.placed(server, player);
        //?}
    }
}
