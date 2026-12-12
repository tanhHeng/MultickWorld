package com.multickworld.net;

import java.util.concurrent.CompletableFuture;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerPlayer;

/** Moves a player's live connection from one server to another (D3). */
public final class Handoff {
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
        throw new UnsupportedOperationException();
    }
}
