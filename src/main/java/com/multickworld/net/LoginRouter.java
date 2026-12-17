package com.multickworld.net;

import com.multickworld.world.WorldManager;
import java.util.concurrent.RejectedExecutionException;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerLifecycleEvents;
import net.minecraft.network.Connection;
import net.minecraft.network.chat.Component;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.dedicated.DedicatedServer;
import net.minecraft.server.level.ServerPlayer;
//? if >=1.20.2 {
import net.minecraft.server.network.CommonListenerCookie;
//?} else {
/*import com.mojang.authlib.GameProfile;
import com.multickworld.social.Presence;
import com.multickworld.net.Handoff.CommonListenerCookie;
*///?}
import net.minecraft.world.level.storage.LevelResource;

/** Lands a joining player in their last world (D7) and records every placement. */
public final class LoginRouter {
    private static LastWorlds lastWorlds;

    private LoginRouter() {
    }

    /** Registers the Fabric hooks; called once from the mod initializer. */
    public static void install() {
        ServerLifecycleEvents.SERVER_STARTING.register(server -> {
            if (server instanceof DedicatedServer) lastWorlds = new LastWorlds(server.getWorldPath(LevelResource.ROOT));
        });
    }

    /** Mixin linkage for recording a player after vanilla completes placement. */
    public static void placed(MinecraftServer server, ServerPlayer player) {
        lastWorlds.record(player.getUUID(), WorldManager.get().nameOf(server));
    }

    //? if >=1.20.2 {
    /** Mixin linkage for routing a login after the client acknowledges the protocol switch. */
    public static void route(MinecraftServer main, Connection connection, CommonListenerCookie cookie) {
        main.executeIfPossible(() -> {
            if (!main.isSameThread() || !connection.isConnected()) return;
            //? if >=1.21.2 {
            var world = lastWorlds.get(cookie.gameProfile().id());
            //?} else {
            /*var world = lastWorlds.get(cookie.gameProfile().getId());
            *///?}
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
    //?} else {
    /*public static void route(MinecraftServer main, Connection connection, GameProfile profile) {
        *///?}
        //? if <1.18 {
        /*if (!main.getConnection().connections.remove(connection)) return;
        *///?} else if <1.20.2 {
        /*if (!main.getConnection().getConnections().remove(connection)) return;
        *///?}
        //? if <1.20.2 {
        /*// Before removal Fabric's disconnect hook owns cleanup. Routing bypasses vanilla placeNewPlayer.
        var login = (net.minecraft.server.network.ServerLoginPacketListenerImpl) connection.getPacketListener();
        net.fabricmc.fabric.impl.networking.server.ServerNetworkingImpl.getAddon(login).handlePlayTransition();
        if (!Presence.active(connection)) {
            Presence.disconnected(connection, main);
            return;
        }
        var world = lastWorlds.get(profile.getId());
        var cookie = new CommonListenerCookie(profile, null);
        if (world.isMain()) {
            Handoff.claimMain(main, connection, cookie, null);
            return;
        }
        var opening = WorldManager.get().open(world);
        *///?}
        //? if <1.19 {
        /*var unavailable = new net.minecraft.network.chat.TextComponent("World " + world + " is unavailable, joined main");
        *///?} else if <1.20.2 {
        /*var unavailable = Component.literal("World " + world + " is unavailable, joined main");
        *///?}
        //? if <1.20.2 {
        /*if (!opening.isDone()) {
            Handoff.claimMain(main, connection, new CommonListenerCookie(profile, opening),
                    *///?}
                    //? if <1.19 {
                    /*new net.minecraft.network.chat.TextComponent("World " + world + " is starting..."));
                    *///?} else if <1.20.2 {
                    /*Component.literal("World " + world + " is starting..."));
                    *///?}
                    //? if <1.20.2 {
        /*} else if (opening.isCompletedExceptionally()) {
            Handoff.claimMain(main, connection, cookie, unavailable);
        } else {
            Handoff.claim(opening.join(), connection, cookie, null,
                    () -> Handoff.claimMain(main, connection, cookie, unavailable));
        }
    }

    static void moveWhenReady(MinecraftServer main, ServerPlayer initial, CommonListenerCookie cookie) {
        var listener = initial.connection;
        var id = initial.getUUID();
        var world = lastWorlds.get(id);
        cookie.opening().whenComplete((destination, failure) -> main.execute(() -> {
            if (!main.isSameThread() || !main.isRunning() || !Presence.active(listener.connection)) return;
            var player = main.getPlayerList().getPlayer(id);
            *///?}
            //? if <1.19 {
            /*if (player == null || player.connection != listener || ((Handoff.PlayListener) listener).multickworld$moving()) return;
            *///?} else if <1.20.2 {
            /*if (player == null || player.connection != listener || !listener.isAcceptingMessages()) return;
            *///?}
            //? if <1.20.2 {
            /*if (failure == null) Handoff.move(player, destination);
            else {
                placed(main, player);
                *///?}
                //? if <1.19 {
                /*player.sendMessage(new net.minecraft.network.chat.TextComponent("World " + world + " is unavailable, joined main"), net.minecraft.Util.NIL_UUID);
                *///?} else if <1.20.2 {
                /*player.sendSystemMessage(Component.literal("World " + world + " is unavailable, joined main"));
                *///?}
                //? if <1.20.2 {
            /*}
        }));
    }
    *///?}
}
