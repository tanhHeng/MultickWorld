package com.multickworld.world;

import com.google.common.util.concurrent.Uninterruptibles;
import com.multickworld.MultickWorld;
import com.multickworld.net.Handoff;
import com.multickworld.social.Presence;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.NoSuchFileException;
import java.nio.file.Path;
import java.time.Duration;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.OptionalLong;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.CompletionException;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerLifecycleEvents;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerTickEvents;
import net.minecraft.network.chat.Component;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.dedicated.DedicatedServer;
//? if >=1.21.2 {
import net.minecraft.util.Util;
//?} else {
/*import net.minecraft.Util;
*///?}
import net.minecraft.world.level.storage.LevelResource;
import org.apache.commons.io.FileUtils;

/**
 * Registry and lifecycle of every world: {@link WorldName#MAIN} (the dedicated server) and the children
 * saved under {@code <main save>/worlds/<name>/}. A child exists iff its {@code level.dat} exists.
 * Callable from any thread; no method blocks its caller on another server's work.
 */
public final class WorldManager {
    /** D13: a child stops after this long without players. Tests override it with {@code -Dmultickworld.idleStopSeconds}. */
    public static final Duration IDLE_STOP = Duration.ofSeconds(Long.getLong("multickworld.idleStopSeconds", 300));

    private static volatile WorldManager instance;
    private final MinecraftServer main;
    private final Path root;
    private final Map<WorldName, Run> runs = new HashMap<>();
    private final Map<WorldName, CompletableFuture<Void>> deletions = new HashMap<>();
    private final CompletableFuture<Void> shutdownRequested = new CompletableFuture<>();
    private boolean shuttingDown;

    private static final class Run {
        final boolean creating;
        final CompletableFuture<MinecraftServer> ready = new CompletableFuture<>();
        final CompletableFuture<Void> stopped = new CompletableFuture<>();
        ChildServer child;
        long idleSince;

        Run(boolean creating) {
            this.creating = creating;
        }
    }

    private WorldManager(MinecraftServer main) {
        this.main = main;
        root = main.getWorldPath(LevelResource.ROOT).resolve("worlds");
    }

    //? if <1.18 {
    /*// MinecraftServer.execute runs inline on the caller once the server has stopped.
    public static void executeIfPossible(MinecraftServer server, Runnable task) {
        if (server.isStopped()) throw new java.util.concurrent.RejectedExecutionException("Server already shutting down");
        server.execute(task);
    }
    *///?}

    /** Registers the Fabric lifecycle hooks; called once from the mod initializer. */
    public static void install() {
        ServerLifecycleEvents.SERVER_STARTING.register(server -> {
            if (server instanceof DedicatedServer) instance = new WorldManager(server);
        });
        ServerLifecycleEvents.SERVER_STARTED.register(server -> {
            if (server instanceof ChildServer child) child.ready();
        });
        ServerLifecycleEvents.SERVER_STOPPING.register(server -> {
            if (server instanceof ChildServer) removeFakePlayers(server);
            if (server instanceof DedicatedServer) get().shutdown();
        });
        ServerLifecycleEvents.SERVER_STOPPED.register(server -> {
            if (server instanceof DedicatedServer) instance = null;
        });
        ServerTickEvents.END_SERVER_TICK.register(server -> {
            if (server instanceof ChildServer child) get().tickChild(child);
        });
    }

    /** The manager of the running main server; valid from main's {@code SERVER_STARTING} to its {@code SERVER_STOPPED}. */
    public static WorldManager get() {
        return instance;
    }

    public MinecraftServer main() {
        return main;
    }

    /** {@link WorldName#MAIN} for main, the child's name otherwise. */
    public WorldName nameOf(MinecraftServer server) {
        return server == main ? WorldName.MAIN : ((ChildServer) server).worldName();
    }

    /** Main first, then every child that finished starting and is not stopping. */
    public synchronized List<MinecraftServer> running() {
        List<MinecraftServer> servers = new ArrayList<>();
        servers.add(main);
        for (Run run : runs.values()) if (running(run)) servers.add(run.child);
        return servers;
    }

    /** Main first, then every child, sorted by name; one being created is listed once its {@code level.dat} exists. */
    public synchronized List<WorldStatus> list() {
        List<WorldStatus> statuses = new ArrayList<>();
        statuses.add(new WorldStatus(WorldName.MAIN, true, main.getPlayerCount()));
        try (var paths = Files.list(root)) {
            for (Path path : paths.sorted().toList()) {
                WorldName name;
                try {
                    name = new WorldName(path.getFileName().toString());
                } catch (WorldException invalidName) {
                    continue;
                }
                Run run = runs.get(name);
                // A save briefly removes level.dat, so only worlds without a server that has started depend on it.
                boolean known = run != null && (!run.creating || run.child != null);
                if (name.isMain() || !known && !exists(name)) continue;
                boolean running = running(run);
                int players = running ? run.child.getPlayerCount() : 0;
                statuses.add(new WorldStatus(name, running, players));
            }
        } catch (NoSuchFileException absent) {
            return statuses;
        } catch (IOException failure) {
            throw new WorldException(failure, "multickworld.error.list_failed", String.valueOf(failure.getMessage()));
        }
        return statuses;
    }

    /**
     * The running server of {@code name}, starting a stopped child off main's thread (D17). Resets the
     * child's idle timer. Fails with {@link WorldException} if the world does not exist or cannot start.
     * Completes on an arbitrary thread.
     */
    public synchronized CompletableFuture<MinecraftServer> open(WorldName name) {
        if (name.isMain()) return CompletableFuture.completedFuture(main);
        if (deletions.containsKey(name)) return refused(name, "multickworld.error.being_deleted");
        if (shuttingDown) return refused(name, "multickworld.error.stopping_start");
        Run run = runs.get(name);
        if (running(run)) {
            run.idleSince = 0;
            return CompletableFuture.completedFuture(run.child);
        }
        if (run != null && run.child == null) return run.ready;
        if (run == null && !exists(name)) return refused(name, "multickworld.error.not_found");
        return start(name, false, OptionalLong.empty(), run);
    }

    /**
     * Creates and starts a new child: generator settings copied from main, {@code seed} or a random one.
     * Fails with {@link WorldException} if {@code name} is main or already exists.
     */
    public synchronized CompletableFuture<MinecraftServer> create(WorldName name, OptionalLong seed) {
        if (deletions.containsKey(name)) return refused(name, "multickworld.error.being_deleted");
        if (name.isMain() || runs.containsKey(name) || exists(name)) return refused(name, "multickworld.error.exists");
        if (shuttingDown) return refused(name, "multickworld.error.stopping_start");
        return start(name, true, seed, null);
    }

    /**
     * Moves the child's players to main, stops and saves it, then deletes its directory.
     * Fails with {@link WorldException} if {@code name} is main or does not exist.
     */
    public synchronized CompletableFuture<Void> delete(WorldName name) {
        if (name.isMain()) return refused(name, "multickworld.error.main_not_deletable");
        CompletableFuture<Void> deleted = deletions.get(name);
        if (deleted != null) return deleted;
        Run run = runs.get(name);
        if (run == null && !exists(name)) return refused(name, "multickworld.error.not_found");
        if (shuttingDown) return refused(name, "multickworld.error.stopping_delete");

        var result = new CompletableFuture<Void>();
        deletions.put(name, result);
        var stopped = run == null ? CompletableFuture.<Void>completedFuture(null)
                : run.ready.handle((server, failure) -> server).thenComposeAsync(server -> evictAndStop(run, server));
        stopped.thenRunAsync(() -> {
            if (!exists(name)) throw new WorldException("multickworld.error.not_found", name);
            try {
                FileUtils.deleteDirectory(root.resolve(name.value()).toFile());
            } catch (IOException failure) {
                throw new WorldException(failure, "multickworld.error.delete_failed", name, String.valueOf(failure.getMessage()));
            }
            MultickWorld.LOGGER.info("World {} deleted", name);
        }).whenComplete((unused, failure) -> {
            synchronized (this) { deletions.remove(name); }
            if (failure == null) result.complete(null);
            else {
                Throwable cause = unwrap(failure);
                result.completeExceptionally(cause instanceof WorldException ? cause
                        : new WorldException(cause, "multickworld.error.delete_failed", name, String.valueOf(cause.getMessage())));
            }
        });
        return result;
    }

    private boolean exists(WorldName name) {
        return Files.exists(root.resolve(name.value()).resolve("level.dat"));
    }

    private static boolean running(Run run) {
        return run != null && run.child != null && run.child.isRunning();
    }

    private static <T> CompletableFuture<T> refused(WorldName name, String key) {
        return CompletableFuture.failedFuture(new WorldException(key, name));
    }

    private static Throwable unwrap(Throwable failure) {
        while (failure instanceof CompletionException completion && completion.getCause() != null) {
            failure = completion.getCause();
        }
        return failure;
    }

    private CompletableFuture<MinecraftServer> start(WorldName name, boolean create, OptionalLong seed, Run previous) {
        Run run = new Run(create);
        runs.put(name, run);
        Thread supervisor = new Thread(() -> runChild(name, create, seed, run), "World supervisor " + name);
        supervisor.setDaemon(true);
        if (previous == null) supervisor.start();
        else previous.stopped.thenRun(supervisor::start);
        return run.ready;
    }

    private void runChild(WorldName name, boolean create, OptionalLong seed, Run run) {
        long started = Util.getMillis();
        Throwable failure;
        try {
            ChildServer child = ChildServer.start(main, root, name, create, seed, ready -> {
                synchronized (this) {
                    run.child = ready;
                    MultickWorld.LOGGER.info("World {} started in {} ms", name, Util.getMillis() - started);
                }
                run.ready.complete(ready);
            });
            Uninterruptibles.joinUninterruptibly(child.getRunningThread());
            failure = child.startupFailure();
            if (run.child != null) MultickWorld.LOGGER.info("World {} stopped", name);
        } catch (Throwable startupFailure) {
            failure = startupFailure;
        }
        synchronized (this) { runs.remove(name, run); }
        if (!run.ready.isDone()) {
            Throwable cause = unwrap(failure);
            run.ready.completeExceptionally(new WorldException(cause, "multickworld.error.start_failed", name, String.valueOf(cause.getMessage())));
        }
        run.stopped.complete(null);
    }

    private void tickChild(ChildServer child) {
        //? if >=1.18 {
        boolean empty = child.getPlayerCount() == 0 && child.getConnection().getConnections().isEmpty();
        //?} else {
        /*boolean empty = child.getPlayerCount() == 0 && child.getConnection().connections.isEmpty();
        *///?}
        synchronized (this) {
            Run run = runs.get(child.worldName());
            if (run == null || run.child != child) return;
            if (!empty) run.idleSince = 0;
            else if (run.idleSince == 0) run.idleSince = Util.getNanos();
            else if (!deletions.containsKey(child.worldName()) && Util.getNanos() - run.idleSince >= IDLE_STOP.toNanos()) {
                child.halt(false);
            }
        }
    }

    private static void removeFakePlayers(MinecraftServer server) {
        var players = server.getPlayerList().getPlayers();
        for (int i = players.size() - 1; i >= 0; i--) {
            var listener = players.get(i).connection;
            if (listener.connection instanceof Presence.FakeConnection) {
                // Carpet queues the fake's disconnect on this server before real players detach.
                //? if >=1.19 {
                listener.disconnect(Component.translatable("multiplayer.disconnect.duplicate_login"));
                //?} else {
                /*listener.disconnect(new net.minecraft.network.chat.TranslatableComponent("multiplayer.disconnect.duplicate_login"));
                *///?}
            }
        }
    }

    private CompletableFuture<Void> evictAndStop(Run run, MinecraftServer child) {
        if (child == null || !child.isRunning()) return run.stopped;
        var moves = child.submit(() -> {
            // Vanilla's submit can run inline on the caller if the child has already stopped.
            if (!child.isSameThread()) return run.stopped;
            if (shutdownRequested.isDone()) return CompletableFuture.<Void>completedFuture(null);
            // Announce fake departures while the real players are still here to receive them.
            removeFakePlayers(child);
            var players = List.copyOf(child.getPlayerList().getPlayers());
            return CompletableFuture.allOf(players.stream().map(player -> Handoff.move(player, main, null)).toArray(CompletableFuture[]::new));
        }).thenCompose(moved -> moved);
        return CompletableFuture.anyOf(moves, run.stopped, shutdownRequested).thenCompose(unused -> {
            child.halt(false);
            return run.stopped;
        });
    }

    private void shutdown() {
        List<CompletableFuture<?>> pending = new ArrayList<>();
        synchronized (this) {
            shuttingDown = true;
            for (var deletion : deletions.values()) pending.add(deletion.handle((done, failure) -> null));
            for (Run run : runs.values()) {
                pending.add(run.ready.handle((child, failure) -> {
                    if (child != null) child.halt(false);
                    return null;
                }).thenCompose(unused -> run.stopped));
            }
        }
        shutdownRequested.complete(null);
        CompletableFuture.allOf(pending.toArray(CompletableFuture[]::new)).join();
    }
}
