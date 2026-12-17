package com.multickworld.compat.carpet;

import carpet.network.ServerNetworkHandler;
import java.util.Set;
import java.util.concurrent.ConcurrentHashMap;
import net.minecraft.server.level.ServerPlayer;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Mutable;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(value = ServerNetworkHandler.class, remap = false)
abstract class CarpetPlayersMixin {
    //? if >=1.19 {
    @Shadow @Final @Mutable private static Set<ServerPlayer> validCarpetPlayers;
    //?} else {
    /*@Shadow private static Set<ServerPlayer> validCarpetPlayers;
    *///?}

    // Child shape broadcasts test membership while main processes logins and disconnects.
    @Inject(method = "<clinit>", at = @At(value = "FIELD", shift = At.Shift.AFTER,
            target = "Lcarpet/network/ServerNetworkHandler;validCarpetPlayers:Ljava/util/Set;"))
    private static void multickworld$concurrentPlayers(CallbackInfo ci) {
        validCarpetPlayers = ConcurrentHashMap.newKeySet();
    }
}
