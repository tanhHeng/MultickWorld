package com.multickworld.compat.worldedit;

import com.llamalad7.mixinextras.injector.ModifyExpressionValue;
import com.multickworld.social.Presence;
import com.multickworld.world.ChildServer;
import java.util.UUID;
import net.minecraft.server.MinecraftServer;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Coerce;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Mixin(targets = "com.sk89q.worldedit.fabric.FabricWorldEdit", remap = false)
abstract class FabricWorldEditMixin {
    @Inject(method = {"onStartingServer", "onStartServer", "onStopServer"}, require = 3,
            at = @At("HEAD"), cancellable = true)
    private void multickworld$ignoreChildLifecycle(MinecraftServer server, CallbackInfo ci) {
        if (server instanceof ChildServer) ci.cancel();
    }

    // WorldEdit also registers a separate stopping callback to invalidate its server reference.
    @Inject(method = "lambda$static$0", at = @At("HEAD"), cancellable = true)
    private static void multickworld$keepMainServer(@Coerce Object lifecycle, MinecraftServer server, CallbackInfo ci) {
        if (server instanceof ChildServer) ci.cancel();
    }
}

@Mixin(targets = "com.sk89q.worldedit.util.lifecycle.SimpleLifecycled", remap = false)
abstract class SimpleLifecycledMixin {
    @Inject(method = "newValue", at = @At("HEAD"), cancellable = true)
    private void multickworld$ignoreChildStart(Object value, CallbackInfo ci) {
        if (value instanceof ChildServer) ci.cancel();
    }

    @ModifyExpressionValue(method = "value", at = @At(value = "FIELD",
            target = "Lcom/sk89q/worldedit/util/lifecycle/SimpleLifecycled;value:Ljava/lang/Object;"))
    private Object multickworld$currentServer(Object value) {
        if (!(value instanceof MinecraftServer)) return value;
        ChildServer child = ChildServer.current();
        return child != null ? child : value;
    }
}

@Mixin(targets = "com.sk89q.worldedit.fabric.FabricPlayer$SessionKeyImpl", remap = false)
abstract class SessionKeyImplMixin {
    @Shadow @Final private UUID uuid;

    @Inject(method = "isActive", at = @At("HEAD"), cancellable = true)
    private void multickworld$includeChildPlayers(CallbackInfoReturnable<Boolean> cir) {
        cir.setReturnValue(Presence.isOnline(uuid));
    }
}
