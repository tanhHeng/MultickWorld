package com.multickworld.social;

import com.multickworld.text.Messages;
import com.multickworld.world.WorldManager;
import java.util.concurrent.RejectedExecutionException;
import java.util.function.Consumer;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.network.chat.ChatType;
import net.minecraft.network.chat.Component;
//? if >=1.19 {
import net.minecraft.network.chat.PlayerChatMessage;
//?} else {
/*import net.minecraft.network.chat.TranslatableComponent;
*///?}
import net.minecraft.server.MinecraftServer;

public final class GlobalChat {
    private GlobalChat() {
    }

    /** Mixin linkage for relaying a chat message after vanilla's local broadcast. */
    //? if >=1.19 {
    public static void relay(MinecraftServer origin, PlayerChatMessage message, ChatType.Bound bound) {
        send(bound.decorate(message.decoratedContent()), origin);
    //?} else {
    /*public static void relay(MinecraftServer origin, Component message, ChatType type) {
        if (type == ChatType.CHAT || (type == ChatType.SYSTEM && message instanceof TranslatableComponent text
                && (text.getKey().equals("chat.type.announcement") || text.getKey().equals("chat.type.emote")))) {
            send(message, origin);
        }
    *///?}
    }

    static void moved(MinecraftServer world, Component name) {
        var destination = WorldManager.get().nameOf(world);
        Messages.message("en_us", "multickworld.world.moved", name, destination).ifPresent(line -> log(world, line));
        deliver(null, player -> Messages.message(Messages.language(player), "multickworld.world.moved", name, destination)
                .ifPresent(line -> sendTo(player, line)));
    }

    static void announce(MinecraftServer origin, Component message) {
        log(origin, message);
        send(message, null);
    }

    private static void log(MinecraftServer origin, Component message) {
        //? if >=1.19 {
        origin.sendSystemMessage(message);
        //?} else {
        /*origin.sendMessage(message, net.minecraft.Util.NIL_UUID);
        *///?}

    }

    static void announceFakeLeave(MinecraftServer origin, Component message) {
        log(origin, message);
        // During deletion the same task moves the remaining players out of this world.
        for (var player : origin.getPlayerList().getPlayers()) sendTo(player, message);
        send(message, origin);
    }

    private static void send(Component message, MinecraftServer excluded) {
        deliver(excluded, player -> sendTo(player, message));
    }

    private static void sendTo(ServerPlayer player, Component message) {
        //? if >=1.19 {
        player.sendSystemMessage(message);
        //?} else {
        /*player.sendMessage(message, net.minecraft.Util.NIL_UUID);
        *///?}
    }

    private static void deliver(MinecraftServer excluded, Consumer<ServerPlayer> action) {
        WorldManager worlds = WorldManager.get();
        if (worlds == null) return;
        for (MinecraftServer world : worlds.running()) {
            if (world == excluded || !world.isRunning()) continue;
            try {
                world.execute(() -> {
                    if (!world.isSameThread() || !world.isRunning()) return;
                    world.getPlayerList().getPlayers().forEach(action);
                });
            } catch (RejectedExecutionException stopping) {
                // A stopping world no longer receives global messages.
            }
        }
    }
}
