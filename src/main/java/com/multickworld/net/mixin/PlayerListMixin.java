package com.multickworld.net.mixin;

import com.multickworld.net.LoginRouter;
import net.minecraft.network.Connection;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.server.network.CommonListenerCookie;
import net.minecraft.server.players.PlayerList;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(PlayerList.class)
abstract class PlayerListMixin {
    @Inject(method = "placeNewPlayer", at = @At("RETURN"))
    private void multickworld$recordPlacement(Connection connection, ServerPlayer player, CommonListenerCookie cookie, CallbackInfo ci) {
        LoginRouter.placed(((PlayerList) (Object) this).getServer(), player);
    }

    @Inject(method = "remove", at = @At("RETURN"))
    private void multickworld$forgetPlayer(ServerPlayer player, CallbackInfo ci) {
        PlayerList list = (PlayerList) (Object) this;
        if (list.getPlayer(player.getUUID()) == null) LoginRouter.left(list.getServer(), player.getUUID());
    }
}
