package com.multickworld.command;

import com.mojang.brigadier.arguments.LongArgumentType;
import com.mojang.brigadier.arguments.StringArgumentType;
import com.mojang.brigadier.builder.RequiredArgumentBuilder;
import com.mojang.brigadier.context.CommandContext;
import com.mojang.brigadier.exceptions.CommandSyntaxException;
import com.mojang.brigadier.exceptions.SimpleCommandExceptionType;
import com.mojang.brigadier.tree.LiteralCommandNode;
import com.multickworld.net.Handoff;
import com.multickworld.social.Presence;
import com.multickworld.text.Messages;
import com.multickworld.world.WorldException;
import com.multickworld.world.WorldManager;
import com.multickworld.world.WorldName;
import com.multickworld.world.WorldStatus;
import java.util.List;
import java.util.OptionalLong;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.CompletionException;
import java.util.function.Consumer;
//? if >=1.19 {
import net.fabricmc.fabric.api.command.v2.CommandRegistrationCallback;
//?} else {
/*import net.fabricmc.fabric.api.command.v1.CommandRegistrationCallback;
*///?}
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.commands.Commands;
import net.minecraft.commands.SharedSuggestionProvider;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerPlayer;

/** {@code /world create|delete|tp|list} and the {@code /wtp} alias of {@code /world tp}, registered on every server (D10 permissions). */
public final class WorldCommand {
    private WorldCommand() {
    }

    public static void register() {
        //? if >=1.19 {
        CommandRegistrationCallback.EVENT.register((dispatcher, registryAccess, environment) -> {
        //?} else {
        /*CommandRegistrationCallback.EVENT.register((dispatcher, dedicated) -> {
        *///?}
            LiteralCommandNode<CommandSourceStack> world = dispatcher.register(Commands.literal("world")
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
                    .then(Commands.literal("list").executes(WorldCommand::list)));
            dispatcher.register(Commands.literal("wtp").redirect(world.getChild("tp")));
            CrossTeleport.register(dispatcher);
        });
    }

    private static RequiredArgumentBuilder<CommandSourceStack, String> worldArgument() {
        return Commands.argument("name", StringArgumentType.word()).suggests((ctx, builder) ->
                SharedSuggestionProvider.suggest(WorldManager.get().list().stream().map(status -> status.name().value()), builder));
    }

    private static WorldName name(CommandContext<CommandSourceStack> ctx) throws CommandSyntaxException {
        try {
            return new WorldName(StringArgumentType.getString(ctx, "name"));
        } catch (WorldException invalid) {
            throw new SimpleCommandExceptionType(Messages.failure(Messages.language(ctx.getSource()),
                    invalid.key(), invalid.args())).create();
        }
    }

    private static int create(CommandContext<CommandSourceStack> ctx, OptionalLong seed) throws CommandSyntaxException {
        WorldName name = name(ctx);
        CommandSourceStack source = ctx.getSource();
        success(source, true, "multickworld.world.creating", name);
        reply(source, WorldManager.get().create(name, seed),
                server -> success(source, true, "multickworld.world.created", name));
        return 1;
    }

    private static int delete(CommandContext<CommandSourceStack> ctx) throws CommandSyntaxException {
        WorldName name = name(ctx);
        CommandSourceStack source = ctx.getSource();
        reply(source, WorldManager.get().delete(name),
                done -> success(source, true, "multickworld.world.deleted", name));
        return 1;
    }

    private static int tp(CommandContext<CommandSourceStack> ctx) throws CommandSyntaxException {
        WorldName name = name(ctx);
        CommandSourceStack source = ctx.getSource();
        ServerPlayer player = source.getPlayerOrException();
        if (player.connection.connection instanceof Presence.FakeConnection) {
            // Bots run commands only through /execute as, which drops thrown errors.
            source.sendFailure(Messages.failure(Messages.language(source), "multickworld.error.fake_player", player.getScoreboardName()));
            return 0;
        }
        MinecraftServer here = source.getServer();
        WorldManager worlds = WorldManager.get();
        if (worlds.nameOf(here).equals(name)) {
            throw new SimpleCommandExceptionType(Messages.failure(Messages.language(source),
                    "multickworld.world.already_in", name)).create();
        }
        CompletableFuture<MinecraftServer> destination = worlds.open(name);
        if (!destination.isDone()) {
            success(source, false, "multickworld.world.starting", name);
        }
        reply(source, destination, server -> {
            if (here.getPlayerList().getPlayer(player.getUUID()) == player) Handoff.move(player, server, null);
        });
        return 1;
    }

    private static int list(CommandContext<CommandSourceStack> ctx) {
        CommandSourceStack source = ctx.getSource();
        List<WorldStatus> worlds;
        try {
            worlds = WorldManager.get().list();
        } catch (WorldException failure) {
            source.sendFailure(Messages.failure(Messages.language(source), failure.key(), failure.args()));
            return 0;
        }
        success(source, false, "multickworld.list.header", Integer.toString(worlds.size()));
        for (WorldStatus status : worlds) {
            if (status.running()) success(source, false, "multickworld.list.running", status.name(), Integer.toString(status.players()));
            else success(source, false, "multickworld.list.stopped", status.name());
        }
        return 1;
    }

    private static void success(CommandSourceStack source, boolean broadcast, String key, Object... args) {
        Messages.message(Messages.language(source), key, args).ifPresent(message -> {
            //? if <1.20 {
            /*source.sendSuccess(message, broadcast);
            *///?} else {
            source.sendSuccess(() -> message, broadcast);
            //?}
        });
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
                var error = (WorldException) (failure instanceof CompletionException ? failure.getCause() : failure);
                source.sendFailure(Messages.failure(Messages.language(source), error.key(), error.args()));
            }
        }));
    }
}
