package com.multickworld.social;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import net.minecraft.ChatFormatting;
import net.minecraft.network.Connection;
//? if >=1.19 && <1.21.2 {
/*import net.minecraft.network.PacketSendListener;
*///?}
import net.minecraft.network.chat.Component;
//? if >=1.20.2 {
import net.minecraft.network.protocol.common.ClientboundDisconnectPacket;
//?} else {
/*import net.minecraft.network.protocol.game.ClientboundDisconnectPacket;
*///?}
//? if >=1.19 {
import net.minecraft.network.protocol.game.ClientboundPlayerInfoUpdatePacket;
//?} else {
/*import net.minecraft.network.protocol.game.ClientboundPlayerInfoPacket;
*///?}
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.server.players.PlayerList;

/** Tracks a connection from its first placement through reconfiguration and final disconnect. */
public final class Presence {
    private static final Map<Connection, Session> SESSIONS = new HashMap<>();

    private Presence() {
    }

    /** Mixin marker for connections whose play listener owns disconnection. */
    public interface FakeConnection {
    }

    private static final class Session {
        final UUID id;
        String name;
        Component leave;
        Placement placement;
        //? if <1.20.2 {
        /*boolean evicted;
        boolean placing;
        boolean pendingEviction;
        *///?}

        Session(UUID id) {
            this.id = id;
        }
    }

    // The sent map belongs to the placement's world thread and survives packet refreshes, not moves.
    //? if >=1.19 {
    record Placement(MinecraftServer world, ClientboundPlayerInfoUpdatePacket packet,
                     Map<UUID, ClientboundPlayerInfoUpdatePacket> sent) {
    //?} else {
    /*record Placement(MinecraftServer world, ClientboundPlayerInfoPacket packet,
                     Map<UUID, ClientboundPlayerInfoPacket> sent) {
    *///?}
    }

    /** Returns an immutable snapshot of placed players and their worlds. */
    public static synchronized Map<UUID, MinecraftServer> worlds() {
        Map<UUID, MinecraftServer> worlds = new HashMap<>();
        for (Session session : SESSIONS.values()) {
            if (session.placement != null) worlds.put(session.id, session.placement.world());
        }
        return Map.copyOf(worlds);
    }

    /** A player placed in a world, readable from any thread. */
    public record PlacedPlayer(UUID id, String name, MinecraftServer world, boolean fake) {
    }

    /** Returns a snapshot of placed players. */
    public static synchronized List<PlacedPlayer> players() {
        List<PlacedPlayer> players = new ArrayList<>(SESSIONS.size());
        SESSIONS.forEach((connection, session) -> {
            if (session.placement == null) return;
            players.add(new PlacedPlayer(session.id, session.name, session.placement.world(), connection instanceof FakeConnection));
        });
        return players;
    }

    static synchronized Map<UUID, Placement> placements() {
        Map<UUID, Placement> placements = new HashMap<>();
        for (Session session : SESSIONS.values()) {
            if (session.placement != null) placements.put(session.id, session.placement);
        }
        return placements;
    }

    //? if <1.20.2 {
    /*public static synchronized void reserve(Connection connection, UUID id) {
        SESSIONS.put(connection, new Session(id));
    }

    public static synchronized boolean active(Connection connection) {
        Session session = SESSIONS.get(connection);
        return session != null && !session.evicted && connection.isConnected();
    }

    public static synchronized boolean beginPlacement(Connection connection) {
        if (!active(connection)) return false;
        SESSIONS.get(connection).placing = true;
        return true;
    }

    public static void endPlacement(Connection connection) {
        synchronized (Presence.class) {
            var session = SESSIONS.get(connection);
            if (session == null) return;
            session.placing = false;
            if (!session.pendingEviction) return;
            session.evicted = true;
        }
        *///?}
        //? if <1.19 {
        /*var reason = new net.minecraft.network.chat.TranslatableComponent("multiplayer.disconnect.duplicate_login");
        connection.setReadOnly();
        connection.send(new ClientboundDisconnectPacket(reason), future -> connection.disconnect(reason));
        *///?} else if <1.20.2 {
        /*var reason = Component.translatable("multiplayer.disconnect.duplicate_login");
        connection.setReadOnly();
        connection.send(new ClientboundDisconnectPacket(reason), PacketSendListener.thenRun(() -> connection.disconnect(reason)));
        *///?}
        //? if <1.20.2 {
    /*}

    public static synchronized boolean transferring(Connection connection) {
        Session session = SESSIONS.get(connection);
        return session != null && session.leave != null;
    }

    public static synchronized void resume(Connection connection, ServerPlayer player) {
        if (active(connection) && connection.getPacketListener() == player.connection) {
            connection.channel.config().setAutoRead(true);
        }
    }
    *///?}

    /** Mixin linkage for announcing a connection's placement after vanilla updates the roster. */
    public static void placed(MinecraftServer world, Connection connection, ServerPlayer player, Component joined) {
        var placement = new Placement(world, GlobalTab.packet(player), new HashMap<>());
        Component name = player.getDisplayName();
        boolean first;
        synchronized (Presence.class) {
            Session session = SESSIONS.get(connection);
            //? if <1.20.2 {
            /*// Carpet fake players have no login reservation. A closed socket cannot start a new session.
            if (session == null && !connection.isConnected()) return;
            *///?}
            first = session == null;
            if (first) {
                session = new Session(player.getUUID());
                SESSIONS.put(connection, session);
            }
            //? if <1.20.2 {
            /*first = session.leave == null;
            *///?}
            session.name = player.getScoreboardName();
            //? if >=1.19 {
            session.leave = Component.translatable("multiplayer.player.left", name).withStyle(ChatFormatting.YELLOW);
            //?} else {
            /*session.leave = new net.minecraft.network.chat.TranslatableComponent("multiplayer.player.left", name).withStyle(ChatFormatting.YELLOW);
            *///?}
            session.placement = placement;
        }
        if (first) GlobalChat.announce(world, joined);
        else GlobalChat.moved(world, name);
        GlobalTab.changed();
    }

    /** Mixin linkage for retaining vanilla's leave component before discarding a play listener. */
    public static synchronized void rememberLeave(Connection connection, Component leave) {
        Session session = SESSIONS.get(connection);
        if (session != null) session.leave = leave;
    }

    /** Mixin linkage for clearing a connection's placement after removing it from the roster. */
    public static void moving(Connection connection) {
        synchronized (Presence.class) {
            Session session = SESSIONS.get(connection);
            if (session == null) return;
            session.placement = null;
        }
        GlobalTab.changed();
    }

    /** Mixin linkage for final disconnects, including connections without a play roster. */
    public static void disconnected(Connection connection, MinecraftServer world) {
        Session session;
        synchronized (Presence.class) {
            session = SESSIONS.remove(connection);
        }
        if (session == null) return;
        //? if <1.20.2 {
        /*if (session.leave == null) return;
        *///?}
        if (connection instanceof FakeConnection) GlobalChat.announceFakeLeave(world, session.leave);
        else GlobalChat.announce(world, session.leave);
        GlobalTab.changed();
    }

    static synchronized boolean refresh(ServerPlayer player) {
        Session session = SESSIONS.get(player.connection.connection);
        if (session == null || session.placement == null) return false;
        Placement old = session.placement;
        session.placement = new Placement(old.world(), GlobalTab.packet(player), old.sent());
        return true;
    }

    /** Mixin linkage for vanilla's duplicate-login wait check. */
    public static synchronized boolean isOnline(UUID id) {
        for (Session session : SESSIONS.values()) if (session.id.equals(id)) return true;
        return false;
    }

    /** Matches vanilla's player-name check, including sessions between placements. */
    public static synchronized boolean isOnline(String name) {
        for (Session session : SESSIONS.values()) if (name.equalsIgnoreCase(session.name)) return true;
        return false;
    }

    /** Mixin linkage for evicting old sessions in either play or configuration. */
    public static boolean disconnectDuplicates(UUID id) {
        List<Connection> duplicates = null;
        synchronized (Presence.class) {
            for (var entry : SESSIONS.entrySet()) {
                if (!entry.getValue().id.equals(id)) continue;
                //? if <1.20.2 {
                /*if (entry.getValue().placing) {
                    entry.getValue().pendingEviction = true;
                    continue;
                }
                entry.getValue().evicted = true;
                *///?}
                if (duplicates == null) duplicates = new ArrayList<>();
                duplicates.add(entry.getKey());
            }
        }
        if (duplicates == null) return false;
        //? if >=1.20.2 {
        // The common disconnect packet is valid in both play and configuration.
        Component reason = PlayerList.DUPLICATE_LOGIN_DISCONNECT_MESSAGE;
        //?} else if >=1.19 {
        /*Component reason = Component.translatable("multiplayer.disconnect.duplicate_login");
        *///?} else {
        /*Component reason = new net.minecraft.network.chat.TranslatableComponent("multiplayer.disconnect.duplicate_login");
        *///?}
        ClientboundDisconnectPacket packet = null;
        for (Connection connection : duplicates) {
            if (connection instanceof FakeConnection) {
                MinecraftServer world;
                synchronized (Presence.class) {
                    var session = SESSIONS.get(connection);
                    if (session == null || session.placement == null) continue;
                    world = session.placement.world();
                }
                world.execute(() -> {
                    if (!world.isSameThread()) return;
                    // Concurrent fake spawns can share a UUID, but not a connection.
                    for (var player : world.getPlayerList().getPlayers()) {
                        if (player.connection.connection != connection) continue;
                        player.connection.disconnect(reason);
                        return;
                    }
                });
                continue;
            }
            if (packet == null) packet = new ClientboundDisconnectPacket(reason);
            connection.setReadOnly();
            //? if >=1.21.2 || <1.19 {
            connection.send(packet, future -> connection.disconnect(reason));
            //?} else {
            /*connection.send(packet, PacketSendListener.thenRun(() -> connection.disconnect(reason)));
            *///?}
        }
        return true;
    }
}
