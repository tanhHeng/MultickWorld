package com.multickworld.net;

import com.multickworld.world.WorldManager;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.RejectedExecutionException;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerLifecycleEvents;
import net.minecraft.network.Connection;
import net.minecraft.network.chat.Component;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.dedicated.DedicatedServer;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.server.network.CommonListenerCookie;
import net.minecraft.world.level.storage.LevelResource;

/** Lands a joining player in their last world (D7) and records every placement. */
public final class LoginRouter {
    private static final Map<UUID, MinecraftServer> ONLINE = new ConcurrentHashMap<>();
    private static LastWorlds lastWorlds;

    private LoginRouter() {
    }

    /** Registers the Fabric hooks; called once from the mod initializer. */
    public static void install() {
        ServerLifecycleEvents.SERVER_STARTING.register(server -> {
            if (server instanceof DedicatedServer) lastWorlds = new LastWorlds(server.getWorldPath(LevelResource.ROOT));
        });
        ServerLifecycleEvents.SERVER_STOPPED.register(server -> ONLINE.values().removeIf(owner -> owner == server));
    }

    /** Mixin linkage for recording a player after vanilla completes placement. */
    public static void placed(MinecraftServer server, ServerPlayer player) {
        ONLINE.put(player.getUUID(), server);
        lastWorlds.record(player.getUUID(), WorldManager.get().nameOf(server));
    }

    /** Mixin linkage for removing a player from the cross-world login check. */
    public static void left(MinecraftServer server, UUID player) {
        ONLINE.remove(player, server);
    }

    /** Mixin linkage for vanilla's duplicate-login wait check. */
    public static boolean isOnline(UUID player) {
        MinecraftServer owner = ONLINE.get(player);
        return owner != null && owner.isRunning();
    }

    /** Mixin linkage for vanilla's duplicate-login eviction, extended to children. */
    public static boolean disconnectChildDuplicate(MinecraftServer main, UUID player) {
        MinecraftServer owner = ONLINE.get(player);
        if (owner == null || owner == main || !owner.isRunning()) return false;
        try {
            owner.executeIfPossible(() -> {
                if (owner.isSameThread() && owner.isRunning()) owner.getPlayerList().disconnectAllPlayersWithProfile(player);
            });
            return true;
        } catch (RejectedExecutionException stopping) {
            return false;
        }
    }

    /** Mixin linkage for routing a login after the client acknowledges the protocol switch. */
    public static void route(MinecraftServer main, Connection connection, CommonListenerCookie cookie) {
        main.executeIfPossible(() -> {
            if (!main.isSameThread() || !connection.isConnected()) return;
            var world = lastWorlds.get(cookie.gameProfile().id());
            var connections = main.getConnection().getConnections();
            if (world.isMain()) {
                connections.remove(connection);
                Handoff.claimMain(main, connection, cookie, null);
                return;
            }

            // The terminal login ACK paused inbound reads. Main retains the socket until open finishes.
            WorldManager.get().open(world).whenComplete((destination, failure) -> {
                try {
                    main.executeIfPossible(() -> {
                        if (!main.isSameThread() || !connection.isConnected()) return;
                        connections.remove(connection);
                        Runnable fallback = () -> Handoff.claimMain(main, connection, cookie,
                                Component.literal("World " + world + " is unavailable, joined main"));
                        if (failure == null) Handoff.claim(destination, connection, cookie, null, fallback);
                        else fallback.run();
                    });
                } catch (RejectedExecutionException stopping) {
                    // Main's connection listener still owns the connection and closes it on stop.
                }
            });
        });
    }
}
