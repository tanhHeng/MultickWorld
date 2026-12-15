package com.multickworld.social;

import com.multickworld.world.WorldManager;
import java.util.concurrent.RejectedExecutionException;
import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.ChatType;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.PlayerChatMessage;
import net.minecraft.server.MinecraftServer;

public final class GlobalChat {
    private GlobalChat() {
    }

    /** Mixin linkage for relaying a chat message after vanilla's local broadcast. */
    public static void relay(MinecraftServer origin, PlayerChatMessage message, ChatType.Bound bound) {
        send(bound.decorate(message.decoratedContent()), origin);
    }

    static Component moved(MinecraftServer world, Component name) {
        return Component.empty().append(name).append(" moved to world " + WorldManager.get().nameOf(world))
                .withStyle(ChatFormatting.YELLOW);
    }

    static void announce(MinecraftServer origin, Component message) {
        origin.sendSystemMessage(message);
        send(message, null);
    }

    static void announceFakeLeave(MinecraftServer origin, Component message) {
        origin.sendSystemMessage(message);
        // During deletion the same task moves the remaining players out of this world.
        for (var player : origin.getPlayerList().getPlayers()) player.sendSystemMessage(message);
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
                    for (var player : world.getPlayerList().getPlayers()) player.sendSystemMessage(message);
                });
            } catch (RejectedExecutionException stopping) {
                // A stopping world no longer receives global messages.
            }
        }
    }
}
