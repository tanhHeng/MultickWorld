package com.multickworld.social;

import com.multickworld.world.WorldManager;
import java.util.concurrent.RejectedExecutionException;
import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.ChatType;
import net.minecraft.network.chat.Component;
//? if >=1.19 {
import net.minecraft.network.chat.PlayerChatMessage;
//?} else {
/*import net.minecraft.network.chat.TextComponent;
import net.minecraft.network.chat.TranslatableComponent;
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

    static Component moved(MinecraftServer world, Component name) {
        //? if >=1.19 {
        return Component.empty().append(name).append(" moved to world " + WorldManager.get().nameOf(world))
        //?} else {
        /*return new TextComponent("").append(name).append(" moved to world " + WorldManager.get().nameOf(world))
        *///?}
                .withStyle(ChatFormatting.YELLOW);
    }

    static void announce(MinecraftServer origin, Component message) {
        //? if >=1.19 {
        origin.sendSystemMessage(message);
        //?} else {
        /*origin.sendMessage(message, net.minecraft.Util.NIL_UUID);
        *///?}
        send(message, null);
    }

    static void announceFakeLeave(MinecraftServer origin, Component message) {
        //? if >=1.19 {
        origin.sendSystemMessage(message);
        //?} else {
        /*origin.sendMessage(message, net.minecraft.Util.NIL_UUID);
        *///?}
        // During deletion the same task moves the remaining players out of this world.
        //? if >=1.19 {
        for (var player : origin.getPlayerList().getPlayers()) player.sendSystemMessage(message);
        //?} else {
        /*for (var player : origin.getPlayerList().getPlayers()) player.sendMessage(message, net.minecraft.Util.NIL_UUID);
        *///?}
        send(message, origin);
    }

    private static void send(Component message, MinecraftServer excluded) {
        WorldManager worlds = WorldManager.get();
        if (worlds == null) return;
        for (MinecraftServer world : worlds.running()) {
            if (world == excluded || !world.isRunning()) continue;
            try {
                world.execute(() -> {
                    if (!world.isSameThread() || !world.isRunning()) return;
                    //? if >=1.19 {
                    for (var player : world.getPlayerList().getPlayers()) player.sendSystemMessage(message);
                    //?} else {
                    /*for (var player : world.getPlayerList().getPlayers()) player.sendMessage(message, net.minecraft.Util.NIL_UUID);
                    *///?}
                });
            } catch (RejectedExecutionException stopping) {
                // A stopping world no longer receives global messages.
            }
        }
    }
}
