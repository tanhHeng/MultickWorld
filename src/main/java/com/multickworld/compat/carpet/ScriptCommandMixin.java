package com.multickworld.compat.carpet;

import carpet.script.CarpetScriptServer;
import carpet.script.ScriptCommand;
import com.mojang.brigadier.context.CommandContext;
import com.mojang.brigadier.exceptions.CommandSyntaxException;
import com.mojang.brigadier.exceptions.SimpleCommandExceptionType;
import com.multickworld.world.ChildServer;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.network.chat.Component;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Mixin(value = ScriptCommand.class, remap = false)
abstract class ScriptCommandMixin {
    @Inject(method = "ss", at = @At("HEAD"))
    private static void multickworld$requireMain(CommandContext<CommandSourceStack> context,
            CallbackInfoReturnable<CarpetScriptServer> cir) throws CommandSyntaxException {
        if (context.getSource().getServer() instanceof ChildServer) {
            // The target does not declare this exception, but Brigadier's dispatcher catches it.
            throw new SimpleCommandExceptionType(Component.literal("Scarpet runs only in world main")).create();
        }
    }
}
