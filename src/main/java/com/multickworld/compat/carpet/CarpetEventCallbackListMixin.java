package com.multickworld.compat.carpet;

import carpet.script.CarpetEventServer;
import carpet.script.value.Value;
import com.multickworld.world.ChildServer;
import java.util.List;
import java.util.function.Supplier;
import net.minecraft.commands.CommandSourceStack;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;
import org.spongepowered.asm.mixin.injection.callback.LocalCapture;

@Mixin(value = CarpetEventServer.CallbackList.class, remap = false)
abstract class CarpetEventCallbackListMixin {
    //? if >=1.19 {
    @Inject(method = "call", at = @At(value = "INVOKE",
            target = "Lcarpet/script/external/Vanilla;MinecraftServer_getScriptServer(Lnet/minecraft/server/MinecraftServer;)Lcarpet/script/CarpetScriptServer;"),
            cancellable = true, locals = LocalCapture.CAPTURE_FAILHARD)
    private void multickworld$dispatchOnlyOnMain(Supplier<List<Value>> arguments, Supplier<CommandSourceStack> sourceSupplier,
            CallbackInfoReturnable<Boolean> cir, CommandSourceStack source) {
        if (source.getServer() instanceof ChildServer) cir.setReturnValue(false);
    }
    //?} else {
    /*@Inject(method = "call", at = @At("HEAD"), cancellable = true)
    private void multickworld$dispatchOnlyOnMain(org.spongepowered.asm.mixin.injection.callback.CallbackInfo ci) {
        // Tick events can construct a main source even on the child thread.
        if (ChildServer.current() != null) ci.cancel();
    }
    *///?}
}
