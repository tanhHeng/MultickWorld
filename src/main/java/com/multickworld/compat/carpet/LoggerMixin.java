package com.multickworld.compat.carpet;

import carpet.CarpetServer;
import carpet.logging.Logger;
import carpet.logging.LoggerRegistry;
import com.llamalad7.mixinextras.injector.wrapmethod.WrapMethod;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.multickworld.world.ChildServer;
import java.util.HashMap;
import java.util.Map;
import java.util.function.Supplier;
//? if >=1.19 {
import net.minecraft.network.chat.Component;
//?} else {
/*import net.minecraft.network.chat.BaseComponent;
*///?}
import net.minecraft.server.MinecraftServer;
import net.minecraft.world.entity.player.Player;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Redirect;

@Mixin(value = Logger.class, remap = false)
abstract class LoggerMixin {
    @Redirect(method = "playerFromName", at = @At(value = "FIELD",
            target = "Lcarpet/CarpetServer;minecraft_server:Lnet/minecraft/server/MinecraftServer;"))
    private MinecraftServer multickworld$sourceWorld() {
        var child = ChildServer.current();
        return child == null ? CarpetServer.minecraft_server : child;
    }

    @WrapMethod(method = "log(Lcarpet/logging/Logger$lMessage;)V")
    private void multickworld$perPlayer(Logger.lMessage message, Operation<Void> original) {
        synchronized (LoggerRegistry.class) { original.call(message); }
    }

    @WrapMethod(method = "log(Lcarpet/logging/Logger$lMessageIgnorePlayer;)V")
    private void multickworld$perOption(Logger.lMessageIgnorePlayer message, Operation<Void> original) {
        synchronized (LoggerRegistry.class) { original.call(message); }
    }

    @WrapMethod(method = "log(Ljava/util/function/Supplier;)V")
    //? if >=1.19 {
    private void multickworld$broadcast(Supplier<Component[]> message, Operation<Void> original) {
    //?} else {
    /*private void multickworld$broadcast(Supplier<BaseComponent[]> message, Operation<Void> original) {
    *///?}
        synchronized (LoggerRegistry.class) { original.call(message); }
    }

    @WrapMethod(method = "hasOnlineSubscribers")
    private boolean multickworld$hasSubscribers(Operation<Boolean> original) {
        synchronized (LoggerRegistry.class) { return original.call(); }
    }
}

@Mixin(value = LoggerRegistry.class, remap = false)
abstract class LoggerRegistryMixin {
    @WrapMethod(method = {"playerConnected", "playerDisconnected"})
    private static void multickworld$presence(Player player, Operation<Void> original) {
        synchronized (LoggerRegistry.class) { original.call(player); }
    }

    @WrapMethod(method = "subscribePlayer")
    private static void multickworld$subscribe(String player, String name, String option, Operation<Void> original) {
        synchronized (LoggerRegistry.class) { original.call(player, name, option); }
    }

    @WrapMethod(method = "unsubscribePlayer")
    private static void multickworld$unsubscribe(String player, String name, Operation<Void> original) {
        synchronized (LoggerRegistry.class) { original.call(player, name); }
    }

    @WrapMethod(method = "togglePlayerSubscription")
    private static boolean multickworld$toggle(String player, String name, Operation<Boolean> original) {
        synchronized (LoggerRegistry.class) { return original.call(player, name); }
    }

    @WrapMethod(method = "getPlayerSubscriptions")
    private static Map<String, String> multickworld$subscriptions(String player, Operation<Map<String, String>> original) {
        if (Thread.holdsLock(LoggerRegistry.class)) return original.call(player);
        synchronized (LoggerRegistry.class) {
            var subscriptions = original.call(player);
            // The command and addons read this after leaving the registry. Options can be null.
            return subscriptions == null ? null : new HashMap<>(subscriptions);
        }
    }

    @WrapMethod(method = "stopLoggers")
    private static void multickworld$stop(Operation<Void> original) {
        synchronized (LoggerRegistry.class) { original.call(); }
    }
}
