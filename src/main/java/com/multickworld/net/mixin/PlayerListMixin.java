package com.multickworld.net.mixin;

import com.llamalad7.mixinextras.sugar.Share;
import com.llamalad7.mixinextras.sugar.ref.LocalRef;
import com.multickworld.net.LoginRouter;
import com.multickworld.social.Presence;
import net.minecraft.network.Connection;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.server.network.CommonListenerCookie;
import net.minecraft.server.players.PlayerList;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.Redirect;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(PlayerList.class)
abstract class PlayerListMixin {
    @Redirect(method = "placeNewPlayer", at = @At(value = "INVOKE",
            target = "Lnet/minecraft/server/players/PlayerList;broadcastSystemMessage(Lnet/minecraft/network/chat/Component;Z)V"))
    private void multickworld$captureJoin(PlayerList list, Component message, boolean overlay,
            @Share("join") LocalRef<Component> join) {
        join.set(message);
    }

    @Inject(method = "placeNewPlayer", at = @At("RETURN"))
    private void multickworld$recordPlacement(Connection connection, ServerPlayer player, CommonListenerCookie cookie,
            CallbackInfo ci, @Share("join") LocalRef<Component> join) {
        var server = ((PlayerList) (Object) this).getServer();
        Presence.placed(server, connection, player, join.get());
        LoginRouter.placed(server, player);
    }
}
