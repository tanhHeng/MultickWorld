package com.multickworld.net.mixin;

//? if <1.20.2 {
/*import com.multickworld.text.ClientLanguage;
import net.minecraft.network.protocol.game.ServerboundClientInformationPacket;
import net.minecraft.server.level.ServerPlayer;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(ServerPlayer.class)
abstract class ServerPlayerMixin implements ClientLanguage {
    @Unique private String multickworld$language = "en_us";

    @Override public String multickworld$language() {
        return multickworld$language;
    }

    @Override public void multickworld$language(String language) {
        multickworld$language = language;
    }

    @Inject(method = "updateOptions", at = @At("HEAD"))
    private void multickworld$options(ServerboundClientInformationPacket packet, CallbackInfo ci) {
        *///?}
        //? if <1.18 {
        /*multickworld$language = packet.getLanguage();
        *///?} else if <1.20.2 {
        /*multickworld$language = packet.language();
        *///?}
        //? if <1.20.2 {
    /*}

    @Inject(method = "restoreFrom", at = @At("HEAD"))
    private void multickworld$respawn(ServerPlayer player, boolean keepEverything, CallbackInfo ci) {
        multickworld$language = ((ClientLanguage) player).multickworld$language();
    }
}
*///?}
