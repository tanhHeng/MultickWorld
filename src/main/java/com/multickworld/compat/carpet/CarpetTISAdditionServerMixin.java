package com.multickworld.compat.carpet;

import carpettisaddition.CarpetTISAdditionServer;
import com.multickworld.world.ChildServer;
import net.minecraft.server.MinecraftServer;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(value = CarpetTISAdditionServer.class, remap = false)
abstract class CarpetTISAdditionServerMixin {
    @Inject(method = "onServerLoadedWorlds$TISCM", at = @At("HEAD"), cancellable = true)
    private void multickworld$loadWorldsOnlyOnMain(MinecraftServer server, CallbackInfo ci) {
        if (server instanceof ChildServer) ci.cancel();
    }
}
