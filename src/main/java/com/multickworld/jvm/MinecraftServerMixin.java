package com.multickworld.jvm;

import com.multickworld.MultickWorld;
import com.multickworld.world.WorldManager;
import java.util.Collection;
import java.util.List;
import java.util.concurrent.CompletableFuture;
import java.util.stream.Collectors;
import net.minecraft.network.chat.Component;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.dedicated.DedicatedServer;
//? if >=1.21.2 {
import net.minecraft.server.players.NameAndId;
//?} else {
/*import com.mojang.authlib.GameProfile;
*///?}
import net.minecraft.server.players.StoredUserEntry;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Mixin(MinecraftServer.class)
abstract class MinecraftServerMixin {
    @Inject(method = "reloadResources", at = @At("RETURN"))
    private void multickworld$reloadChildren(Collection<String> packs, CallbackInfoReturnable<CompletableFuture<Void>> cir) {
        if (!((Object) this instanceof DedicatedServer main)) return;
        WorldManager worlds = WorldManager.get();
        if (worlds == null) return;
        cir.getReturnValue().thenRun(() -> main.execute(() -> {
            if (!main.isSameThread() || !main.isRunning()) return;
            MultickWorld.LOGGER.info("Reloaded resources for world main");
            for (MinecraftServer child : worlds.running()) {
                if (child == main) continue;
                child.execute(() -> {
                    if (!child.isSameThread() || !child.isRunning()) return;
                    child.getPackRepository().reload();
                    child.reloadResources(main.getPackRepository().getSelectedIds()).whenComplete((unused, failure) -> {
                        if (failure == null) MultickWorld.LOGGER.info("Reloaded resources for world {}", worlds.nameOf(child));
                        else MultickWorld.LOGGER.error("Failed to reload resources for world {}", worlds.nameOf(child), failure);
                    });
                });
            }
        }));
    }

    @Inject(method = "kickUnlistedPlayers", at = @At("TAIL"))
    private void multickworld$kickUnlistedChildren(CallbackInfo ci) {
        //? if >=1.21.2 {
        if (!((Object) this instanceof DedicatedServer main) || !main.isEnforceWhitelist() || !main.isUsingWhitelist()) return;
        //?} else {
        /*if (!((Object) this instanceof DedicatedServer main) || !main.isEnforceWhitelist()) return;
        *///?}
        WorldManager worlds = WorldManager.get();
        var running = worlds.running();
        if (running.size() == 1) return;
        var allowed = main.getPlayerList().getWhiteList().getEntries().stream()
                //? if >=1.21.2 {
                .map(StoredUserEntry::getUser).map(NameAndId::id).collect(Collectors.toSet());
                //?} else {
                /*.map(StoredUserEntry::getUser).map(GameProfile::getId).collect(Collectors.toSet());
                *///?}
        for (MinecraftServer child : running) {
            if (child == main) continue;
            child.execute(() -> {
                if (!child.isSameThread()) return;
                for (var player : List.copyOf(child.getPlayerList().getPlayers())) {
                    if (!allowed.contains(player.getUUID())) {
                        //? if >=1.19 {
                        player.connection.disconnect(Component.translatable("multiplayer.disconnect.not_whitelisted"));
                        //?} else {
                        /*player.connection.disconnect(new net.minecraft.network.chat.TranslatableComponent("multiplayer.disconnect.not_whitelisted"));
                        *///?}
                    }
                }
            });
        }
    }
}
