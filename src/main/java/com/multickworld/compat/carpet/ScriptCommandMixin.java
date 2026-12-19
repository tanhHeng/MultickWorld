package com.multickworld.compat.carpet;

//? if >=1.19 {
import carpet.script.CarpetScriptServer;
import carpet.script.ScriptCommand;
//?} else {
/*import carpet.commands.ScriptCommand;
import carpet.script.CarpetScriptHost;
import com.mojang.brigadier.Command;
import org.spongepowered.asm.mixin.injection.ModifyArg;
*///?}
import com.mojang.brigadier.context.CommandContext;
import com.mojang.brigadier.exceptions.CommandSyntaxException;
import com.mojang.brigadier.exceptions.SimpleCommandExceptionType;
import com.multickworld.text.Messages;
import com.multickworld.world.ChildServer;
import net.minecraft.commands.CommandSourceStack;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Mixin(value = ScriptCommand.class, remap = false)
abstract class ScriptCommandMixin {
    //? if >=1.19 {
    @Inject(method = "ss", at = @At("HEAD"))
    private static void multickworld$requireMain(CommandContext<CommandSourceStack> context,
            CallbackInfoReturnable<CarpetScriptServer> cir) throws CommandSyntaxException {
        if (context.getSource().getServer() instanceof ChildServer) {
            // The target does not declare this exception, but Brigadier's dispatcher catches it.
            throw new SimpleCommandExceptionType(Messages.failure(Messages.language(context.getSource()),
                    "multickworld.scarpet.main_only")).create();
        }
    }
    //?} else {
    /*// Completion can create a per-player host and run its __on_start before any command executes.
    @Inject(method = "getHost", at = @At("HEAD"))
    private static void multickworld$guardHost(CommandContext<CommandSourceStack> context,
            CallbackInfoReturnable<CarpetScriptHost> cir) throws CommandSyntaxException {
        multickworld$requireMain(context);
    }

    private static void multickworld$requireMain(CommandContext<CommandSourceStack> context) throws CommandSyntaxException {
        if (context.getSource().getServer() instanceof ChildServer) {
            throw new SimpleCommandExceptionType(Messages.failure(Messages.language(context.getSource()),
                    "multickworld.scarpet.main_only")).create();
        }
    }

    // Some commands (including stop and resume) access the global script server directly.
    // Match both literal and required argument builders.
    @ModifyArg(method = "register", require = 25, at = @At(value = "INVOKE",
            target = "executes(Lcom/mojang/brigadier/Command;)Lcom/mojang/brigadier/builder/ArgumentBuilder;"))
    private static Command<CommandSourceStack> multickworld$guard(Command<CommandSourceStack> command) {
        return context -> {
            multickworld$requireMain(context);
            return command.run(context);
        };
    }
    *///?}
}
