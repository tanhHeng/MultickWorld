package com.multickworld.net;

import com.multickworld.social.Presence;
import com.multickworld.world.WorldManager;
import java.util.HashMap;
import java.util.HashSet;
import java.util.Map;
import java.util.Set;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.RejectedExecutionException;
import net.minecraft.network.Connection;
import net.minecraft.network.chat.Component;
//? if >=1.20.5 {
import net.minecraft.network.protocol.configuration.ConfigurationProtocols;
//?}
import net.minecraft.network.protocol.configuration.ServerboundFinishConfigurationPacket;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.server.network.CommonListenerCookie;
import net.minecraft.server.network.ServerConfigurationPacketListenerImpl;
import net.minecraft.server.network.ServerConnectionListener;
import net.minecraft.server.network.ServerGamePacketListenerImpl;

/** Moves a player's live connection from one server to another (D3). */
public final class Handoff {
    private static final Component SHUTDOWN = Component.translatable("multiplayer.disconnect.server_shutdown");
    private static final Map<MinecraftServer, Set<Claim>> QUEUED = new HashMap<>();

    /** Mixin linkage for starting a move on the play listener. */
    public interface PlayListener {
        /** Mixin linkage for storing the move before switching protocols. */
        CompletableFuture<Void> multickworld$moveTo(MinecraftServer destination);
    }

    private Handoff() {
    }

    /**
     * Starts moving {@code player} to {@code destination} on the same connection. Call on the player's
     * current server thread; {@code destination} is running and is not that server. The destination places
     * the player at their saved position in that world, or at its spawn on a first visit (D18).
     *
     * @return completes on the source thread once the connection has left the source server or disconnected
     */
    public static CompletableFuture<Void> move(ServerPlayer player, MinecraftServer destination) {
        if (!player.connection.isAcceptingMessages()) return CompletableFuture.completedFuture(null);
        return ((PlayListener) player.connection).multickworld$moveTo(destination);
    }

    /** Mixin linkage for handing off a connection after the play acknowledgement. */
    public static void claimAfterMove(MinecraftServer destination, Connection connection, CommonListenerCookie cookie) {
        WorldManager worlds = WorldManager.get();
        claim(destination, connection, cookie, null, () -> {
            if (destination == worlds.main()) closeUnclaimed(connection);
            else claimMain(worlds.main(), connection, cookie,
                    Component.literal("World " + worlds.nameOf(destination) + " is no longer running"));
        });
    }

    static void claimMain(MinecraftServer main, Connection connection, CommonListenerCookie cookie, Component message) {
        claim(main, connection, cookie, message, () -> closeUnclaimed(connection));
    }

    static void claim(MinecraftServer server, Connection connection, CommonListenerCookie cookie, Component message, Runnable rejected) {
        new Claim(server, connection, cookie, message, rejected).schedule();
    }

    private static void closeUnclaimed(Connection connection) {
        connection.disconnect(SHUTDOWN);
        forgetUnclaimed(connection);
    }

    private static void forgetUnclaimed(Connection connection) {
        if (connection.getPacketListener() instanceof ServerGamePacketListenerImpl play) {
            Presence.disconnected(connection, play.server);
        }
    }

    /** Mixin linkage for closing sockets and rejecting claims that will not be ticked again. */
    public static void stopConnections(ServerConnectionListener listener) {
        Set<Claim> claims;
        synchronized (QUEUED) { claims = QUEUED.remove(listener.getServer()); }
        if (claims != null) for (Claim claim : claims) claim.rejected().run();

        var connections = listener.getConnections();
        synchronized (connections) {
            var iterator = connections.iterator();
            while (iterator.hasNext()) {
                Connection connection = iterator.next();
                // Vanilla saves and disconnects players still in the play roster after stopping the listener.
                if (connection.isConnected() && connection.getPacketListener() instanceof ServerGamePacketListenerImpl play
                        && !play.player.isRemoved()) continue;
                iterator.remove();
                connection.disconnect(SHUTDOWN);
                if (!connection.disconnectionHandled) connection.handleDisconnection();
            }
        }
    }

    private record Claim(MinecraftServer server, Connection connection, CommonListenerCookie cookie,
                         Component message, Runnable rejected) implements Runnable {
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
                server.executeIfPossible(this);
            } catch (RejectedExecutionException stopping) {
                if (take()) rejected.run();
            }
        }

        private boolean take() {
            synchronized (QUEUED) {
                Set<Claim> claims = QUEUED.get(server);
                if (claims == null || !claims.remove(this)) return false;
                if (claims.isEmpty()) QUEUED.remove(server);
                return true;
            }
        }

        @Override public void run() {
            if (!take()) return;
            // A server can stop after accepting the task, or execute it inline as it stops.
            if (!server.isSameThread() || !server.isRunning()) {
                rejected.run();
                return;
            }
            if (!connection.isConnected()) {
                forgetUnclaimed(connection);
                return;
            }
            var configuration = message == null ? new ServerConfigurationPacketListenerImpl(server, connection, cookie)
                    : new ServerConfigurationPacketListenerImpl(server, connection, cookie) {
                        @Override public void handleConfigurationFinished(ServerboundFinishConfigurationPacket packet) {
                            super.handleConfigurationFinished(packet);
                            //? if >=1.21.2 {
                            ServerPlayer player = server.getPlayerList().getPlayer(cookie.gameProfile().id());
                            //?} else {
                            /*ServerPlayer player = server.getPlayerList().getPlayer(cookie.gameProfile().getId());
                            *///?}
                            if (player != null && connection.getPacketListener() == player.connection) player.sendSystemMessage(message);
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
        }
    }
}
