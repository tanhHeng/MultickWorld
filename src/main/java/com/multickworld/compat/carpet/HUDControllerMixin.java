package com.multickworld.compat.carpet;

import carpet.logging.HUDController;
import carpet.logging.Logger;
import carpet.logging.LoggerRegistry;
import carpettisaddition.CarpetTISAdditionSettings;
import com.llamalad7.mixinextras.injector.wrapmethod.WrapMethod;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.multickworld.world.ChildServer;
import java.util.Collection;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.function.Supplier;
import net.fabricmc.loader.api.FabricLoader;
import net.minecraft.network.chat.Component;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerPlayer;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Redirect;

@Mixin(value = HUDController.class, remap = false)
abstract class HUDControllerMixin {
    @Unique private static final boolean multickworld$tis = FabricLoader.getInstance().isModLoaded("carpet-tis-addition");
    @Unique private static Component[] multickworld$packets = new Component[0];

    @WrapMethod(method = "update_hud")
    private static void multickworld$refresh(MinecraftServer server, List<ServerPlayer> force, Operation<Void> original) {
        int interval = multickworld$tis ? CarpetTISAdditionSettings.HUDLoggerUpdateInterval : 20;
        if (force == null && server.getTickCount() % interval != 0) return;
        // Carpet clears, populates and sends one shared player_huds map per refresh.
        synchronized (LoggerRegistry.class) {
            if (server instanceof ChildServer && force == null) {
                var players = server.getPlayerList().getPlayers();
                int i = 0;
                while (i < players.size() && LoggerRegistry.getPlayerSubscriptions(players.get(i).getScoreboardName()) == null) i++;
                if (i == players.size()) return;
            }
            original.call(server, force);
        }
    }

    // Scarpet can retain a detached player whose connection has moved to a different server.
    @Redirect(method = "update_hud", at = @At(value = "INVOKE", target = "Ljava/util/Set;addAll(Ljava/util/Collection;)Z"))
    private static boolean multickworld$forceLocal(Set<ServerPlayer> targets, Collection<ServerPlayer> force,
            MinecraftServer server, List<ServerPlayer> players) {
        boolean changed = false;
        for (ServerPlayer player : force) {
            if (server.getPlayerList().getPlayer(player.getUUID()) == player) changed |= targets.add(player);
        }
        return changed;
    }

    @Redirect(method = "lambda$update_hud$0", at = @At(value = "FIELD", target = "Lcarpet/logging/HUDController;scarpet_footers:Ljava/util/Map;"))
    private static Map<String, Component> multickworld$footers() {
        return ChildServer.current() == null ? HUDController.scarpet_footers : Map.of();
    }

    @Redirect(method = "update_hud", at = @At(value = "FIELD", target = "Lcarpet/logging/HUDController;scarpet_headers:Ljava/util/Map;"))
    private static Map<String, Component> multickworld$headers() {
        return ChildServer.current() == null ? HUDController.scarpet_headers : Map.of();
    }

    // Only main samples and resets the shared network counters, even if all subscribers are in children.
    @Redirect(method = "update_hud", at = @At(value = "INVOKE", ordinal = 1,
            target = "Lcarpet/logging/Logger;log(Ljava/util/function/Supplier;)V"))
    private static void multickworld$packetSample(Logger logger, Supplier<Component[]> sample) {
        if (ChildServer.current() == null) multickworld$packets = sample.get();
        logger.log(() -> multickworld$packets);
    }
}
