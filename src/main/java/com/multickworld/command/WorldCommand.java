package com.multickworld.command;

import com.mojang.brigadier.arguments.LongArgumentType;
import com.mojang.brigadier.arguments.StringArgumentType;
import com.mojang.brigadier.builder.RequiredArgumentBuilder;
import com.mojang.brigadier.context.CommandContext;
import com.mojang.brigadier.exceptions.CommandSyntaxException;
import com.mojang.brigadier.exceptions.SimpleCommandExceptionType;
import com.multickworld.net.Handoff;
import com.multickworld.world.WorldException;
import com.multickworld.world.WorldManager;
import com.multickworld.world.WorldName;
import com.multickworld.world.WorldStatus;
import java.util.OptionalLong;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.CompletionException;
import java.util.function.Consumer;
import java.util.function.Supplier;
//? if >=1.19 {
import net.fabricmc.fabric.api.command.v2.CommandRegistrationCallback;
//?} else {
/*import net.fabricmc.fabric.api.command.v1.CommandRegistrationCallback;
*///?}
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.commands.Commands;
import net.minecraft.commands.SharedSuggestionProvider;
import net.minecraft.network.chat.Component;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerPlayer;

/** {@code /world create|delete|tp|list}, registered on every server (D10 permissions). */
public final class WorldCommand {
    private WorldCommand() {
    }

    public static void register() {
        //? if >=1.19 {
        CommandRegistrationCallback.EVENT.register((dispatcher, registryAccess, environment) -> dispatcher.register(
        //?} else {
        /*CommandRegistrationCallback.EVENT.register((dispatcher, dedicated) -> dispatcher.register(
        *///?}
                Commands.literal("world")
                        //? if >=1.21.2 {
                        .then(Commands.literal("create").requires(Commands.hasPermission(Commands.LEVEL_GAMEMASTERS))
                        //?} else {
                        /*.then(Commands.literal("create").requires(source -> source.hasPermission(Commands.LEVEL_GAMEMASTERS))
                        *///?}
                                .then(Commands.argument("name", StringArgumentType.word())
                                        .executes(ctx -> create(ctx, OptionalLong.empty()))
                                        .then(Commands.argument("seed", LongArgumentType.longArg())
                                                .executes(ctx -> create(ctx, OptionalLong.of(LongArgumentType.getLong(ctx, "seed")))))))
                        //? if >=1.21.2 {
                        .then(Commands.literal("delete").requires(Commands.hasPermission(Commands.LEVEL_GAMEMASTERS))
                        //?} else {
                        /*.then(Commands.literal("delete").requires(source -> source.hasPermission(Commands.LEVEL_GAMEMASTERS))
                        *///?}
                                .then(worldArgument().executes(WorldCommand::delete)))
                        .then(Commands.literal("tp").then(worldArgument().executes(WorldCommand::tp)))
                        .then(Commands.literal("list").executes(WorldCommand::list))));
    }

    private static RequiredArgumentBuilder<CommandSourceStack, String> worldArgument() {
        return Commands.argument("name", StringArgumentType.word()).suggests((ctx, builder) ->
                SharedSuggestionProvider.suggest(WorldManager.get().list().stream().map(status -> status.name().value()), builder));
    }

    private static WorldName name(CommandContext<CommandSourceStack> ctx) throws CommandSyntaxException {
        try {
            return new WorldName(StringArgumentType.getString(ctx, "name"));
        } catch (WorldException invalid) {
            //? if >=1.19 {
            throw new SimpleCommandExceptionType(Component.literal(invalid.getMessage())).create();
            //?} else {
            /*throw new SimpleCommandExceptionType(new net.minecraft.network.chat.TextComponent(invalid.getMessage())).create();
            *///?}
        }
    }

    private static int create(CommandContext<CommandSourceStack> ctx, OptionalLong seed) throws CommandSyntaxException {
        WorldName name = name(ctx);
        CommandSourceStack source = ctx.getSource();
        //? if >=1.19 {
        success(source, () -> Component.literal("Creating world " + name + "..."), true);
        //?} else {
        /*success(source, () -> new net.minecraft.network.chat.TextComponent("Creating world " + name + "..."), true);
        *///?}
        reply(source, WorldManager.get().create(name, seed),
                //? if >=1.19 {
                server -> success(source, () -> Component.literal("Created world " + name), true));
                //?} else {
                /*server -> success(source, () -> new net.minecraft.network.chat.TextComponent("Created world " + name), true));
                *///?}
        return 1;
    }

    private static int delete(CommandContext<CommandSourceStack> ctx) throws CommandSyntaxException {
        WorldName name = name(ctx);
        CommandSourceStack source = ctx.getSource();
        reply(source, WorldManager.get().delete(name),
                //? if >=1.19 {
                done -> success(source, () -> Component.literal("Deleted world " + name), true));
                //?} else {
                /*done -> success(source, () -> new net.minecraft.network.chat.TextComponent("Deleted world " + name), true));
                *///?}
        return 1;
    }

    private static int tp(CommandContext<CommandSourceStack> ctx) throws CommandSyntaxException {
        WorldName name = name(ctx);
        CommandSourceStack source = ctx.getSource();
        ServerPlayer player = source.getPlayerOrException();
        MinecraftServer here = source.getServer();
        WorldManager worlds = WorldManager.get();
        if (worlds.nameOf(here).equals(name)) {
            //? if >=1.19 {
            throw new SimpleCommandExceptionType(Component.literal("You are already in world " + name)).create();
            //?} else {
            /*throw new SimpleCommandExceptionType(new net.minecraft.network.chat.TextComponent("You are already in world " + name)).create();
            *///?}
        }
        CompletableFuture<MinecraftServer> destination = worlds.open(name);
        if (!destination.isDone()) {
            //? if >=1.19 {
            success(source, () -> Component.literal("World " + name + " is starting..."), false);
            //?} else {
            /*success(source, () -> new net.minecraft.network.chat.TextComponent("World " + name + " is starting..."), false);
            *///?}
        }
        reply(source, destination, server -> {
            if (here.getPlayerList().getPlayer(player.getUUID()) == player) Handoff.move(player, server);
        });
        return 1;
    }

    private static int list(CommandContext<CommandSourceStack> ctx) {
        for (WorldStatus status : WorldManager.get().list()) {
            String state = status.running() ? "running, " + status.players() + " player(s)" : "stopped";
            //? if >=1.19 {
            success(ctx.getSource(), () -> Component.literal(status.name() + " (" + state + ")"), false);
            //?} else {
            /*success(ctx.getSource(), () -> new net.minecraft.network.chat.TextComponent(status.name() + " (" + state + ")"), false);
            *///?}
        }
        return 1;
    }

    private static void success(CommandSourceStack source, Supplier<Component> message, boolean broadcast) {
        //? if <1.20 {
        /*source.sendSuccess(message.get(), broadcast);
        *///?} else {
        source.sendSuccess(message, broadcast);
        //?}
    }

    /**
     * Runs {@code onSuccess} or reports the failure on the source's server thread once {@code result} completes.
     * {@link WorldManager} futures fail only with {@link WorldException}, whose message is player-facing.
     */
    private static <T> void reply(CommandSourceStack source, CompletableFuture<T> result, Consumer<T> onSuccess) {
        //? if >=1.18 {
        result.whenComplete((value, failure) -> source.getServer().executeIfPossible(() -> {
        //?} else {
        /*result.whenComplete((value, failure) -> WorldManager.executeIfPossible(source.getServer(), () -> {
        *///?}
            if (failure == null) {
                onSuccess.accept(value);
            } else {
                //? if >=1.19 {
                source.sendFailure(Component.literal((failure instanceof CompletionException ? failure.getCause() : failure).getMessage()));
                //?} else {
                /*source.sendFailure(new net.minecraft.network.chat.TextComponent((failure instanceof CompletionException ? failure.getCause() : failure).getMessage()));
                *///?}
            }
        }));
    }
}
