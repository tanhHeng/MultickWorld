package com.multickworld.compat.carpet;

import carpet.CarpetServer;
import carpettisaddition.CarpetTISAdditionServer;
import carpettisaddition.commands.lifetime.LifeTimeTracker;
import carpettisaddition.commands.lifetime.LifeTimeWorldTracker;
import carpettisaddition.commands.lifetime.interfaces.ServerWorldWithLifeTimeTracker;
import carpettisaddition.logging.loggers.entityIdCounter.EntityIdCounterHUDLogger;
import carpettisaddition.helpers.rule.persistentLoggerSubscription.LoggerSubscriptionStorage;
import carpettisaddition.logging.loggers.lightqueue.LightQueueHUDLogger;
import carpettisaddition.logging.loggers.microtiming.MicroTimingLoggerManager;
import carpettisaddition.logging.loggers.microtiming.marker.MicroTimingMarkerManager;
import carpettisaddition.logging.loggers.microtiming.utils.MicroTimingUtil;
//? if >=1.18 {
import carpettisaddition.logging.loggers.mobcapsLocal.MobcapsLocalLogger;
//?}
import carpettisaddition.logging.loggers.tickwarp.DefaultTickWarpInfo;
import carpettisaddition.utils.GameUtils;
//? if >=1.18 {
import carpettisaddition.utils.compat.DimensionWrapper;
//?}
import com.llamalad7.mixinextras.injector.ModifyExpressionValue;
import com.llamalad7.mixinextras.injector.ModifyReturnValue;
import com.multickworld.world.ChildServer;
//? if >=1.18 {
import java.util.HashMap;
//?}
import java.util.LinkedHashMap;
import java.util.Map;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
//? if >=1.18 {
import net.minecraft.world.level.LocalMobCapCalculator;
//?}
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(value = CarpetTISAdditionServer.class, remap = false)
abstract class CarpetTISAdditionServerMixin {
    // TIS otherwise reads the file lazily during the first locked registry change.
    @Inject(method = "onServerLoaded", at = @At("RETURN"))
    private void multickworld$loadSubscriptions(MinecraftServer server, CallbackInfo ci) {
        LoggerSubscriptionStorage.getInstance().load();
    }

    @Inject(method = "onServerLoadedWorlds$TISCM", at = @At("HEAD"), cancellable = true)
    private void multickworld$loadWorldsOnlyOnMain(MinecraftServer server, CallbackInfo ci) {
        if (!(server instanceof ChildServer)) return;
        MicroTimingLoggerManager.attachServer(server);
        LightQueueHUDLogger.getInstance().attachServer(server);
        ci.cancel();
    }
}

@Mixin(value = CarpetServer.class, remap = false)
abstract class TISChildTickMixin {
    // Run before CarpetServerMixin cancels the child tick.
    @Inject(method = "tick", at = @At("HEAD"), order = 900)
    private static void multickworld$tickLoggers(MinecraftServer server, CallbackInfo ci) {
        if (!(server instanceof ChildServer)) return;
        EntityIdCounterHUDLogger.getInstance().tick();
        LightQueueHUDLogger.getInstance().tick();
        MicroTimingMarkerManager.getInstance().tick();
    }
}

@Mixin(value = GameUtils.class, remap = false)
abstract class GameUtilsMixin {
    @ModifyExpressionValue(method = "getPlayerFromName", at = @At(value = "FIELD",
            target = "Lcarpettisaddition/CarpetTISAdditionServer;minecraft_server:Lnet/minecraft/server/MinecraftServer;"))
    private static MinecraftServer multickworld$subscriptionOwner(MinecraftServer main) {
        var child = ChildServer.current();
        return child == null ? main : child;
    }
}

@Mixin(value = LifeTimeTracker.class, remap = false)
abstract class LifeTimeTrackerMixin {
    // Each level already owns its tracker. TIS indexes only main's levels at startup.
    @Unique private static final ThreadLocal<Map<ServerLevel, LifeTimeWorldTracker>> multickworld$trackers =
            ThreadLocal.withInitial(() -> {
                var trackers = new LinkedHashMap<ServerLevel, LifeTimeWorldTracker>();
                for (ServerLevel level : ChildServer.current().getAllLevels()) {
                    trackers.put(level, ((ServerWorldWithLifeTimeTracker) level).getLifeTimeWorldTracker$TISCM());
                }
                return trackers;
            });

    @ModifyExpressionValue(method = {"getTracker", "getAvailableEntityType"}, require = 2, at = @At(value = "FIELD",
            target = "Lcarpettisaddition/commands/lifetime/LifeTimeTracker;trackers:Ljava/util/Map;"))
    private Map<ServerLevel, LifeTimeWorldTracker> multickworld$levels(Map<ServerLevel, LifeTimeWorldTracker> main) {
        return ChildServer.current() == null ? main : multickworld$trackers.get();
    }
}

@Mixin(value = LightQueueHUDLogger.class, remap = false)
abstract class LightQueueHUDLoggerMixin {
    @Unique private static final ThreadLocal<LightQueueHUDLogger> multickworld$queues =
            ThreadLocal.withInitial(LightQueueHUDLogger::new);

    @ModifyReturnValue(method = "getInstance", at = @At("RETURN"))
    private static LightQueueHUDLogger multickworld$currentQueues(LightQueueHUDLogger main) {
        return ChildServer.current() == null ? main : multickworld$queues.get();
    }
}

@Mixin(value = MicroTimingLoggerManager.class, remap = false)
abstract class MicroTimingLoggerManagerMixin {
    // The manager binds its level loggers at load and drains their messages at tick boundaries.
    @Unique private static final ThreadLocal<MicroTimingLoggerManager> multickworld$manager = new ThreadLocal<>();

    @Inject(method = "attachServer", at = @At("HEAD"), cancellable = true)
    private static void multickworld$attachChild(MinecraftServer server, CallbackInfo ci) {
        if (!(server instanceof ChildServer)) return;
        multickworld$manager.set(new MicroTimingLoggerManager(server));
        ci.cancel();
    }

    @ModifyExpressionValue(method = {"isLoggerActivated", "getInstance", "getInstanceOptional", "getWorldLogger",
            "setTickStage(Lcarpettisaddition/logging/loggers/microtiming/enums/TickStage;)V",
            "setSubTickStage(Lcarpettisaddition/logging/loggers/microtiming/tickphase/substages/AbstractSubStage;)V",
            "flushMessages"}, require = 15, at = @At(value = "FIELD",
            target = "Lcarpettisaddition/logging/loggers/microtiming/MicroTimingLoggerManager;instance:Lcarpettisaddition/logging/loggers/microtiming/MicroTimingLoggerManager;"))
    private static MicroTimingLoggerManager multickworld$currentManager(MicroTimingLoggerManager main) {
        return ChildServer.current() == null ? main : multickworld$manager.get();
    }
}

@Mixin(value = MicroTimingMarkerManager.class, remap = false)
abstract class MicroTimingMarkerManagerMixin {
    @Unique private static final ThreadLocal<MicroTimingMarkerManager> multickworld$markers =
            ThreadLocal.withInitial(MicroTimingMarkerManager::new);

    @ModifyReturnValue(method = "getInstance", at = @At("RETURN"))
    private static MicroTimingMarkerManager multickworld$currentMarkers(MicroTimingMarkerManager main) {
        return ChildServer.current() == null ? main : multickworld$markers.get();
    }
}

@Mixin(value = MicroTimingUtil.class, remap = false)
abstract class MicroTimingUtilMixin {
    @ModifyExpressionValue(method = "getSubscribedPlayers", require = 2, at = @At(value = "FIELD",
            target = "Lcarpettisaddition/CarpetTISAdditionServer;minecraft_server:Lnet/minecraft/server/MinecraftServer;"))
    private static MinecraftServer multickworld$subscribers(MinecraftServer main) {
        var child = ChildServer.current();
        return child == null ? main : child;
    }
}

//? if >=1.18 {
@Mixin(value = MobcapsLocalLogger.class, remap = false)
abstract class MobcapsLocalLoggerMixin {
    @Unique private static final ThreadLocal<Map<DimensionWrapper, LocalMobCapCalculator>> multickworld$cappers =
            ThreadLocal.withInitial(HashMap::new);

    @ModifyExpressionValue(method = {"setCapper", "withLocalMobcapContext"}, require = 2, at = @At(value = "FIELD",
            target = "Lcarpettisaddition/logging/loggers/mobcapsLocal/MobcapsLocalLogger;capperMap:Ljava/util/Map;"))
    private Map<DimensionWrapper, LocalMobCapCalculator> multickworld$currentCappers(Map<DimensionWrapper, LocalMobCapCalculator> main) {
        return ChildServer.current() == null ? main : multickworld$cappers.get();
    }

    @ModifyExpressionValue(method = "onHudUpdate", at = @At(value = "FIELD",
            target = "Lcarpettisaddition/CarpetTISAdditionServer;minecraft_server:Lnet/minecraft/server/MinecraftServer;"))
    private MinecraftServer multickworld$mobcaps(MinecraftServer main) {
        var child = ChildServer.current();
        return child == null ? main : child;
    }
}

@Mixin(targets = "carpettisaddition.logging.loggers.mobcapsLocal.MobcapsLocalLogger$1", remap = false)
abstract class MobcapsLocalOptionsMixin {
    @ModifyExpressionValue(method = "getOptions", at = @At(value = "FIELD",
            target = "Lcarpettisaddition/CarpetTISAdditionServer;minecraft_server:Lnet/minecraft/server/MinecraftServer;"))
    private MinecraftServer multickworld$players(MinecraftServer main) {
        var child = ChildServer.current();
        return child == null ? main : child;
    }
}
//?}

@Mixin(value = DefaultTickWarpInfo.class, remap = false)
abstract class TickWarpInfoMixin {
    //? if >=1.20 {
    @ModifyExpressionValue(method = "trm", at = @At(value = "FIELD",
            target = "Lcarpettisaddition/CarpetTISAdditionServer;minecraft_server:Lnet/minecraft/server/MinecraftServer;"))
    private static MinecraftServer multickworld$tickManager(MinecraftServer main) {
        var child = ChildServer.current();
        return child == null ? main : child;
    }
    //?}
}
