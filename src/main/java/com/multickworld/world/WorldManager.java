package com.multickworld.world;

import java.time.Duration;
import java.util.List;
import java.util.OptionalLong;
import java.util.concurrent.CompletableFuture;
import net.minecraft.server.MinecraftServer;

/**
 * Registry and lifecycle of every world: {@link WorldName#MAIN} (the dedicated server) and the children
 * saved under {@code <main save>/worlds/<name>/}. A child exists iff its {@code level.dat} exists.
 * Callable from any thread; no method blocks its caller on another server's work.
 */
public final class WorldManager {
    /** D13: a child stops after this long without players. Tests override it with {@code -Dmultickworld.idleStopSeconds}. */
    public static final Duration IDLE_STOP = Duration.ofSeconds(Long.getLong("multickworld.idleStopSeconds", 300));

    private WorldManager() {
    }

    /** Registers the Fabric lifecycle hooks; called once from the mod initializer. */
    public static void install() {
    }

    /** The manager of the running main server; valid from main's {@code SERVER_STARTING} to its {@code SERVER_STOPPED}. */
    public static WorldManager get() {
        throw new UnsupportedOperationException();
    }

    public MinecraftServer main() {
        throw new UnsupportedOperationException();
    }

    /** {@link WorldName#MAIN} for main, the child's name otherwise. */
    public WorldName nameOf(MinecraftServer server) {
        throw new UnsupportedOperationException();
    }

    /** Main first, then every child that finished starting and is not stopping. */
    public List<MinecraftServer> running() {
        throw new UnsupportedOperationException();
    }

    /** Main first, then every child on disk, sorted by name. */
    public List<WorldStatus> list() {
        throw new UnsupportedOperationException();
    }

    /**
     * The running server of {@code name}, starting a stopped child off main's thread (D17). Resets the
     * child's idle timer. Fails with {@link WorldException} if the world does not exist or cannot start.
     * Completes on an arbitrary thread.
     */
    public CompletableFuture<MinecraftServer> open(WorldName name) {
        throw new UnsupportedOperationException();
    }

    /**
     * Creates and starts a new child: generator settings copied from main, {@code seed} or a random one.
     * Fails with {@link WorldException} if {@code name} is main or already exists.
     */
    public CompletableFuture<MinecraftServer> create(WorldName name, OptionalLong seed) {
        throw new UnsupportedOperationException();
    }

    /**
     * Moves the child's players to main, stops and saves it, then deletes its directory.
     * Fails with {@link WorldException} if {@code name} is main or does not exist.
     */
    public CompletableFuture<Void> delete(WorldName name) {
        throw new UnsupportedOperationException();
    }
}
