package com.multickworld.world;

import java.io.IOException;
import java.net.Proxy;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Optional;
import java.util.OptionalLong;
import java.util.function.Consumer;
//? if >=1.21.2 {
import net.fabricmc.fabric.api.resource.v1.DataResourceStore;
import net.fabricmc.fabric.impl.resource.FabricDataResourceStoreHolder;
//?} else {
/*import com.mojang.authlib.GameProfile;
import net.minecraft.core.RegistryAccess;
*///?}
//? if <1.18 {
/*import com.google.common.collect.MapMaker;
import java.lang.ref.WeakReference;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.ConcurrentMap;
import net.minecraft.tags.TagContainer;
import net.minecraft.resources.RegistryReadOps;
import net.minecraft.resources.RegistryWriteOps;
import net.minecraft.server.ServerResources;
*///?} else if <1.21.2 {
/*import com.multickworld.world.mixin.ReloadableServerResourcesAccessor;
import net.minecraft.server.ReloadableServerResources;
*///?}
import net.minecraft.CrashReport;
import net.minecraft.SystemReport;
import net.minecraft.commands.Commands;
//? if >=1.19 {
import net.minecraft.core.registries.Registries;
//?} else {
/*import com.mojang.datafixers.util.Pair;
import com.mojang.serialization.DataResult;
import java.util.concurrent.ThreadLocalRandom;
import net.minecraft.core.Registry;
import net.minecraft.server.packs.PackType;
import net.minecraft.server.packs.repository.ServerPacksSource;
import net.minecraft.world.level.levelgen.WorldGenSettings;
*///?}
import net.minecraft.nbt.NbtOps;
//? if >=1.18 {
import net.minecraft.resources.RegistryOps;
//?}
import net.minecraft.server.MinecraftServer;
//? if >=1.19 {
import net.minecraft.server.WorldLoader;
//?}
//? if >=1.18 {
import net.minecraft.server.WorldStem;
//?}
import net.minecraft.server.level.ServerLevel;
//? if >=1.21.2 {
import net.minecraft.server.level.progress.LoggingLevelLoadListener;
//?} else {
/*import net.minecraft.server.level.progress.LoggerChunkProgressListener;
*///?}
import net.minecraft.server.packs.repository.PackRepository;
//? if >=1.21.2 {
import net.minecraft.server.permissions.LevelBasedPermissionSet;
import net.minecraft.server.permissions.PermissionSet;
//?}
import net.minecraft.server.players.IpBanList;
//? if >=1.21.2 {
import net.minecraft.server.players.NameAndId;
//?}
import net.minecraft.server.players.PlayerList;
import net.minecraft.server.players.ServerOpList;
import net.minecraft.server.players.UserBanList;
import net.minecraft.server.players.UserWhiteList;
//? if >=1.21.2 {
import net.minecraft.util.Util;
//?} else {
/*import net.minecraft.Util;
*///?}
//? if >=1.20.5 {
import net.minecraft.util.debugchart.SampleLogger;
//?}
import net.minecraft.world.level.LevelSettings;
//? if >=1.21.2 {
import net.minecraft.world.level.gamerules.GameRules;
//?} else {
/*import net.minecraft.world.level.GameRules;
*///?}
//? if >=1.19 {
import net.minecraft.world.level.levelgen.WorldDimensions;
//?}
import net.minecraft.world.level.storage.LevelResource;
import net.minecraft.world.level.storage.LevelStorageSource;
import net.minecraft.world.level.storage.LevelStorageSource.LevelStorageAccess;
import net.minecraft.world.level.storage.PrimaryLevelData;
import net.minecraft.world.level.storage.WorldData;

public final class ChildServer extends MinecraftServer {
    private final WorldName name;
    private final MinecraftServer main;
    private final boolean create;
    private Consumer<ChildServer> ready;
    private Throwable startupFailure;

    private ChildServer(Thread thread, WorldName name, MinecraftServer main, LevelStorageAccess storage,
            //? if >=1.18 {
            PackRepository packs, WorldStem stem, boolean create, Consumer<ChildServer> ready) {
        super(thread, storage, packs, stem, Proxy.NO_PROXY, main.getFixerUpper(),
            //?} else {
            /*PackRepository packs, RegistryAccess.RegistryHolder registries, WorldData data, ServerResources resources,
            boolean create, Consumer<ChildServer> ready) {
        super(thread, registries, storage, data, packs, Proxy.NO_PROXY, main.getFixerUpper(), resources,
                *///?}
                //? if >=1.19 {
                main.services,
                //?} else {
                /*main.getSessionService(), main.getProfileRepository(), main.getProfileCache(),
                *///?}
                //? if >=1.21.2 {
                LoggingLevelLoadListener.forDedicatedServer());
                //?} else if >=1.20.5 {
                /*LoggerChunkProgressListener::createFromGameruleRadius);
                *///?} else {
                /*LoggerChunkProgressListener::new);
                *///?}
        this.name = name;
        this.main = main;
        this.create = create;
        this.ready = ready;
        PlayerList admin = main.getPlayerList();
        //? if >=1.21.2 {
        setPlayerList(new PlayerList(this, registries(), playerDataStorage, notificationManager()) {
        //?} else if >=1.19 {
        /*setPlayerList(new PlayerList(this, registries(), playerDataStorage, main.getMaxPlayers()) {
        *///?} else if <1.18 {
        /*setPlayerList(new PlayerList(this, registries, playerDataStorage, main.getMaxPlayers()) {
        *///?} else {
        /*setPlayerList(new PlayerList(this, registryAccess(), playerDataStorage, main.getMaxPlayers()) {
        *///?}
            @Override public ServerOpList getOps() { return admin.getOps(); }
            @Override public UserBanList getBans() { return admin.getBans(); }
            @Override public IpBanList getIpBans() { return admin.getIpBans(); }
            @Override public UserWhiteList getWhiteList() { return admin.getWhiteList(); }
            @Override public boolean isUsingWhitelist() { return admin.isUsingWhitelist(); }
            //? if >=1.21.2 {
            @Override public boolean isWhiteListed(NameAndId player) { return admin.isWhiteListed(player); }
            @Override public boolean isOp(NameAndId player) { return admin.isOp(player); }
            @Override public boolean canBypassPlayerLimit(NameAndId player) { return admin.canBypassPlayerLimit(player); }
            //?} else {
            /*@Override public boolean isWhiteListed(GameProfile player) { return admin.isWhiteListed(player); }
            @Override public boolean isOp(GameProfile player) { return admin.isOp(player); }
            @Override public boolean canBypassPlayerLimit(GameProfile player) { return admin.canBypassPlayerLimit(player); }
            *///?}
            @Override public int getMaxPlayers() { return admin.getMaxPlayers(); }
            @Override public int getViewDistance() { return admin.getViewDistance(); }
            //? if >=1.18 {
            @Override public int getSimulationDistance() { return admin.getSimulationDistance(); }
            //?}
        });
        //? if <1.21.2 {
        /*getPlayerList().setViewDistance(admin.getViewDistance());
        *///?}
        //? if >=1.18 && <1.21.2 {
        /*getPlayerList().setSimulationDistance(admin.getSimulationDistance());
        *///?}
        setMotd(name.value());
    }

    public WorldName worldName() { return name; }
    public MinecraftServer main() { return main; }

    //? if <1.19 {
    /*private static <T> T requireComplete(DataResult<T> result) {
        return result.result().orElseThrow(() -> new IllegalStateException(result.error().orElseThrow().message()));
    }
    *///?}

    //? if <1.18 {
    /*// Reload runs on background threads. Keep the identity marker even if a failed reload's tags are collected.
    private static final ConcurrentMap<RegistryAccess, WeakReference<TagContainer>> CHILD_TAGS = new MapMaker().weakKeys().makeMap();

    public static boolean ownsRegistries(RegistryAccess registries) {
        return CHILD_TAGS.containsKey(registries);
    }

    public static void rememberTags(RegistryAccess registries, TagContainer tags) {
        CHILD_TAGS.put(registries, new WeakReference<>(tags));
    }

    public static TagContainer childTags(RegistryAccess registries) {
        // The active TagManager owns the container throughout Fabric's dynamic registry pass.
        return CHILD_TAGS.get(registries).get();
    }
    *///?}

    static ChildServer start(MinecraftServer main, Path root, WorldName name, boolean create, OptionalLong seed,
            Consumer<ChildServer> ready) throws Exception {
        Files.createDirectories(root);
        //? if <1.20 {
        /*LevelStorageAccess storage = LevelStorageSource.createDefault(root).createAccess(name.value());
        *///?} else {
        LevelStorageAccess storage = LevelStorageSource.createDefault(root).validateAndCreateAccess(name.value());
        //?}
        try {
            //? if <1.19 {
            /*var packs = new PackRepository(PackType.SERVER_DATA, (sink, constructor) -> {
                for (var pack : main.getPackRepository().getSelectedPacks()) {
                    // Vanilla reuses one resource pack per source. Fabric closes its Minecraft jar on reload.
                    if (ServerPacksSource.VANILLA_ID.equals(pack.getId())) new ServerPacksSource().loadPacks(sink, constructor);
                    else sink.accept(pack);
                }
            });
            *///?}
            //? if <1.18 {
            /*var configuration = configurePackRepository(packs, main.getWorldData().getDataPackConfig(), false);
            var registries = RegistryAccess.builtin();
            rememberTags(registries, null);
            var opened = packs.openAllSelected();
            CompletableFuture<ServerResources> load;
            try {
                load = ServerResources.loadResources(opened, registries, Commands.CommandSelection.DEDICATED,
                        main.getFunctionCompilationLevel(), Util.backgroundExecutor(), Runnable::run);
            } catch (Throwable failure) {
                // Vanilla installs its failure cleanup only after every listener has returned a future.
                for (var pack : opened) pack.close();
                throw failure;
            }
            var resources = load.join();
            *///?} else if <1.19 {
            /*var init = new WorldStem.InitConfig(packs, Commands.CommandSelection.DEDICATED, main.getFunctionCompilationLevel(), false);
            WorldStem.WorldDataSupplier supplier;
            if (create) {
                // Reseed before decoding so the public End biome source constructor runs Fabric's initializer.
                long selected = seed.orElseGet(() -> ThreadLocalRandom.current().nextLong());
                var generation = main.getWorldData().worldGenSettings().withSeed(false, OptionalLong.of(selected));
                var encoded = requireComplete(WorldGenSettings.CODEC.encodeStart(
                        RegistryOps.create(NbtOps.INSTANCE, main.registryAccess()), generation));
                supplier = (resources, configuration) -> {
                    var registries = RegistryAccess.builtinCopy();
                    var ops = RegistryOps.createAndLoad(NbtOps.INSTANCE, registries, resources);
                    var parsed = WorldGenSettings.CODEC.parse(ops, encoded);
                    var settings = new LevelSettings(name.value(), main.getDefaultGameType(), main.isHardcore(),
                            main.getWorldData().getDifficulty(), false, new GameRules(), configuration);
                    var data = new PrimaryLevelData(settings, requireComplete(parsed), parsed.lifecycle().add(registries.allElementsLifecycle()));
                    return Pair.of(data, registries.freeze());
                };
            } else {
                supplier = WorldStem.WorldDataSupplier.loadFromWorld(storage);
            }
            var stem = WorldStem.load(init, main.getWorldData()::getDataPackConfig, supplier,
                    Util.backgroundExecutor(), Runnable::run).join();
            *///?} else {
            PackRepository packs = new PackRepository(sink -> main.getPackRepository().getSelectedPacks().forEach(sink));
            var init = new WorldLoader.InitConfig(
                    new WorldLoader.PackConfig(packs, main.getWorldData().getDataConfiguration(), false, false),
                    //? if >=1.21.2 {
                    Commands.CommandSelection.DEDICATED, main.getFunctionCompilationPermissions());
                    //?} else {
                    /*Commands.CommandSelection.DEDICATED, main.getFunctionCompilationLevel());
                    *///?}
            final WorldLoader.WorldDataSupplier<WorldData> supplier;
            if (create) {
                var codec = WorldDimensions.CODEC.codec();
                var encoded = codec.encodeStart(RegistryOps.create(NbtOps.INSTANCE, main.registryAccess()),
                        //? if >=1.21.2 {
                        new WorldDimensions(main.registryAccess().lookupOrThrow(Registries.LEVEL_STEM)));
                        //?} else {
                        /*new WorldDimensions(main.registryAccess().registryOrThrow(Registries.LEVEL_STEM)));
                        *///?}
                //? if >=1.20.5 {
                var dimensions = encoded.getOrThrow();
                //?} else {
                /*var dimensions = Util.getOrThrow(encoded, IllegalStateException::new);
                *///?}
                var options = main.getWorldData().worldGenOptions().withSeed(seed);
                supplier = context -> {
                    var parsed = codec.parse(RegistryOps.create(NbtOps.INSTANCE, context.datapackWorldgen()), dimensions);
                    //? if >=1.20.5 {
                    var decoded = parsed.getOrThrow();
                    //?} else {
                    /*var decoded = Util.getOrThrow(parsed, IllegalStateException::new);
                    *///?}
                    //? if >=1.21.2 {
                    var baked = decoded.bake(context.datapackDimensions().lookupOrThrow(Registries.LEVEL_STEM));
                    //?} else {
                    /*var baked = decoded.bake(context.datapackDimensions().registryOrThrow(Registries.LEVEL_STEM));
                    *///?}
                    var configuration = context.dataConfiguration();
                    var settings = new LevelSettings(name.value(), main.getDefaultGameType(), main.isHardcore(),
                            //? if >=1.21.2 {
                            main.getWorldData().getDifficulty(), false, new GameRules(configuration.enabledFeatures()), configuration);
                            //?} else {
                            /*main.getWorldData().getDifficulty(), false, new GameRules(), configuration);
                            *///?}
                    var data = new PrimaryLevelData(settings, options, baked.specialWorldProperty(),
                            baked.lifecycle().add(context.datapackWorldgen().allRegistriesLifecycle()));
                    return new WorldLoader.DataLoadOutput<>(data, baked.dimensionsRegistryAccess());
                };
            } else {
                //? if >=1.20.2 {
                var saved = storage.getDataTag();
                supplier = context -> {
                    var data = LevelStorageSource.getLevelDataAndDimensions(saved, context.dataConfiguration(),
                            //? if >=1.21.2 {
                            context.datapackDimensions().lookupOrThrow(Registries.LEVEL_STEM), context.datapackWorldgen());
                            //?} else {
                            /*context.datapackDimensions().registryOrThrow(Registries.LEVEL_STEM), context.datapackWorldgen());
                            *///?}
                    return new WorldLoader.DataLoadOutput<>(data.worldData(), data.dimensions().dimensionsRegistryAccess());
                //?} else {
                /*supplier = context -> {
                    var data = storage.getDataTag(RegistryOps.create(NbtOps.INSTANCE, context.datapackWorldgen()),
                            context.dataConfiguration(), context.datapackDimensions().registryOrThrow(Registries.LEVEL_STEM),
                            context.datapackWorldgen().allRegistriesLifecycle());
                    if (data == null) throw new IllegalStateException("Could not read level.dat");
                    return new WorldLoader.DataLoadOutput<>(data.getFirst(), data.getSecond().dimensionsRegistryAccess());
                *///?}
                };
            }
            WorldStem stem = Util.<WorldStem>blockUntilDone(executor ->
                    WorldLoader.load(init, supplier, WorldStem::new, Util.backgroundExecutor(), executor)).join();
            //?}
            try {
                //? if <1.18 {
                /*var ops = RegistryReadOps.createAndLoad(NbtOps.INSTANCE, resources.getResourceManager(), registries);
                WorldData data;
                if (create) {
                    long selected = seed.orElseGet(() -> ThreadLocalRandom.current().nextLong());
                    var generation = main.getWorldData().worldGenSettings().withSeed(false, OptionalLong.of(selected));
                    var encoded = requireComplete(WorldGenSettings.CODEC.encodeStart(
                            RegistryWriteOps.create(NbtOps.INSTANCE, main.registryAccess()), generation));
                    var parsed = WorldGenSettings.CODEC.parse(ops, encoded);
                    var settings = new LevelSettings(name.value(), main.getDefaultGameType(), main.isHardcore(),
                            main.getWorldData().getDifficulty(), false, new GameRules(), configuration);
                    data = new PrimaryLevelData(settings, requireComplete(parsed), parsed.lifecycle());
                } else {
                    data = storage.getDataTag(ops, configuration);
                    if (data == null) throw new IllegalStateException("Could not read level.dat");
                }
                *///?} else if <1.19 {
                /*bindOwnedTags(stem.dataPackResources(), stem.registryAccess());
                *///?}
                return spin(thread -> {
                    thread.setName("World " + name);
                    //? if >=1.18 {
                    return new ChildServer(thread, name, main, storage, packs, stem, create, ready);
                    //?} else {
                    /*return new ChildServer(thread, name, main, storage, packs, registries, data, resources, create, ready);
                    *///?}
                });
            } catch (Throwable failure) {
                //? if >=1.18 {
                try (stem) { throw failure; }
                //?} else {
                /*try (resources) { throw failure; }
                *///?}
            }
        } catch (Throwable failure) {
            try (storage) { throw failure; }
        }
    }

    private static final ThreadLocal<ChildServer> CURRENT = new ThreadLocal<>();

    public static ChildServer current() { return CURRENT.get(); }
    private static final ThreadLocal<Boolean> HALTING = ThreadLocal.withInitial(() -> false);

    /** True while a child's {@link #halt} runs on the calling thread, including hooks other mods inject into it. */
    public static boolean halting() { return HALTING.get(); }

    @Override
    public void halt(boolean waitForShutdown) {
        boolean outer = HALTING.get();
        HALTING.set(true);
        try {
            super.halt(waitForShutdown);
        } finally {
            HALTING.set(outer);
        }
    }

    // Fabric fires SERVER_STARTING in runServer before it calls initServer.
    @Override
    protected void runServer() {
        CURRENT.set(this);
        super.runServer();
    }

    @Override
    protected boolean initServer() throws IOException {
        loadLevel();
        // level.dat marks the world as existing (WorldManager) before the first autosave.
        if (create) storageSource.saveDataTag(registryAccess(), worldData);
        return true;
    }

    void ready() {
        Consumer<ChildServer> publish = ready;
        ready = null;
        publish.accept(this);
    }
    Throwable startupFailure() { return startupFailure; }

    @Override public void onServerCrash(CrashReport report) {
        if (ready != null && startupFailure == null) startupFailure = report.getException();
    }

    @Override
    public void stopServer() {
        halt(false);
        if (startupFailure != null) {
            // Vanilla save assumes the overworld was fully initialized.
            try (var storage = storageSource; var packs = resources) {
                //? if >=1.21.2 {
                packetProcessor().close();
                //?}
                getConnection().stop();
                for (ServerLevel level : getAllLevels()) {
                    try {
                        level.close();
                    } catch (IOException failure) {
                        startupFailure.addSuppressed(failure);
                    }
                }
            } catch (Exception failure) {
                startupFailure.addSuppressed(failure);
            }
        } else {
            super.stopServer();
        }
    }

    //? if >=1.21.2 {
    @Override
    public <T> T getOrThrow(DataResourceStore.Key<T> key) {
        return ((FabricDataResourceStoreHolder) resources.managers()).fabric$getDataResourceStore().getOrThrow(key);
    }
    //?} else if >=1.18 {
    /*/^* Children never bind static-registry tags or refresh global caches (D28). ^/
    public static void bindOwnedTags(ReloadableServerResources resources, RegistryAccess registries) {
        var tags = ((ReloadableServerResourcesAccessor) resources).multickworld$tagManager();
        for (var result : tags.getResult()) {
            *///?}
            //? if >=1.18 && <1.19 {
            /*if (!Registry.REGISTRY.containsKey(result.key().location())) {
            *///?} else if >=1.19 && <1.21.2 {
            /*if (!net.minecraft.core.registries.BuiltInRegistries.REGISTRY.containsKey(result.key().location())) {
            *///?}
            //? if >=1.18 && <1.21.2 {
                /*ReloadableServerResourcesAccessor.multickworld$bindTags(registries, result);
            }
        }
    }
    *///?}

    //? if >=1.20.5 {
    @Override public Path getServerDirectory() { return getWorldPath(LevelResource.ROOT); }
    //?} else {
    /*@Override public java.io.File getServerDirectory() { return getWorldPath(LevelResource.ROOT).toFile(); }
    *///?}
    @Override public boolean isDedicatedServer() { return false; }
    @Override public boolean isPublished() { return false; }
    @Override public boolean shouldRconBroadcast() { return false; }
    @Override public boolean shouldInformAdmins() { return false; }
    //? if >=1.21.2 {
    @Override public boolean useNativeTransport() { return false; }
    //?} else {
    /*@Override public boolean isEpollEnabled() { return false; }
    @Override public boolean isCommandBlockEnabled() { return main.isCommandBlockEnabled(); }
    *///?}
    @Override public int getRateLimitPacketsPerSecond() { return 0; }
    @Override public int getMaxPlayers() { return main.getMaxPlayers(); }
    //? if >=1.19 {
    @Override public boolean enforceSecureProfile() { return main.enforceSecureProfile(); }
    @Override public Optional<ServerResourcePackInfo> getServerResourcePack() { return main.getServerResourcePack(); }
    //?} else {
    /*@Override public String getResourcePack() { return main.getResourcePack(); }
    @Override public String getResourcePackHash() { return main.getResourcePackHash(); }
    @Override public boolean isResourcePackRequired() { return main.isResourcePackRequired(); }
    @Override public net.minecraft.network.chat.Component getResourcePackPrompt() { return main.getResourcePackPrompt(); }
    *///?}
    //? if >=1.21.2 {
    @Override public boolean isSingleplayerOwner(NameAndId player) { return false; }
    @Override public LevelBasedPermissionSet operatorUserPermissions() { return main.operatorUserPermissions(); }
    @Override public PermissionSet getFunctionCompilationPermissions() { return main.getFunctionCompilationPermissions(); }
    //?} else {
    /*@Override public boolean isSingleplayerOwner(GameProfile player) { return false; }
    @Override public int getOperatorUserPermissionLevel() { return main.getOperatorUserPermissionLevel(); }
    @Override public int getFunctionCompilationLevel() { return main.getFunctionCompilationLevel(); }
    *///?}
    //? if >=1.20.5 {
    @Override public boolean isTickTimeLoggingEnabled() { return false; }
    @Override protected SampleLogger getTickTimeLogger() { throw new UnsupportedOperationException("Child has no tick sample subscribers"); }
    //?}
    //? if <1.18 {
    /*@Override public Optional<String> getModdedStatus() { return main.getModdedStatus(); }
    *///?}
    @Override public SystemReport fillServerSystemReport(SystemReport report) { return report; }
}
