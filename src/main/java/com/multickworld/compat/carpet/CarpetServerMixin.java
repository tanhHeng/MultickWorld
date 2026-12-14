package com.multickworld.compat.carpet;

import carpet.CarpetServer;
import carpet.script.external.Carpet;
import com.multickworld.world.ChildServer;
import net.minecraft.network.chat.Component;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerPlayer;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(value = CarpetServer.class, remap = false)
abstract class CarpetServerMixin {
    // Run before TIS's HEAD injection, which also captures the server globally.
    @Inject(method = "onServerLoaded", at = @At("HEAD"), cancellable = true, order = 900)
    private static void multickworld$skipChildLoad(MinecraftServer server, CallbackInfo ci) {
        if (!(server instanceof ChildServer)) return;
        Carpet.MinecraftServer_addScriptServer(server, CarpetServer.scriptServer);
        ci.cancel();
    }

    //? if >=1.20.2 {
    @Inject(method = {"onServerLoadedWorlds", "tick", "onServerClosed", "onServerDoneClosing", "onReload"},
    //?} else {
    /*@Inject(method = "tick", at = @At("HEAD"), cancellable = true)
    private static void multickworld$tickChild(MinecraftServer server, CallbackInfo ci) {
        if (!(server instanceof ChildServer)) return;
        ((carpet.fakes.MinecraftServerInterface) server).getTickRateManager().tick();
        carpet.CarpetSettings.impendingFillSkipUpdates.set(false);
        ci.cancel();
    }

    @Inject(method = {"onServerLoadedWorlds", "onServerClosed", "onServerDoneClosing", "onReload"},
    *///?}
            at = @At("HEAD"), cancellable = true)
    private static void multickworld$runOnlyOnMain(MinecraftServer server, CallbackInfo ci) {
        if (server instanceof ChildServer) ci.cancel();
    }

    @Inject(method = "onPlayerLoggedIn", at = @At("HEAD"), cancellable = true)
    private static void multickworld$joinOnlyOnMain(ServerPlayer player, CallbackInfo ci) {
        if (player.level().getServer() instanceof ChildServer) ci.cancel();
    }

    //? if >=1.20.2 {
    @Inject(method = "onPlayerLoggedOut", at = @At("HEAD"), cancellable = true)
    //?} else {
    /*@Inject(method = "onPlayerLoggedOut(Lnet/minecraft/server/level/ServerPlayer;Lnet/minecraft/network/chat/Component;)V",
            at = @At("HEAD"), cancellable = true)
    *///?}
    private static void multickworld$leaveOnlyOnMain(ServerPlayer player, Component reason, CallbackInfo ci) {
        if (player.level().getServer() instanceof ChildServer) ci.cancel();
    }
}
