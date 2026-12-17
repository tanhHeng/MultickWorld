package com.multickworld.social.mixin;

import com.multickworld.social.GlobalChat;
import com.multickworld.social.GlobalTab;
import java.util.function.Predicate;
import net.minecraft.network.chat.ChatType;
//? if >=1.19 {
import net.minecraft.network.chat.PlayerChatMessage;
//?} else {
/*import java.util.UUID;
import java.util.function.Function;
import net.minecraft.network.chat.Component;
*///?}
import net.minecraft.network.protocol.Packet;
//? if >=1.19 {
import net.minecraft.network.protocol.game.ClientboundPlayerInfoUpdatePacket;
//?} else {
/*import net.minecraft.network.protocol.game.ClientboundPlayerInfoPacket;
*///?}
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.server.players.PlayerList;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(PlayerList.class)
abstract class PlayerListMixin {
    //? if >=1.19 {
    @Inject(method = "broadcastChatMessage(Lnet/minecraft/network/chat/PlayerChatMessage;Ljava/util/function/Predicate;Lnet/minecraft/server/level/ServerPlayer;Lnet/minecraft/network/chat/ChatType$Bound;)V",
            at = @At("TAIL"))
    private void multickworld$relayChat(PlayerChatMessage message, Predicate<ServerPlayer> filter,
            ServerPlayer sender, ChatType.Bound bound, CallbackInfo ci) {
        GlobalChat.relay(((PlayerList) (Object) this).getServer(), message, bound);
    //?} else {
    /*@Inject(method = "broadcastMessage(Lnet/minecraft/network/chat/Component;Lnet/minecraft/network/chat/ChatType;Ljava/util/UUID;)V",
            at = @At("TAIL"))
    private void multickworld$relayChat(Component message, ChatType type, UUID sender, CallbackInfo ci) {
        GlobalChat.relay(((PlayerList) (Object) this).getServer(), message, type);
    }

    @Inject(method = "broadcastMessage(Lnet/minecraft/network/chat/Component;Ljava/util/function/Function;Lnet/minecraft/network/chat/ChatType;Ljava/util/UUID;)V",
            at = @At("TAIL"))
    private void multickworld$relayFilteredChat(Component message, Function<ServerPlayer, Component> filter,
            ChatType type, UUID sender, CallbackInfo ci) {
        GlobalChat.relay(((PlayerList) (Object) this).getServer(), message, type);
    *///?}
    }

    @Inject(method = "broadcastAll(Lnet/minecraft/network/protocol/Packet;)V", at = @At("TAIL"))
    private void multickworld$refreshForeignEntries(Packet<?> packet, CallbackInfo ci) {
        //? if >=1.19 {
        if (packet instanceof ClientboundPlayerInfoUpdatePacket info) GlobalTab.refresh((PlayerList) (Object) this, info);
        //?} else {
        /*if (packet instanceof ClientboundPlayerInfoPacket info) GlobalTab.refresh((PlayerList) (Object) this, info);
        *///?}
    }
}
