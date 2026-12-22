package com.multickworld.jvm;

import com.llamalad7.mixinextras.injector.ModifyExpressionValue;
import com.mojang.brigadier.StringReader;
import com.mojang.brigadier.builder.RequiredArgumentBuilder;
import com.mojang.brigadier.context.CommandContext;
import com.mojang.brigadier.exceptions.CommandSyntaxException;
import com.mojang.brigadier.exceptions.SimpleCommandExceptionType;
import com.mojang.brigadier.suggestion.Suggestions;
import com.mojang.brigadier.suggestion.SuggestionsBuilder;
import com.multickworld.command.CrossTeleport;
import java.util.Collection;
import java.util.concurrent.CompletableFuture;
import java.util.function.BiFunction;
import java.util.function.Consumer;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.commands.arguments.EntityArgument;
import net.minecraft.commands.arguments.selector.EntitySelector;
import net.minecraft.commands.arguments.selector.EntitySelectorParser;
import net.minecraft.server.commands.TeleportCommand;
import net.minecraft.world.entity.Entity;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Mixin(EntitySelectorParser.class)
abstract class EntitySelectorParserMixin {
    @Shadow @Final private StringReader reader;
    @Shadow private int maxResults;
    @Shadow private boolean includesEntities;
    @Shadow private String playerName;
    @Shadow private boolean usesSelectors;
    @Shadow private BiFunction<SuggestionsBuilder, Consumer<SuggestionsBuilder>, CompletableFuture<Suggestions>> suggestions;

    @Shadow protected abstract void parseOptions() throws CommandSyntaxException;

    @Inject(method = "parseSelector", at = @At("HEAD"), cancellable = true)
    private void multickworld$parseAllWorlds(CallbackInfo ci) throws CommandSyntaxException {
        if (!reader.canRead() || reader.peek() != 'A') return;
        // Chat messages also look for selectors: "@Alex" and "@A," stay text.
        boolean options = reader.canRead(2) && reader.peek(1) == '[';
        if (reader.canRead(2) && reader.peek(1) != ' ' && !options) return;
        int start = reader.getCursor() - 1;
        reader.skip();
        usesSelectors = true;
        try {
            // Valid options are refused on execution: after a parse failure in /tp, the errors of sibling arguments hide it.
            if (options) {
                reader.skip();
                parseOptions();
            }
        } finally {
            suggestions = EntitySelectorParser.SUGGEST_NOTHING;
        }
        playerName = reader.getString().substring(start, reader.getCursor());
        // Every entity and player argument accepts one player, whatever the options asked for.
        maxResults = 1;
        includesEntities = false;
        ci.cancel();
    }
}

@Mixin(EntitySelector.class)
abstract class EntitySelectorMixin {
    @Inject(method = "checkPermissions", at = @At("RETURN"))
    private void multickworld$rejectAllWorlds(CommandSourceStack source, CallbackInfo ci) throws CommandSyntaxException {
        var failure = CrossTeleport.allWorldsFailure(source, (EntitySelector) (Object) this);
        if (failure.isPresent()) throw new SimpleCommandExceptionType(failure.get()).create();
    }
}

@Mixin(EntityArgument.class)
abstract class EntityArgumentMixin {
    @Inject(method = "getOptionalEntities", at = @At("HEAD"))
    private static void multickworld$reportAllWorlds(CommandContext<CommandSourceStack> ctx, String name,
            CallbackInfoReturnable<Collection<? extends Entity>> cir) {
        // Forking modifiers such as /execute as drop the error thrown while resolving.
        if (!ctx.isForked()) return;
        CrossTeleport.allWorldsFailure(ctx.getSource(), ctx.getArgument(name, EntitySelector.class))
                .ifPresent(ctx.getSource()::sendFailure);
    }
}

@Mixin(TeleportCommand.class)
abstract class TeleportCommandMixin {
    @ModifyExpressionValue(method = "register", at = @At(value = "INVOKE",
            target = "Lnet/minecraft/commands/Commands;argument(Ljava/lang/String;Lcom/mojang/brigadier/arguments/ArgumentType;)Lcom/mojang/brigadier/builder/RequiredArgumentBuilder;"))
    private static RequiredArgumentBuilder<CommandSourceStack, ?> multickworld$suggestOtherWorlds(
            RequiredArgumentBuilder<CommandSourceStack, ?> argument) {
        return switch (argument.getName()) {
            case "targets", "destination" -> argument.suggests((ctx, builder) -> CrossTeleport.suggest(argument, ctx, builder));
            default -> argument;
        };
    }
}
