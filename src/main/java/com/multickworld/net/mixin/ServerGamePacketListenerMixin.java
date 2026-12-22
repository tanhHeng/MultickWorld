package com.multickworld.net.mixin;

import com.multickworld.net.Handoff;
import com.multickworld.social.Presence;
import java.util.concurrent.CompletableFuture;
import java.util.function.Consumer;
import net.minecraft.network.Connection;
//? if >=1.21 {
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
import net.minecraft.network.protocol.Packet;
import net.minecraft.network.protocol.game.ClientboundBossEventPacket;
import net.minecraft.network.protocol.game.ClientboundClearTitlesPacket;
import net.minecraft.network.protocol.game.ClientboundSetObjectivePacket;
import net.minecraft.network.protocol.game.ClientboundSetPlayerTeamPacket;
*///?}
//? if <1.19 {
/*import net.minecraft.network.protocol.game.ClientboundPlayerInfoPacket;
*///?} else if <1.20.2 {
/*import net.minecraft.network.protocol.game.ClientboundPlayerInfoRemovePacket;
import net.minecraft.network.protocol.game.ClientboundPlayerInfoUpdatePacket;
*///?}
//? if <1.20.2 {
/*import net.minecraft.world.BossEvent;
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

    *///?}
    //? if <1.19 {
    /*@Inject(method = "send(Lnet/minecraft/network/protocol/Packet;Lio/netty/util/concurrent/GenericFutureListener;)V",
            at = @At("HEAD"), cancellable = true)
    private void multickworld$track(Packet<?> packet, io.netty.util.concurrent.GenericFutureListener<?> listener, CallbackInfo ci) {
    *///?} else if <1.20.2 {
    /*@Inject(method = "send(Lnet/minecraft/network/protocol/Packet;Lnet/minecraft/network/PacketSendListener;)V",
            at = @At("HEAD"), cancellable = true)
    private void multickworld$track(Packet<?> packet, net.minecraft.network.PacketSendListener listener, CallbackInfo ci) {
    *///?}
    //? if <1.20.2 {
        /*if (multickworld$detached) ci.cancel();
        else if (packet instanceof ClientboundBossEventPacket boss) boss.dispatch(this);
        *///?}
        //? if <1.19 {
        /*else if (packet instanceof ClientboundPlayerInfoPacket info) {
            if (info.getAction() == ClientboundPlayerInfoPacket.Action.ADD_PLAYER) {
                for (var entry : info.getEntries()) multickworld$tab.add(entry.getProfile().getId());
            } else if (info.getAction() == ClientboundPlayerInfoPacket.Action.REMOVE_PLAYER) {
                for (var entry : info.getEntries()) multickworld$tab.remove(entry.getProfile().getId());
            }
        }
    }

    @Override public boolean multickworld$moving() { return multickworld$destination != null; }

    @Inject(method = "method_31284", at = @At("HEAD"), cancellable = true)
    private void multickworld$discardFilteredText(CallbackInfo ci) {
        if (multickworld$moving()) ci.cancel();
    }
        *///?} else if <1.20.2 {
        /*else if (packet instanceof ClientboundPlayerInfoRemovePacket removed) multickworld$tab.removeAll(removed.profileIds());
        else if (packet instanceof ClientboundPlayerInfoUpdatePacket update
                && update.actions().contains(ClientboundPlayerInfoUpdatePacket.Action.ADD_PLAYER)) {
            for (var entry : update.entries()) multickworld$tab.add(entry.profileId());
        }
    }

    @Inject(method = "isAcceptingMessages", at = @At("HEAD"), cancellable = true)
    private void multickworld$stopDispatch(CallbackInfoReturnable<Boolean> result) {
        if (multickworld$destination != null) result.setReturnValue(false);
    }
        *///?}
        //? if <1.20.2 {
    /*@Inject(method = "disconnect", at = @At("HEAD"), cancellable = true)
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
    @Unique private Consumer<ServerPlayer> multickworld$arrival;
    @Unique private long multickworld$deadline;

    //? if >=1.20.2 {
    private ServerGamePacketListenerMixin(MinecraftServer server, Connection connection, CommonListenerCookie cookie) {
        super(server, connection, cookie);
    }
    //?}

    @Override
    public CompletableFuture<Void> multickworld$moveTo(MinecraftServer destination, Consumer<ServerPlayer> arrival) {
        //? if <1.20.2 {
        /*if (multickworld$moved != null) return multickworld$moved;
        if (!connection.isConnected()) return CompletableFuture.completedFuture(null);
        *///?}
        multickworld$destination = destination;
        multickworld$moved = new CompletableFuture<>();
        multickworld$arrival = arrival;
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
        *///?}
        //? if <1.19 {
        /*connection.send(com.multickworld.social.GlobalTab.remove(multickworld$tab));
        *///?} else if <1.20.2 {
        /*connection.send(new ClientboundPlayerInfoRemovePacket(List.copyOf(multickworld$tab)));
        *///?}
        //? if <1.20.2 {
        /*for (var id : multickworld$bosses) connection.send(ClientboundBossEventPacket.createRemovePacket(id));
        // Clients from 1.20.6 keep the scoreboard across logins and disconnect if an objective is added twice.
        var scoreboard = server.getScoreboard();
        for (var objective : scoreboard.getObjectives()) {
            if (scoreboard.getObjectiveDisplaySlotCount(objective) > 0) {
                connection.send(new ClientboundSetObjectivePacket(objective, ClientboundSetObjectivePacket.METHOD_REMOVE));
            }
        }
        for (var team : scoreboard.getPlayerTeams()) connection.send(ClientboundSetPlayerTeamPacket.createRemovePacket(team));
        multickworld$detached = true;
        *///?}
        //? if >=1.18 {
        server.getConnection().getConnections().remove(connection);
        //?} else {
        /*server.getConnection().connections.remove(connection);
        *///?}
        try {
            //? if >=1.20.2 {
            Handoff.claimAfterMove(destination, connection, cookie, multickworld$arrival);
            //?} else if <1.19 {
            /*onDisconnect(new net.minecraft.network.chat.TranslatableComponent("disconnect.transfer"));
            *///?} else {
            /*onDisconnect(Component.translatable("disconnect.transfer"));
            *///?}
            //? if <1.20.2 {
            /*Presence.moving(connection);
            Handoff.claimAfterMove(destination, connection, player.getGameProfile(), multickworld$arrival);
        } catch (RuntimeException failure) {
            *///?}
            //? if <1.19 {
            /*connection.disconnect(new net.minecraft.network.chat.TranslatableComponent("multiplayer.disconnect.invalid_player_data"));
            *///?} else if <1.20.2 {
            /*connection.disconnect(Component.translatable("multiplayer.disconnect.invalid_player_data"));
            *///?}
            //? if <1.20.2 {
            /*Presence.disconnected(connection, server);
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
        //? if >=1.19 {
        connection.disconnect(Component.translatable("disconnect.timeout"));
        //?} else {
        /*connection.disconnect(new net.minecraft.network.chat.TranslatableComponent("disconnect.timeout"));
        *///?}
    }

    //? if >=1.20.2 {
    @Redirect(method = "removePlayerFromWorld", at = @At(value = "INVOKE",
    //?} else {
    /*@Redirect(method = "onDisconnect", at = @At(value = "INVOKE",
    *///?}
            //? if >=1.19 {
            target = "Lnet/minecraft/server/players/PlayerList;broadcastSystemMessage(Lnet/minecraft/network/chat/Component;Z)V"))
    private void multickworld$captureLeave(PlayerList list, Component message, boolean overlay) {
            //?} else {
            /*target = "Lnet/minecraft/server/players/PlayerList;broadcastMessage(Lnet/minecraft/network/chat/Component;Lnet/minecraft/network/chat/ChatType;Ljava/util/UUID;)V"))
    private void multickworld$captureLeave(PlayerList list, Component message, net.minecraft.network.chat.ChatType type, java.util.UUID sender) {
            *///?}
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
    //? if >=1.21 {
    private void multickworld$finishDisconnectedMove(DisconnectionDetails details, CallbackInfo ci) {
    //?} else {
    /*private void multickworld$finishDisconnectedMove(Component reason, CallbackInfo ci) {
    *///?}
        //? if <1.20.2 {
        /*if (multickworld$detached) return;
        *///?}
        if (multickworld$moved != null) multickworld$moved.complete(null);
    }

    //? if >=1.19 {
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
    //?}
}
