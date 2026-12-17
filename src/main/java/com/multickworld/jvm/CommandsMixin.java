package com.multickworld.jvm;

import com.mojang.brigadier.ParseResults;
import com.multickworld.world.ChildServer;
//? if >=1.20.2 {
import net.minecraft.commands.CommandResultCallback;
//?} else {
/*import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;
*///?}
import net.minecraft.commands.CommandSource;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.commands.Commands;
import net.minecraft.network.chat.Component;
import net.minecraft.world.phys.Vec2;
import net.minecraft.world.phys.Vec3;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(Commands.class)
abstract class CommandsMixin {
    @Inject(method = "performCommand", at = @At("HEAD"), cancellable = true)
    //? if >=1.20.2 {
    private void multickworld$routeAdmin(ParseResults<CommandSourceStack> parsed, String input, CallbackInfo ci) {
    //?} else if >=1.19 {
    /*private void multickworld$routeAdmin(ParseResults<CommandSourceStack> parsed, String input, CallbackInfoReturnable<Integer> ci) {
    *///?} else {
    /*private void multickworld$routeAdmin(CommandSourceStack source, String input, CallbackInfoReturnable<Integer> ci) {
    *///?}
        //? if >=1.19 {
        CommandSourceStack source = parsed.getContext().getSource();
        //?}
        if (!(source.getServer() instanceof ChildServer child)) return;

        int space = input.indexOf(' ');
        //? if >=1.19 {
        String root = space < 0 ? input : input.substring(0, space);
        //?} else {
        /*int start = input.startsWith("/") ? 1 : 0;
        String root = input.substring(start, space < 0 ? input.length() : space);
        *///?}
        switch (root) {
            case "op", "deop", "ban", "ban-ip", "pardon", "pardon-ip", "whitelist", "reload", "datapack", "stop" -> { }
            default -> { return; }
        }
        //? if >=1.20.2 {
        ci.cancel();
        boolean silent = source.isSilent();
        //?} else {
        /*ci.setReturnValue(0);
        boolean silent = ((CommandSourceStackMixin) source).multickworld$silent();
        *///?}

        CommandSource output = ((CommandSourceStackMixin) source).multickworld$source();
        boolean success = !silent && output.acceptsSuccess();
        boolean failure = !silent && output.acceptsFailure();
        boolean informAdmins = !silent && output.shouldInformAdmins();
        CommandSource feedback = new CommandSource() {
            @Override public boolean acceptsSuccess() { return success; }
            @Override public boolean acceptsFailure() { return failure; }
            @Override public boolean shouldInformAdmins() { return informAdmins; }
            //? if >=1.19 {
            @Override public void sendSystemMessage(Component message) {
            //?} else {
            /*@Override public void sendMessage(Component message, java.util.UUID sender) {
            *///?}
                child.execute(() -> {
                    //? if >=1.19 {
                    if (child.isSameThread()) output.sendSystemMessage(message);
                    //?} else {
                    /*if (child.isSameThread()) output.sendMessage(message, sender);
                    *///?}
                });
            }
        };
        var main = child.main();
        main.execute(() -> {
            if (!main.isSameThread() || !main.isRunning()) return;
            //? if >=1.21.2 {
            var routed = new CommandSourceStack(feedback, Vec3.atLowerCornerOf(main.getRespawnData().pos()), Vec2.ZERO,
                    main.overworld(), source.permissions(), source.getTextName(), source.getDisplayName(), main, null);
            //?} else {
            /*var routed = new CommandSourceStack(feedback, Vec3.atLowerCornerOf(main.overworld().getSharedSpawnPos()), Vec2.ZERO,
                    main.overworld(), ((CommandSourceStackMixin) source).multickworld$permissionLevel(),
                    source.getTextName(), source.getDisplayName(), main, null);
            *///?}
            //? if >=1.20.2 {
            CommandResultCallback callback = source.callback();
            if (callback != CommandResultCallback.EMPTY) {
                routed = routed.withCallback((ok, result) -> child.execute(() -> {
                    if (child.isSameThread()) callback.onResult(ok, result);
                }));
            }
            //?} else {
            /*routed = routed.withCallback((context, ok, result) -> child.execute(() -> {
                if (child.isSameThread()) source.onCommandComplete(context, ok, result);
            }));
            *///?}
            //? if >=1.19 {
            main.getCommands().performPrefixedCommand(routed, input);
            //?} else {
            /*main.getCommands().performCommand(routed, input);
            *///?}
        });
    }
}
