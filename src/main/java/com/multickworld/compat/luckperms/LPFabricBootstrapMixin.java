package com.multickworld.compat.luckperms;

import com.multickworld.world.ChildServer;
import net.minecraft.server.MinecraftServer;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(targets = "me.lucko.luckperms.fabric.LPFabricBootstrap", remap = false)
abstract class LPFabricBootstrapMixin {
    // LuckPerms has one server reference and one worker pool for the whole JVM.
    @Inject(method = {"onServerStarting", "onServerStopping"}, at = @At("HEAD"), cancellable = true)
    private void multickworld$ignoreChildLifecycle(MinecraftServer server, CallbackInfo ci) {
        if (server instanceof ChildServer) ci.cancel();
    }
}
