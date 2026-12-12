package com.multickworld.social;

import com.multickworld.world.WorldManager;
import java.util.ArrayList;
import java.util.EnumSet;
import java.util.List;
import java.util.Set;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.RejectedExecutionException;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerLifecycleEvents;
import net.minecraft.network.protocol.game.ClientboundPlayerInfoRemovePacket;
import net.minecraft.network.protocol.game.ClientboundPlayerInfoUpdatePacket;
import net.minecraft.network.protocol.game.ClientboundPlayerInfoUpdatePacket.Action;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.server.players.PlayerList;

public final class GlobalTab {
    private static final Set<MinecraftServer> PENDING = ConcurrentHashMap.newKeySet();
    private static final EnumSet<Action> ACTIONS = EnumSet.of(Action.ADD_PLAYER, Action.UPDATE_GAME_MODE,
            //? if >=1.21.2 {
            Action.UPDATE_LISTED, Action.UPDATE_LATENCY, Action.UPDATE_DISPLAY_NAME, Action.UPDATE_HAT,
            Action.UPDATE_LIST_ORDER);
            //?} else {
            /*Action.UPDATE_LISTED, Action.UPDATE_LATENCY, Action.UPDATE_DISPLAY_NAME);
            *///?}

    private GlobalTab() {
    }

    public static void install() {
        ServerLifecycleEvents.SERVER_STOPPED.register(PENDING::remove);
    }

    static ClientboundPlayerInfoUpdatePacket packet(ServerPlayer player) {
        return new ClientboundPlayerInfoUpdatePacket(ACTIONS, List.of(player));
    }

    /** Mixin linkage for refreshing foreign entries from the owning world's players. */
    public static void refresh(PlayerList list, ClientboundPlayerInfoUpdatePacket packet) {
        if (packet.actions().contains(Action.ADD_PLAYER)) return;
        boolean refreshed = false;
        for (var entry : packet.entries()) {
            var player = list.getPlayer(entry.profileId());
            if (player != null) refreshed |= Presence.refresh(player);
        }
        if (refreshed) changed();
    }

    static void changed() {
        WorldManager worlds = WorldManager.get();
        if (worlds == null) return;
        for (MinecraftServer world : worlds.running()) {
            if (!world.isRunning() || !PENDING.add(world)) continue;
            try {
                world.executeIfPossible(() -> {
                    // Changes after this point can queue another pass while this pass is running.
                    PENDING.remove(world);
                    if (world.isSameThread() && world.isRunning()) reconcile(world);
                });
            } catch (RejectedExecutionException stopping) {
                PENDING.remove(world);
            }
        }
    }

    private static void reconcile(MinecraftServer world) {
        var players = world.getPlayerList().getPlayers();
        if (players.isEmpty()) return;
        var placements = Presence.placements();
        for (ServerPlayer player : players) {
            var local = placements.get(player.getUUID());
            if (local == null || local.world() != world) continue;
            var sent = local.sent();
            List<UUID> removed = null;
            for (var it = sent.keySet().iterator(); it.hasNext();) {
                UUID id = it.next();
                var current = placements.get(id);
                if (current != null && current.world() != world) continue;
                it.remove();
                if (current != null) continue; // Vanilla now owns this entry.
                if (removed == null) removed = new ArrayList<>();
                removed.add(id);
            }
            if (removed != null) player.connection.send(new ClientboundPlayerInfoRemovePacket(removed));
            for (var entry : placements.entrySet()) {
                var foreign = entry.getValue();
                if (foreign.world() != world && sent.put(entry.getKey(), foreign.packet()) != foreign.packet()) {
                    player.connection.send(foreign.packet());
                }
            }
        }
    }
}
