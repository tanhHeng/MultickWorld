package com.multickworld.compat.carpet;

import carpet.commands.PlayerCommand;
import carpet.utils.Messenger;
import com.mojang.brigadier.arguments.StringArgumentType;
import com.mojang.brigadier.context.CommandContext;
import com.multickworld.social.Presence;
import net.minecraft.commands.CommandSourceStack;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Mixin(value = PlayerCommand.class, remap = false)
abstract class PlayerCommandMixin {
    @Inject(method = "cantSpawn", at = @At("HEAD"), cancellable = true)
    private static void multickworld$rejectOnline(CommandContext<CommandSourceStack> context, CallbackInfoReturnable<Boolean> result) {
        String name = StringArgumentType.getString(context, "player");
        if (!Presence.isOnline(name)) return;
        Messenger.m(context.getSource(), "r Player ", "rb " + name, "r  is already logged on");
        result.setReturnValue(true);
    }
}
