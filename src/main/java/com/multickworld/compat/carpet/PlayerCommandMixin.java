package com.multickworld.compat.carpet;

import carpet.commands.PlayerCommand;
import carpet.utils.Messenger;
import com.llamalad7.mixinextras.sugar.Local;
import com.mojang.brigadier.context.CommandContext;
import com.multickworld.social.Presence;
import net.minecraft.commands.CommandSourceStack;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Mixin(PlayerCommand.class)
abstract class PlayerCommandMixin {
    @Inject(method = "cantSpawn", at = @At(value = "INVOKE",
            target = "Lnet/minecraft/server/players/PlayerList;getPlayerByName(Ljava/lang/String;)Lnet/minecraft/server/level/ServerPlayer;"),
            cancellable = true)
    private static void multickworld$rejectOnline(CommandContext<CommandSourceStack> context,
            CallbackInfoReturnable<Boolean> result, @Local(ordinal = 0) String name) {
        if (!Presence.isOnline(name)) return;
        Messenger.m(context.getSource(), "r Player ", "rb " + name, "r  is already logged on");
        result.setReturnValue(true);
    }
}
