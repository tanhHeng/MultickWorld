package com.multickworld.compat.carpet;

import carpet.logging.HUDController;
import carpet.patches.EntityPlayerMPFake;
import com.llamalad7.mixinextras.injector.v2.WrapWithCondition;
import com.llamalad7.mixinextras.sugar.Share;
import com.llamalad7.mixinextras.sugar.ref.LocalBooleanRef;
import com.multickworld.social.Presence;
import com.multickworld.world.ChildServer;
import net.minecraft.network.Connection;
import net.minecraft.network.protocol.Packet;
import net.minecraft.server.level.ServerPlayer;
//? if >=1.20.2 {
import net.minecraft.server.network.CommonListenerCookie;
//?}
import net.minecraft.server.players.PlayerList;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(PlayerList.class)
abstract class PlayerListMixin {
    // Presence records the new placement at RETURN. Only a move carries a previous HUD.
    @Inject(method = "placeNewPlayer", at = @At("HEAD"))
    private void multickworld$beforePlacement(Connection connection, ServerPlayer player,
            //? if >=1.20.2 {
            CommonListenerCookie cookie,
            //?}
            CallbackInfo ci, @Share("returning") LocalBooleanRef returning) {
        //? if <1.20 {
        /*if (player.server instanceof ChildServer) return;
        *///?} else {
        if (player.level().getServer() instanceof ChildServer) return;
        //?}
        //? if >=1.20.2 {
        returning.set(Presence.isOnline(player.getUUID()));
        //?} else {
        /*returning.set(Presence.transferring(connection));
        *///?}
    }

    @Inject(method = "placeNewPlayer", at = @At("RETURN"), order = 900)
    private void multickworld$clearPreviousHud(Connection connection, ServerPlayer player,
            //? if >=1.20.2 {
            CommonListenerCookie cookie,
            //?}
            CallbackInfo ci, @Share("returning") LocalBooleanRef returning) {
        //? if >=1.19 {
        if (returning.get()) HUDController.clearPlayer(player);
        //?} else {
        /*if (returning.get()) HUDController.clear_player(player);
        *///?}
    }

    // A shadow may already own this UUID when the original socket finishes disconnecting.
    @WrapWithCondition(method = "remove", at = @At(value = "INVOKE",
            target = "Lnet/minecraft/server/players/PlayerList;broadcastAll(Lnet/minecraft/network/protocol/Packet;)V"))
    private boolean multickworld$keepShadowListed(PlayerList players, Packet<?> packet, ServerPlayer leaving) {
        return !(players.getPlayer(leaving.getUUID()) instanceof EntityPlayerMPFake);
    }
}
