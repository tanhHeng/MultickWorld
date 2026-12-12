package com.multickworld.net.mixin;

import com.multickworld.net.Handoff;
import net.minecraft.server.network.ServerConnectionListener;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(ServerConnectionListener.class)
abstract class ServerConnectionListenerMixin {
    @Inject(method = "stop", at = @At("RETURN"))
    private void multickworld$closeConfiguringConnections(CallbackInfo ci) {
        Handoff.stopConnections((ServerConnectionListener) (Object) this);
    }
}
