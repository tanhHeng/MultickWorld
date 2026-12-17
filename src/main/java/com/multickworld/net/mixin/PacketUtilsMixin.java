package com.multickworld.net.mixin;

//? if <1.19 {
/*import com.multickworld.net.Handoff;
import net.minecraft.network.PacketListener;
import net.minecraft.network.protocol.Packet;
import net.minecraft.network.protocol.PacketUtils;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(PacketUtils.class)
abstract class PacketUtilsMixin {
    // Queued dispatch checks the socket, which stays connected across a handoff.
    @Inject(method = "method_11072", at = @At("HEAD"), cancellable = true)
    private static void multickworld$discardOldPacket(PacketListener listener, Packet<?> packet, CallbackInfo ci) {
        if (listener instanceof Handoff.PlayListener play && play.multickworld$moving()) ci.cancel();
    }
}
*///?}
