package com.multickworld.net;

import com.multickworld.social.Presence;
import com.multickworld.text.Messages;
import com.multickworld.world.WorldManager;
import io.netty.channel.ChannelFuture;
import io.netty.channel.ChannelFutureListener;
import java.util.HashMap;
import java.util.HashSet;
import java.util.Map;
import java.util.Set;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.RejectedExecutionException;
import java.util.concurrent.atomic.AtomicBoolean;
import java.util.function.Consumer;
import net.minecraft.network.Connection;
import net.minecraft.network.chat.Component;
//? if >=1.20.5 {
import net.minecraft.network.protocol.configuration.ConfigurationProtocols;
//?}
//? if >=1.20.2 {
import net.minecraft.network.protocol.configuration.ServerboundFinishConfigurationPacket;
//?} else {
/*import com.mojang.authlib.GameProfile;
import com.multickworld.text.ClientLanguage;
import net.minecraft.network.protocol.game.ClientboundDisconnectPacket;
*///?}
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerPlayer;
//? if >=1.20.2 {
import net.minecraft.server.network.CommonListenerCookie;
import net.minecraft.server.network.ServerConfigurationPacketListenerImpl;
//?}
import net.minecraft.server.network.ServerConnectionListener;
import net.minecraft.server.network.ServerGamePacketListenerImpl;

/** Moves a player's live connection from one server to another (D3). */
public final class Handoff {
    //? if >=1.19 {
    private static final Component SHUTDOWN = Component.translatable("multiplayer.disconnect.server_shutdown");
    //?} else {
    /*private static final Component SHUTDOWN = new net.minecraft.network.chat.TranslatableComponent("multiplayer.disconnect.server_shutdown");
    *///?}
    private static final Map<MinecraftServer, Set<Queued>> QUEUED = new HashMap<>();

    //? if <1.20.2 {
    /*record CommonListenerCookie(GameProfile profile, CompletableFuture<MinecraftServer> opening) { }
    *///?}

    /** Mixin linkage for starting a move on the play listener. */
    public interface PlayListener {
        /** Mixin linkage for storing the move before switching protocols. */
        CompletableFuture<Void> multickworld$moveTo(MinecraftServer destination, Consumer<ServerPlayer> arrival);
        //? if <1.19 {
        /*boolean multickworld$moving();
        *///?}
    }

    private Handoff() {
    }

    /** Whether {@code player} is connected and not already moving. Call on the player's server thread. */
    public static boolean canMove(ServerPlayer player) {
        //? if >=1.19 {
        return player.connection.isAcceptingMessages();
        //?} else {
        /*return player.connection.connection.isConnected() && !((PlayListener) player.connection).multickworld$moving();
        *///?}
    }

    /** Settles a move once. A future would not do: whoever completes it second can still run its dependents. */
    private record Arrival(Consumer<ServerPlayer> settle, ChannelFuture closed, AtomicBoolean settled)
            implements Consumer<ServerPlayer>, ChannelFutureListener {
        @Override public void accept(ServerPlayer player) {
            if (!settled.compareAndSet(false, true)) return;
            // The connection outlives the move; the listener would keep what the move refers to reachable.
            closed.removeListener(this);
            settle.accept(player);
        }

        @Override public void operationComplete(ChannelFuture channel) {
            accept(null);
        }
    }

    /**
     * Starts moving {@code player} to {@code destination} on the same connection. Call on the player's
     * current server thread; {@code destination} is running and is not that server. The destination places
     * the player at their saved position in that world, or at its spawn on a first visit (D18).
     *
     * @param arrival null, or called once: on the destination thread with the placed player, or on any thread
     *                with null once the player cannot arrive there; requires {@link #canMove}
     * @return completes on the source thread once the connection has left the source server or disconnected
     */
    public static CompletableFuture<Void> move(ServerPlayer player, MinecraftServer destination, Consumer<ServerPlayer> arrival) {
        if (arrival != null) {
            var closed = player.connection.connection.channel.closeFuture();
            var once = new Arrival(arrival, closed, new AtomicBoolean());
            closed.addListener(once);
            arrival = once;
        }
        //? if >=1.20.2 {
        if (!player.connection.isAcceptingMessages()) return CompletableFuture.completedFuture(null);
        //?}
        return ((PlayListener) player.connection).multickworld$moveTo(destination, arrival);
    }

    /** Mixin linkage for handing off a connection after detaching from the source. */
    //? if >=1.20.2 {
    public static void claimAfterMove(MinecraftServer destination, Connection connection, CommonListenerCookie cookie,
            Consumer<ServerPlayer> arrival) {
    //?} else {
    /*public static void claimAfterMove(MinecraftServer destination, Connection connection, GameProfile profile,
            Consumer<ServerPlayer> arrival) {
        var cookie = new CommonListenerCookie(profile, null);
    *///?}
        WorldManager worlds = WorldManager.get();
        claim(destination, connection, cookie, arrival, () -> {
            if (arrival != null) arrival.accept(null);
            if (destination == worlds.main()) closeUnclaimed(connection);
            else claimMain(worlds.main(), connection, cookie,
                    player -> notifyPlayer(player, "multickworld.world.no_longer_running", worlds.nameOf(destination)));
        });
    }

    static void notifyPlayer(ServerPlayer player, String key, com.multickworld.world.WorldName world) {
        Messages.message(Messages.language(player), key, world).ifPresent(line -> {
            //? if >=1.19 {
            player.sendSystemMessage(line);
            //?} else {
            /*player.sendMessage(line, net.minecraft.Util.NIL_UUID);
            *///?}
        });
    }

    static void claimMain(MinecraftServer main, Connection connection, CommonListenerCookie cookie, Consumer<ServerPlayer> message) {
        claim(main, connection, cookie, message, () -> closeUnclaimed(connection));
    }

    static void claim(MinecraftServer server, Connection connection, CommonListenerCookie cookie, Consumer<ServerPlayer> message, Runnable rejected) {
        queue(server, new Claim(server, connection, cookie, message, rejected), rejected);
    }

    private static void closeUnclaimed(Connection connection) {
        connection.disconnect(SHUTDOWN);
        forgetUnclaimed(connection);
    }

    private static void forgetUnclaimed(Connection connection) {
        //? if >=1.20.2 {
        if (connection.getPacketListener() instanceof ServerGamePacketListenerImpl play) {
            Presence.disconnected(connection, play.server);
        }
        //?} else {
        /*Presence.disconnected(connection, connection.getPacketListener() instanceof ServerGamePacketListenerImpl play
                ? play.server : WorldManager.get().main());
        *///?}
    }

    /** Mixin linkage for closing sockets that will not be ticked again and rejecting the tasks still queued. */
    public static void stopConnections(ServerConnectionListener listener) {
        Set<Queued> tasks;
        synchronized (QUEUED) { tasks = QUEUED.remove(listener.getServer()); }
        if (tasks != null) for (Queued queued : tasks) queued.rejected().run();

        //? if >=1.18 {
        var connections = listener.getConnections();
        //?} else {
        /*var connections = listener.connections;
        *///?}
        synchronized (connections) {
            var iterator = connections.iterator();
            while (iterator.hasNext()) {
                Connection connection = iterator.next();
                // Vanilla saves and disconnects players still in the play roster after stopping the listener.
                //? if <1.19 {
                /*if (connection.getPacketListener() instanceof PlayListener play
                        && play.multickworld$moving() && connection.isConnected()) connection.disconnect(SHUTDOWN);
                *///?} else if <1.20.2 {
                /*if (connection.getPacketListener() instanceof ServerGamePacketListenerImpl play
                        && !play.isAcceptingMessages() && connection.isConnected()) connection.disconnect(SHUTDOWN);
                *///?}
                if (connection.isConnected() && connection.getPacketListener() instanceof ServerGamePacketListenerImpl play
                        && !play.player.isRemoved()) continue;
                iterator.remove();
                connection.disconnect(SHUTDOWN);
                if (!connection.disconnectionHandled) connection.handleDisconnection();
            }
        }
    }

    /**
     * Runs {@code task} on the server thread of {@code server}, or {@code rejected} on any thread if the server stops
     * first. A stopping server rejects while its players are still listed.
     */
    public static void queue(MinecraftServer server, Runnable task, Runnable rejected) {
        new Queued(server, task, rejected).schedule();
    }

    private record Queued(MinecraftServer server, Runnable task, Runnable rejected) implements Runnable {
        private void schedule() {
            boolean accepting;
            synchronized (QUEUED) {
                accepting = server.isRunning() && server.getConnection().running;
                if (accepting) QUEUED.computeIfAbsent(server, ignored -> new HashSet<>()).add(this);
            }
            if (!accepting) {
                rejected.run();
                return;
            }
            try {
                //? if >=1.18 {
                server.executeIfPossible(this);
                //?} else {
                /*WorldManager.executeIfPossible(server, this);
                *///?}
            } catch (RejectedExecutionException stopping) {
                if (take()) rejected.run();
            }
        }

        private boolean take() {
            synchronized (QUEUED) {
                Set<Queued> tasks = QUEUED.get(server);
                if (tasks == null || !tasks.remove(this)) return false;
                if (tasks.isEmpty()) QUEUED.remove(server);
                return true;
            }
        }

        @Override public void run() {
            if (!take()) return;
            // A server can stop after accepting the task, or execute it inline as it stops.
            if (server.isSameThread() && server.isRunning()) task.run();
            else rejected.run();
        }
    }

    private record Claim(MinecraftServer server, Connection connection, CommonListenerCookie cookie,
                         Consumer<ServerPlayer> message, Runnable rejected) implements Runnable {
        @Override public void run() {
            if (!connection.isConnected()) {
                forgetUnclaimed(connection);
                return;
            }
            //? if >=1.20.2 {
            var configuration = message == null ? new ServerConfigurationPacketListenerImpl(server, connection, cookie)
                    : new ServerConfigurationPacketListenerImpl(server, connection, cookie) {
                        @Override public void handleConfigurationFinished(ServerboundFinishConfigurationPacket packet) {
                            super.handleConfigurationFinished(packet);
                            //? if >=1.21.2 {
                            ServerPlayer player = server.getPlayerList().getPlayer(cookie.gameProfile().id());
                            //?} else {
                            /*ServerPlayer player = server.getPlayerList().getPlayer(cookie.gameProfile().getId());
                            *///?}
                            if (player != null && connection.getPacketListener() == player.connection) message.accept(player);
                        }
                    };
            //? if >=1.20.5 {
            connection.setupInboundProtocol(ConfigurationProtocols.SERVERBOUND, configuration);
            //?} else {
            /*connection.setListener(configuration);
            *///?}
            server.getConnection().getConnections().add(connection);
            if (!connection.isConnected()) return;
            configuration.startConfiguration();
            //? if <1.20.5 {
            /*connection.resumeInboundAfterProtocolChange();
            *///?}
            //?} else {
            /*if (!Presence.active(connection)) {
                forgetUnclaimed(connection);
                return;
            }
            var list = server.getPlayerList();
            var profile = cookie.profile();
            var previous = connection.getPacketListener();
            var refusal = list.canPlayerLogin(connection.getRemoteAddress(), profile);
            if (refusal != null && server == WorldManager.get().main() && !(previous instanceof ServerGamePacketListenerImpl)) {
                // Login success has already switched the client to PLAY.
                connection.send(new ClientboundDisconnectPacket(refusal));
                connection.disconnect(refusal);
                forgetUnclaimed(connection);
                return;
            }
            if (refusal != null || list.getPlayer(profile.getId()) != null) {
                rejected.run();
                return;
            }
            if (!Presence.beginPlacement(connection)) {
                forgetUnclaimed(connection);
                return;
            }
            ServerPlayer player;
            try {
                player = new ServerPlayer(server, server.overworld(), profile);
                if (previous instanceof ServerGamePacketListenerImpl old) {
                    ((ClientLanguage) player).multickworld$language(Messages.language(old.player));
                }
                list.placeNewPlayer(connection, player);
                if (previous instanceof ServerGamePacketListenerImpl old) {
                    player.latency = old.player.latency;
                    player.connection.keepAlivePending = old.keepAlivePending;
                    player.connection.keepAliveChallenge = old.keepAliveChallenge;
                    player.connection.keepAliveTime = old.keepAliveTime;
                }
                if (cookie.opening() == null) LoginRouter.placed(server, player);
                if (message != null) message.accept(player);
                *///?}
                //? if <1.18 {
                /*server.getConnection().connections.add(connection);
            } catch (Exception invalidData) {
                com.multickworld.MultickWorld.LOGGER.error("Couldn't place player in world", invalidData);
                *///?} else if <1.20.2 {
                /*server.getConnection().getConnections().add(connection);
            } catch (Exception invalidData) {
                com.mojang.logging.LogUtils.getLogger().error("Couldn't place player in world", invalidData);
                *///?}
                //? if <1.19 {
                /*var reason = new net.minecraft.network.chat.TranslatableComponent("multiplayer.disconnect.invalid_player_data");
                *///?} else if <1.20.2 {
                /*var reason = Component.translatable("multiplayer.disconnect.invalid_player_data");
                *///?}
                //? if <1.20.2 {
                /*connection.send(new ClientboundDisconnectPacket(reason));
                connection.disconnect(reason);
                if (connection.getPacketListener() != previous && list.getPlayer(profile.getId()) != null) {
                    connection.handleDisconnection();
                } else Presence.disconnected(connection, server);
                return;
            } finally {
                Presence.endPlacement(connection);
            }
            connection.channel.eventLoop().execute(() -> Presence.resume(connection, player));
            if (cookie.opening() != null) LoginRouter.moveWhenReady(server, player, cookie);
            *///?}
        }
    }
}
