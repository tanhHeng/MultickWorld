package com.multickworld.compat.carpet;

import carpettisaddition.CarpetTISAdditionServer;
import carpettisaddition.logging.loggers.lightqueue.LightQueueHUDLogger;
import carpettisaddition.logging.loggers.microtiming.MicroTimingLoggerManager;
import carpettisaddition.logging.loggers.microtiming.utils.MicroTimingUtil;
import carpettisaddition.logging.loggers.mobcapsLocal.MobcapsLocalLogger;
import carpettisaddition.logging.loggers.tickwarp.DefaultTickWarpInfo;
import com.llamalad7.mixinextras.injector.ModifyExpressionValue;
import com.llamalad7.mixinextras.injector.ModifyReturnValue;
import com.multickworld.world.ChildServer;
import net.minecraft.server.MinecraftServer;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(value = CarpetTISAdditionServer.class, remap = false)
abstract class CarpetTISAdditionServerMixin {
    @Inject(method = "onServerLoadedWorlds$TISCM", at = @At("HEAD"), cancellable = true)
    private void multickworld$loadWorldsOnlyOnMain(MinecraftServer server, CallbackInfo ci) {
        if (!(server instanceof ChildServer)) return;
        MicroTimingLoggerManager.attachServer(server);
        LightQueueHUDLogger.getInstance().attachServer(server);
        ci.cancel();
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

@Mixin(value = MicroTimingUtil.class, remap = false)
abstract class MicroTimingUtilMixin {
    @ModifyExpressionValue(method = "getSubscribedPlayers", require = 2, at = @At(value = "FIELD",
            target = "Lcarpettisaddition/CarpetTISAdditionServer;minecraft_server:Lnet/minecraft/server/MinecraftServer;"))
    private static MinecraftServer multickworld$subscribers(MinecraftServer main) {
        var child = ChildServer.current();
        return child == null ? main : child;
    }
}

@Mixin(value = MobcapsLocalLogger.class, remap = false)
abstract class MobcapsLocalLoggerMixin {
    @ModifyExpressionValue(method = "onHudUpdate", at = @At(value = "FIELD",
            target = "Lcarpettisaddition/CarpetTISAdditionServer;minecraft_server:Lnet/minecraft/server/MinecraftServer;"))
    private MinecraftServer multickworld$mobcaps(MinecraftServer main) {
        var child = ChildServer.current();
        return child == null ? main : child;
    }
}

@Mixin(value = DefaultTickWarpInfo.class, remap = false)
abstract class TickWarpInfoMixin {
    @ModifyExpressionValue(method = "trm", at = @At(value = "FIELD",
            target = "Lcarpettisaddition/CarpetTISAdditionServer;minecraft_server:Lnet/minecraft/server/MinecraftServer;"))
    private static MinecraftServer multickworld$tickManager(MinecraftServer main) {
        var child = ChildServer.current();
        return child == null ? main : child;
    }
}
