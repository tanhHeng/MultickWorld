package com.multickworld.compat.carpet;

import carpet.script.utils.AppStoreManager;
import com.mojang.brigadier.exceptions.CommandSyntaxException;
import com.mojang.brigadier.exceptions.SimpleCommandExceptionType;
import com.multickworld.world.ChildServer;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.network.chat.Component;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Desc;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Mixin(value = AppStoreManager.class, remap = false)
abstract class AppStoreManagerMixin {
    @Inject(target = @Desc(value = "downloadScript", args = {CommandSourceStack.class, String.class}, ret = int.class),
            at = @At("HEAD"))
    private static void multickworld$requireMain(CommandSourceStack source, String path, CallbackInfoReturnable<Integer> cir)
            throws CommandSyntaxException {
        if (source.getServer() instanceof ChildServer) {
            // The target does not declare this exception, but Brigadier's dispatcher catches it.
            //? if >=1.19 {
            throw new SimpleCommandExceptionType(Component.literal("Scarpet runs only in world main")).create();
            //?} else {
            /*throw new SimpleCommandExceptionType(new net.minecraft.network.chat.TextComponent("Scarpet runs only in world main")).create();
            *///?}
        }
    }
}
