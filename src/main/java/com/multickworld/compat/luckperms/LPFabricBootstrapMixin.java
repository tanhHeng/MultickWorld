package com.multickworld.compat.luckperms;

import com.multickworld.social.Presence;
import com.multickworld.world.ChildServer;
import java.util.UUID;
import net.minecraft.server.MinecraftServer;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Mixin(targets = "me.lucko.luckperms.fabric.LPFabricBootstrap", remap = false)
abstract class LPFabricBootstrapMixin {
    // LuckPerms has one server reference and one worker pool for the whole JVM.
    @Inject(method = {"onServerStarting", "onServerStopping"}, at = @At("HEAD"), cancellable = true)
    private void multickworld$ignoreChildLifecycle(MinecraftServer server, CallbackInfo ci) {
        if (server instanceof ChildServer) ci.cancel();
    }

    // The main roster omits children and players between placements. Keep their users loaded.
    @Inject(method = "isPlayerOnline", at = @At("HEAD"), cancellable = true)
    private void multickworld$includeChildPlayers(UUID id, CallbackInfoReturnable<Boolean> cir) {
        cir.setReturnValue(Presence.isOnline(id));
    }
}
