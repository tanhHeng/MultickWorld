package com.multickworld.compat.carpet;

//? if >=1.20.2 {
import carpet.CarpetServer;
import com.multickworld.world.ChildServer;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.server.network.ServerGamePacketListenerImpl;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(ServerGamePacketListenerImpl.class)
abstract class ServerGamePacketListenerMixin {
    @Shadow public ServerPlayer player;

    @Inject(method = "switchToConfig", at = @At("HEAD"))
    private void multickworld$logoutBeforeMove(CallbackInfo ci) {
        if (!(player.level().getServer() instanceof ChildServer)) {
            CarpetServer.onPlayerLoggedOut(player, Component.translatable("disconnect.transfer"));
        }
    }
}
//?}
