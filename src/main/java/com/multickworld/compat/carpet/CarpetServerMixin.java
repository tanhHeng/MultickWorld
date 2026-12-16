package com.multickworld.compat.carpet;

import carpet.CarpetServer;
import carpet.logging.HUDController;
import carpet.logging.LoggerRegistry;
import carpet.script.external.Carpet;
import carpettisaddition.logging.loggers.lightqueue.LightQueueHUDLogger;
import carpettisaddition.logging.loggers.microtiming.marker.MicroTimingMarkerManager;
import com.multickworld.world.ChildServer;
import net.fabricmc.loader.api.FabricLoader;
import net.minecraft.network.chat.Component;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerPlayer;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(value = CarpetServer.class, remap = false)
abstract class CarpetServerMixin {
    @Unique private static final boolean multickworld$tis = FabricLoader.getInstance().isModLoaded("carpet-tis-addition");

    // Run before TIS's HEAD injection, which also captures the server globally.
    @Inject(method = "onServerLoaded", at = @At("HEAD"), cancellable = true, order = 900)
    private static void multickworld$skipChildLoad(MinecraftServer server, CallbackInfo ci) {
        if (!(server instanceof ChildServer)) return;
        Carpet.MinecraftServer_addScriptServer(server, CarpetServer.scriptServer);
        ci.cancel();
    }

    @Inject(method = "tick", at = @At("HEAD"), cancellable = true)
    private static void multickworld$tickChild(MinecraftServer server, CallbackInfo ci) {
        if (!(server instanceof ChildServer)) return;
        //? if <1.20.2 {
        /*((carpet.fakes.MinecraftServerInterface) server).getTickRateManager().tick();
        carpet.CarpetSettings.impendingFillSkipUpdates.set(false);
        *///?}
        if (server.getPlayerCount() != 0) HUDController.update_hud(server, null);
        if (multickworld$tis) {
            LightQueueHUDLogger.getInstance().tick();
            MicroTimingMarkerManager.getInstance().tick();
        }
        ci.cancel();
    }

    @Inject(method = {"onServerLoadedWorlds", "onServerClosed", "onServerDoneClosing", "onReload"},
            at = @At("HEAD"), cancellable = true)
    private static void multickworld$runOnlyOnMain(MinecraftServer server, CallbackInfo ci) {
        if (server instanceof ChildServer) ci.cancel();
    }

    @Inject(method = "onPlayerLoggedIn", at = @At("HEAD"), cancellable = true)
    private static void multickworld$joinChild(ServerPlayer player, CallbackInfo ci) {
        if (!(player.level().getServer() instanceof ChildServer)) return;
        HUDController.clearPlayer(player);
        LoggerRegistry.playerConnected(player);
        ci.cancel();
    }

    //? if >=1.20.2 {
    @Inject(method = "onPlayerLoggedOut", at = @At("HEAD"), cancellable = true)
    //?} else {
    /*@Inject(method = "onPlayerLoggedOut(Lnet/minecraft/server/level/ServerPlayer;Lnet/minecraft/network/chat/Component;)V",
            at = @At("HEAD"), cancellable = true)
    *///?}
    private static void multickworld$leaveChild(ServerPlayer player, Component reason, CallbackInfo ci) {
        if (!(player.level().getServer() instanceof ChildServer child)) return;
        // A shadow can join before the original socket finishes disconnecting.
        if (child.getPlayerList().getPlayer(player.getUUID()) == player) LoggerRegistry.playerDisconnected(player);
        ci.cancel();
    }
}
