package com.multickworld.net.mixin;

import com.multickworld.net.Handoff;
import com.multickworld.social.Presence;
import java.util.concurrent.CompletableFuture;
import net.minecraft.network.Connection;
//? if >=1.20.5 {
import net.minecraft.network.DisconnectionDetails;
//?}
import net.minecraft.network.chat.Component;
//? if >=1.20.2 {
import net.minecraft.network.protocol.PacketUtils;
import net.minecraft.network.protocol.game.ServerboundConfigurationAcknowledgedPacket;
//?} else {
/*import java.util.HashSet;
import java.util.List;
import java.util.Set;
import java.util.UUID;
import net.minecraft.network.PacketSendListener;
import net.minecraft.network.protocol.Packet;
import net.minecraft.network.protocol.game.ClientboundBossEventPacket;
import net.minecraft.network.protocol.game.ClientboundClearTitlesPacket;
import net.minecraft.network.protocol.game.ClientboundPlayerInfoRemovePacket;
import net.minecraft.network.protocol.game.ClientboundPlayerInfoUpdatePacket;
import net.minecraft.world.BossEvent;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;
*///?}
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerPlayer;
//? if >=1.20.2 {
import net.minecraft.server.network.CommonListenerCookie;
import net.minecraft.server.network.ServerCommonPacketListenerImpl;
//?}
import net.minecraft.server.network.ServerGamePacketListenerImpl;
import net.minecraft.server.players.PlayerList;
//? if >=1.21.2 {
import net.minecraft.util.Util;
//?} else {
/*import net.minecraft.Util;
import net.minecraft.server.TickTask;
*///?}
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.ModifyArg;
import org.spongepowered.asm.mixin.injection.Redirect;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(ServerGamePacketListenerImpl.class)
//? if >=1.20.2 {
abstract class ServerGamePacketListenerMixin extends ServerCommonPacketListenerImpl implements Handoff.PlayListener {
//?} else {
/*abstract class ServerGamePacketListenerMixin implements Handoff.PlayListener, ClientboundBossEventPacket.Handler {
    @Shadow @Final private MinecraftServer server;
    @Shadow @Final private Connection connection;
    @Shadow public abstract void onDisconnect(Component reason);
    @Unique private volatile boolean multickworld$detached;
    @Unique private final Set<UUID> multickworld$bosses = new HashSet<>();
    @Unique private final Set<UUID> multickworld$tab = new HashSet<>();

    @Override public void add(UUID id, Component name, float progress, BossEvent.BossBarColor color,
            BossEvent.BossBarOverlay overlay, boolean dark, boolean music, boolean fog) {
        multickworld$bosses.add(id);
    }

    @Override public void remove(UUID id) { multickworld$bosses.remove(id); }

    @Inject(method = "send(Lnet/minecraft/network/protocol/Packet;Lnet/minecraft/network/PacketSendListener;)V",
            at = @At("HEAD"), cancellable = true)
    private void multickworld$track(Packet<?> packet, PacketSendListener listener, CallbackInfo ci) {
        if (multickworld$detached) ci.cancel();
        else if (packet instanceof ClientboundBossEventPacket boss) boss.dispatch(this);
        else if (packet instanceof ClientboundPlayerInfoRemovePacket removed) multickworld$tab.removeAll(removed.profileIds());
        else if (packet instanceof ClientboundPlayerInfoUpdatePacket update
                && update.actions().contains(ClientboundPlayerInfoUpdatePacket.Action.ADD_PLAYER)) {
            for (var entry : update.entries()) multickworld$tab.add(entry.profileId());
        }
    }

    @Inject(method = "isAcceptingMessages", at = @At("HEAD"), cancellable = true)
    private void multickworld$stopDispatch(CallbackInfoReturnable<Boolean> result) {
        if (multickworld$destination != null) result.setReturnValue(false);
    }

    @Inject(method = "disconnect", at = @At("HEAD"), cancellable = true)
    private void multickworld$ignoreOldDisconnect(Component reason, CallbackInfo ci) {
        if (multickworld$detached) ci.cancel();
    }
*///?}
    @Shadow public ServerPlayer player;
    //? if >=1.20.2 {
    @Shadow public abstract void switchToConfig();
    //?}
    @Unique private volatile MinecraftServer multickworld$destination;
    @Unique private CompletableFuture<Void> multickworld$moved;
    @Unique private long multickworld$deadline;

    //? if >=1.20.2 {
    private ServerGamePacketListenerMixin(MinecraftServer server, Connection connection, CommonListenerCookie cookie) {
        super(server, connection, cookie);
    }
    //?}

    @Override
    public CompletableFuture<Void> multickworld$moveTo(MinecraftServer destination) {
        //? if <1.20.2 {
        /*if (multickworld$moved != null) return multickworld$moved;
        if (!connection.isConnected()) return CompletableFuture.completedFuture(null);
        *///?}
        multickworld$destination = destination;
        multickworld$moved = new CompletableFuture<>();
        multickworld$deadline = Util.getMillis() + 15_000;
        //? if >=1.20.2 {
        switchToConfig();
        //?} else {
        /*connection.channel.eventLoop().execute(() -> {
            connection.setReadOnly();
            server.tell(new TickTask(server.getTickCount(), this::multickworld$detach));
        });
        *///?}
        return multickworld$moved;
    }

    //? if >=1.20.2 {
    @Inject(method = "handleConfigurationAcknowledged", at = @At("HEAD"), cancellable = true)
    private void multickworld$handoff(ServerboundConfigurationAcknowledgedPacket packet, CallbackInfo ci) {
        MinecraftServer destination = multickworld$destination;
        if (destination == null) return;
        //? if <1.20.5 {
        /*connection.suspendInboundAfterProtocolChange();
        *///?}
        //? if >=1.21.2 {
        PacketUtils.ensureRunningOnSameThread(packet, (ServerGamePacketListenerImpl) (Object) this, server.packetProcessor());
        //?} else {
        /*PacketUtils.ensureRunningOnSameThread(packet, (ServerGamePacketListenerImpl) (Object) this, server);
        *///?}
        ci.cancel();
    //?} else {
    /*@Unique
    private void multickworld$detach() {
        if (!Presence.active(connection) || connection.getPacketListener() != (Object) this) return;
        MinecraftServer destination = multickworld$destination;
    *///?}
        if (Util.getMillis() >= multickworld$deadline) {
            multickworld$timeout();
            return;
        }
        //? if >=1.20.2 {
        var cookie = createCookie(player.clientInformation());
        //?} else {
        /*if (player.containerMenu != player.inventoryMenu) player.closeContainer();
        connection.send(new ClientboundClearTitlesPacket(true));
        connection.send(new ClientboundPlayerInfoRemovePacket(List.copyOf(multickworld$tab)));
        for (var id : multickworld$bosses) connection.send(ClientboundBossEventPacket.createRemovePacket(id));
        multickworld$detached = true;
        *///?}
        server.getConnection().getConnections().remove(connection);
        try {
            //? if >=1.20.2 {
            Handoff.claimAfterMove(destination, connection, cookie);
            //?} else {
            /*onDisconnect(Component.translatable("disconnect.transfer"));
            Presence.moving(connection);
            Handoff.claimAfterMove(destination, connection, player.getGameProfile());
        } catch (RuntimeException failure) {
            connection.disconnect(Component.translatable("multiplayer.disconnect.invalid_player_data"));
            Presence.disconnected(connection, server);
            throw failure;
            *///?}
        } finally {
            multickworld$moved.complete(null);
        }
    }

    @Inject(method = "tick", at = @At("HEAD"), cancellable = true)
    private void multickworld$stopPlayTicks(CallbackInfo ci) {
        if (multickworld$destination == null) return;
        ci.cancel();
        if (Util.getMillis() >= multickworld$deadline) {
            // Close after Connection.tick, so the list removes the socket before dispatching onDisconnect.
            //? if >=1.21.2 {
            server.schedule(server.wrapRunnable(this::multickworld$timeout));
            //?} else {
            /*server.tell(new TickTask(server.getTickCount(), this::multickworld$timeout));
            *///?}
        }
    }

    @Unique
    private void multickworld$timeout() {
        connection.disconnect(Component.translatable("disconnect.timeout"));
    }

    //? if >=1.20.2 {
    @Redirect(method = "removePlayerFromWorld", at = @At(value = "INVOKE",
    //?} else {
    /*@Redirect(method = "onDisconnect", at = @At(value = "INVOKE",
    *///?}
            target = "Lnet/minecraft/server/players/PlayerList;broadcastSystemMessage(Lnet/minecraft/network/chat/Component;Z)V"))
    private void multickworld$captureLeave(PlayerList list, Component message, boolean overlay) {
        Presence.rememberLeave(connection, message);
    }

    //? if >=1.20.2 {
    @Inject(method = "switchToConfig", at = @At(value = "INVOKE", shift = At.Shift.AFTER,
            target = "Lnet/minecraft/server/network/ServerGamePacketListenerImpl;removePlayerFromWorld()V"))
    private void multickworld$markInTransit(CallbackInfo ci) {
        Presence.moving(connection);
    }

    @Inject(method = "removePlayerFromWorld", at = @At("HEAD"), cancellable = true)
    private void multickworld$removeOnlyOnce(CallbackInfo ci) {
        if (multickworld$destination != null && player.isRemoved()) ci.cancel();
    }
    //?}

    @Inject(method = "onDisconnect", at = @At("RETURN"))
    //? if >=1.20.5 {
    private void multickworld$finishDisconnectedMove(DisconnectionDetails details, CallbackInfo ci) {
    //?} else {
    /*private void multickworld$finishDisconnectedMove(Component reason, CallbackInfo ci) {
    *///?}
        //? if <1.20.2 {
        /*if (multickworld$detached) return;
        *///?}
        if (multickworld$moved != null) multickworld$moved.complete(null);
    }

    //? if >=1.20.5 {
    @ModifyArg(method = "tryHandleChat", at = @At(value = "INVOKE",
            target = "Lnet/minecraft/server/MinecraftServer;execute(Ljava/lang/Runnable;)V"))
    //?} else {
    /*@ModifyArg(method = {"handleChat", "handleChatCommand"}, at = @At(value = "INVOKE",
            target = "Lnet/minecraft/server/MinecraftServer;submit(Ljava/lang/Runnable;)Ljava/util/concurrent/CompletableFuture;"))
    *///?}
    private Runnable multickworld$discardOldChatAndCommands(Runnable task) {
        return () -> {
            if (multickworld$destination == null) task.run();
        };
    }
}
