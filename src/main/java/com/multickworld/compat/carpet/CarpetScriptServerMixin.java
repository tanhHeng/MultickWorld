package com.multickworld.compat.carpet;

import carpet.script.CarpetScriptServer;
import net.minecraft.server.MinecraftServer;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(value = CarpetScriptServer.class, remap = false)
abstract class CarpetScriptServerMixin {
    @Shadow @Final public MinecraftServer server;

    @Inject(method = "reAddCommands", at = @At("HEAD"), cancellable = true)
    private void multickworld$useOwningThread(CallbackInfo ci) {
        if (!server.isSameThread()) ci.cancel();
    }
}
