package com.multickworld.social.mixin;

import com.multickworld.social.GlobalChat;
import com.multickworld.social.GlobalTab;
import java.util.function.Predicate;
import net.minecraft.network.chat.ChatType;
import net.minecraft.network.chat.PlayerChatMessage;
import net.minecraft.network.protocol.Packet;
import net.minecraft.network.protocol.game.ClientboundPlayerInfoUpdatePacket;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.server.players.PlayerList;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(PlayerList.class)
abstract class PlayerListMixin {
    @Inject(method = "broadcastChatMessage(Lnet/minecraft/network/chat/PlayerChatMessage;Ljava/util/function/Predicate;Lnet/minecraft/server/level/ServerPlayer;Lnet/minecraft/network/chat/ChatType$Bound;)V",
            at = @At("TAIL"))
    private void multickworld$relayChat(PlayerChatMessage message, Predicate<ServerPlayer> filter,
            ServerPlayer sender, ChatType.Bound bound, CallbackInfo ci) {
        GlobalChat.relay(((PlayerList) (Object) this).getServer(), message, bound);
    }

    @Inject(method = "broadcastAll(Lnet/minecraft/network/protocol/Packet;)V", at = @At("TAIL"))
    private void multickworld$refreshForeignEntries(Packet<?> packet, CallbackInfo ci) {
        if (packet instanceof ClientboundPlayerInfoUpdatePacket info) GlobalTab.refresh((PlayerList) (Object) this, info);
    }
}
