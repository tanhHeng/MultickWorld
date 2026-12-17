package com.multickworld.compat.carpet;

import carpet.script.CarpetScriptServer;
//? if >=1.19 {
import carpet.script.ScriptCommand;
//?} else {
/*import carpet.commands.ScriptCommand;
import com.mojang.brigadier.Command;
import net.minecraft.network.chat.TextComponent;
import org.spongepowered.asm.mixin.injection.ModifyArg;
*///?}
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
    //? if >=1.19 {
    @Inject(method = "ss", at = @At("HEAD"))
    private static void multickworld$requireMain(CommandContext<CommandSourceStack> context,
            CallbackInfoReturnable<CarpetScriptServer> cir) throws CommandSyntaxException {
        if (context.getSource().getServer() instanceof ChildServer) {
            // The target does not declare this exception, but Brigadier's dispatcher catches it.
            throw new SimpleCommandExceptionType(Component.literal("Scarpet runs only in world main")).create();
        }
    }
    //?} else {
    /*// Some commands (including stop and resume) access the global script server directly.
    // Match both literal and required argument builders.
    @ModifyArg(method = "register", require = 25, at = @At(value = "INVOKE",
            target = "executes(Lcom/mojang/brigadier/Command;)Lcom/mojang/brigadier/builder/ArgumentBuilder;"))
    private static Command<CommandSourceStack> multickworld$guard(Command<CommandSourceStack> command) {
        return context -> {
            if (context.getSource().getServer() instanceof ChildServer) {
                throw new SimpleCommandExceptionType(new TextComponent("Scarpet runs only in world main")).create();
            }
            return command.run(context);
        };
    }
    *///?}
}
