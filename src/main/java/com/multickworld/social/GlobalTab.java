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
//? if >=1.19 {
import net.minecraft.network.protocol.game.ClientboundPlayerInfoRemovePacket;
import net.minecraft.network.protocol.game.ClientboundPlayerInfoUpdatePacket;
import net.minecraft.network.protocol.game.ClientboundPlayerInfoUpdatePacket.Action;
//?} else {
/*import com.mojang.authlib.GameProfile;
import net.minecraft.network.protocol.game.ClientboundPlayerInfoPacket;
import net.minecraft.network.protocol.game.ClientboundPlayerInfoPacket.Action;
*///?}
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.server.players.PlayerList;

public final class GlobalTab {
    private static final Set<MinecraftServer> PENDING = ConcurrentHashMap.newKeySet();
    //? if >=1.19 {
    private static final EnumSet<Action> ACTIONS = EnumSet.of(Action.ADD_PLAYER, Action.UPDATE_GAME_MODE,
            //? if >=1.21.2 {
            Action.UPDATE_LISTED, Action.UPDATE_LATENCY, Action.UPDATE_DISPLAY_NAME, Action.UPDATE_HAT,
            Action.UPDATE_LIST_ORDER);
            //?} else {
            /*Action.UPDATE_LISTED, Action.UPDATE_LATENCY, Action.UPDATE_DISPLAY_NAME);
            *///?}
    //?}

    private GlobalTab() {
    }

    public static void install() {
        ServerLifecycleEvents.SERVER_STOPPED.register(PENDING::remove);
    }

    //? if >=1.19 {
    static ClientboundPlayerInfoUpdatePacket packet(ServerPlayer player) {
        return new ClientboundPlayerInfoUpdatePacket(ACTIONS, List.of(player));
    //?} else {
    /*public static ClientboundPlayerInfoPacket remove(Iterable<UUID> ids) {
        var packet = new ClientboundPlayerInfoPacket(Action.REMOVE_PLAYER, List.of());
        for (UUID id : ids) {
            packet.getEntries().add(new ClientboundPlayerInfoPacket.PlayerUpdate(new GameProfile(id, null), 0, null, null));
        }
        return packet;
    }

    static ClientboundPlayerInfoPacket packet(ServerPlayer player) {
        return new ClientboundPlayerInfoPacket(Action.ADD_PLAYER, player);
    *///?}
    }

    /** Mixin linkage for refreshing foreign entries from the owning world's players. */
    //? if >=1.19 {
    public static void refresh(PlayerList list, ClientboundPlayerInfoUpdatePacket packet) {
        if (packet.actions().contains(Action.ADD_PLAYER)) return;
    //?} else {
    /*public static void refresh(PlayerList list, ClientboundPlayerInfoPacket packet) {
        if (packet.getAction() == Action.ADD_PLAYER || packet.getAction() == Action.REMOVE_PLAYER) return;
    *///?}
        boolean refreshed = false;
        //? if >=1.19 {
        for (var entry : packet.entries()) {
            var player = list.getPlayer(entry.profileId());
        //?} else {
        /*for (var entry : packet.getEntries()) {
            var player = list.getPlayer(entry.getProfile().getId());
        *///?}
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
                //? if >=1.18 {
                world.executeIfPossible(() -> {
                //?} else {
                /*WorldManager.executeIfPossible(world, () -> {
                *///?}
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
            //? if >=1.19 {
            if (removed != null) player.connection.send(new ClientboundPlayerInfoRemovePacket(removed));
            //?} else {
            /*if (removed != null) player.connection.send(remove(removed));
            *///?}
            for (var entry : placements.entrySet()) {
                var foreign = entry.getValue();
                if (foreign.world() != world && sent.put(entry.getKey(), foreign.packet()) != foreign.packet()) {
                    player.connection.send(foreign.packet());
                }
            }
        }
    }
}
