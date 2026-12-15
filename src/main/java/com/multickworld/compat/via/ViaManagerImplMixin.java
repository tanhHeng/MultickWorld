package com.multickworld.compat.via;

import com.multickworld.world.ChildServer;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(targets = "com.viaversion.viaversion.ViaManagerImpl", remap = false)
abstract class ViaManagerImplMixin {
    // ViaFabric destroys the JVM-wide manager at the tail of every MinecraftServer.halt; only main's halt may.
    @Inject(method = "destroy", at = @At("HEAD"), cancellable = true)
    private void multickworld$keepForChildHalt(CallbackInfo ci) {
        if (ChildServer.halting()) ci.cancel();
    }
}
