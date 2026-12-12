package com.multickworld.jvm;

import com.mojang.brigadier.ParseResults;
import com.multickworld.world.ChildServer;
import net.minecraft.commands.CommandResultCallback;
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
    private void multickworld$routeAdmin(ParseResults<CommandSourceStack> parsed, String input, CallbackInfo ci) {
        CommandSourceStack source = parsed.getContext().getSource();
        if (!(source.getServer() instanceof ChildServer child)) return;

        int space = input.indexOf(' ');
        String root = space < 0 ? input : input.substring(0, space);
        switch (root) {
            case "op", "deop", "ban", "ban-ip", "pardon", "pardon-ip", "whitelist", "reload", "datapack", "stop" -> { }
            default -> { return; }
        }
        ci.cancel();

        CommandSource output = ((CommandSourceStackMixin) source).multickworld$source();
        boolean success = !source.isSilent() && output.acceptsSuccess();
        boolean failure = !source.isSilent() && output.acceptsFailure();
        boolean informAdmins = !source.isSilent() && output.shouldInformAdmins();
        CommandSource feedback = new CommandSource() {
            @Override public boolean acceptsSuccess() { return success; }
            @Override public boolean acceptsFailure() { return failure; }
            @Override public boolean shouldInformAdmins() { return informAdmins; }
            @Override public void sendSystemMessage(Component message) {
                child.execute(() -> {
                    if (child.isSameThread()) output.sendSystemMessage(message);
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
            CommandResultCallback callback = source.callback();
            if (callback != CommandResultCallback.EMPTY) {
                routed = routed.withCallback((ok, result) -> child.execute(() -> {
                    if (child.isSameThread()) callback.onResult(ok, result);
                }));
            }
            main.getCommands().performPrefixedCommand(routed, input);
        });
    }
}
