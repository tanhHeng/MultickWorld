package com.multickworld.compat.carpet;

import carpet.patches.EntityPlayerMPFake;
import com.llamalad7.mixinextras.injector.v2.WrapWithCondition;
import net.minecraft.network.protocol.Packet;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.server.players.PlayerList;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

@Mixin(PlayerList.class)
abstract class PlayerListMixin {
    // A shadow may already own this UUID when the original socket finishes disconnecting.
    @WrapWithCondition(method = "remove", at = @At(value = "INVOKE",
            target = "Lnet/minecraft/server/players/PlayerList;broadcastAll(Lnet/minecraft/network/protocol/Packet;)V"))
    private boolean multickworld$keepShadowListed(PlayerList players, Packet<?> packet, ServerPlayer leaving) {
        return !(players.getPlayer(leaving.getUUID()) instanceof EntityPlayerMPFake);
    }
}
