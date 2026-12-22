package com.multickworld.command;

import com.mojang.brigadier.Command;
import com.mojang.brigadier.CommandDispatcher;
import com.mojang.brigadier.builder.RequiredArgumentBuilder;
import com.mojang.brigadier.context.CommandContext;
import com.mojang.brigadier.exceptions.CommandSyntaxException;
import com.mojang.brigadier.suggestion.Suggestions;
import com.mojang.brigadier.suggestion.SuggestionsBuilder;
import com.multickworld.MultickWorld;
import com.multickworld.jvm.CommandSourceStackMixin;
import com.multickworld.net.Handoff;
import com.multickworld.social.Presence;
import com.multickworld.social.Presence.PlacedPlayer;
import com.multickworld.text.Messages;
import com.multickworld.world.WorldManager;
import java.util.ArrayList;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Optional;
import java.util.Queue;
import java.util.Set;
import java.util.UUID;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.ConcurrentLinkedQueue;
import java.util.function.Consumer;
import java.util.stream.Stream;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerTickEvents;
import net.minecraft.commands.CommandSource;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.commands.Commands;
import net.minecraft.commands.SharedSuggestionProvider;
import net.minecraft.commands.arguments.EntityArgument;
import net.minecraft.commands.arguments.selector.EntitySelector;
import net.minecraft.network.Connection;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.ComponentUtils;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.commands.TeleportCommand;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.Entity;

/** Lets vanilla {@code /teleport} and {@code /tp} name players in other worlds, or everyone as {@code @A} (D33-D36, D39). */
public final class CrossTeleport {
    /** The selector's text, kept by its parser as the player name, which vanilla never sets on a selector. */
    public static final String ALL_WORLDS = "@A";

    /** Replies waiting for the end of a tick of the world their recipient is placed in. */
    private static final Queue<Reply> REPLIES = new ConcurrentLinkedQueue<>();

    private record Reply(UUID player, Connection connection, Component message) {
    }

    /** A target's outcome: both names after a teleport, otherwise the failure. */
    private record Landing(Component target, Component destination, Component failure) {
    }

    private CrossTeleport() {
    }

    /** Registers the Fabric hooks; called once from the mod initializer. */
    public static void install() {
        ServerTickEvents.END_SERVER_TICK.register(CrossTeleport::deliver);
    }

    /** Wraps vanilla's commands: registering an existing node replaces only its command. */
    static void register(CommandDispatcher<CommandSourceStack> dispatcher) {
        var teleport = dispatcher.getRoot().getChild("teleport");
        var self = teleport.getChild("destination").getCommand();
        var targeted = teleport.getChild("targets").getChild("destination").getCommand();
        dispatcher.register(Commands.literal("teleport")
                .then(Commands.argument("destination", EntityArgument.entity()).executes(ctx -> teleport(ctx, false, self)))
                .then(Commands.argument("targets", EntityArgument.entities())
                        .then(Commands.argument("destination", EntityArgument.entity()).executes(ctx -> teleport(ctx, true, targeted)))));
    }

    private static int teleport(CommandContext<CommandSourceStack> ctx, boolean targeted, Command<CommandSourceStack> vanilla)
            throws CommandSyntaxException {
        CommandSourceStack source = ctx.getSource();
        MinecraftServer here = source.getServer();
        EntitySelector selector = targeted ? ctx.getArgument("targets", EntitySelector.class) : null;
        boolean all = targeted && isAllWorlds(selector) && selector.playerName.equals(ALL_WORLDS);
        // These @A never resolve: they throw their own failure, before vanilla asks a console for an entity to teleport.
        if (targeted && isAllWorlds(selector) && !all) EntityArgument.getEntities(ctx, "targets");
        if (isAllWorlds(ctx.getArgument("destination", EntitySelector.class))) EntityArgument.getEntity(ctx, "destination");
        //? if <1.21 {
        /*// Later versions check this while parsing; vanilla's own check is part of resolving the selector.
        // Another mod can let players below level 2 use /tp, but selectors still need that level.
        if (all && !source.hasPermission(2)) throw EntityArgument.ERROR_SELECTORS_NOT_ALLOWED.create();
        *///?}
        PlacedPlayer remoteTarget = targeted ? elsewhere(ctx, "targets") : null;
        PlacedPlayer remoteDestination = elsewhere(ctx, "destination");
        if (!all && remoteTarget == null && remoteDestination == null) return vanilla.run(ctx);

        PlacedPlayer destination = remoteDestination;
        if (destination == null) {
            if (!(EntityArgument.getEntity(ctx, "destination") instanceof ServerPlayer player)) return vanilla.run(ctx);
            destination = placed(player, here);
        }
        List<PlacedPlayer> targets = new ArrayList<>();
        if (all) {
            for (PlacedPlayer player : Presence.players()) {
                if (!player.fake() && player.world().isRunning()) targets.add(player);
            }
        } else if (remoteTarget != null) {
            targets.add(remoteTarget);
        } else {
            for (Entity entity : targeted ? EntityArgument.getEntities(ctx, "targets") : List.of(source.getEntityOrException())) {
                if (!(entity instanceof ServerPlayer player)) return refuse(source, "multickworld.tp.not_player");
                PlacedPlayer target = placed(player, here);
                if (target.fake() || Handoff.canMove(player)) targets.add(target);
            }
        }
        for (PlacedPlayer target : targets) {
            if (target.fake() && target.world() != destination.world()) {
                return refuse(source, "multickworld.error.fake_player", target.name());
            }
        }
        if (targets.isEmpty()) throw EntityArgument.NO_ENTITIES_FOUND.create();
        send(source, targets, destination);
        return targets.size();
    }

    /** Refuses without throwing: {@code /execute as} drops thrown errors. */
    private static int refuse(CommandSourceStack source, String key, Object... args) {
        source.sendFailure(Messages.failure(Messages.language(source), key, args));
        return 0;
    }

    /** Whether {@code selector} is {@code @A}, with or without options: only it has both a selector and a name. */
    private static boolean isAllWorlds(EntitySelector selector) {
        return selector.usesSelector() && selector.playerName != null;
    }

    /** Why {@code selector} cannot resolve like a vanilla one, if it is {@code @A}. */
    public static Optional<Component> allWorldsFailure(CommandSourceStack source, EntitySelector selector) {
        if (!isAllWorlds(selector)) return Optional.empty();
        return Optional.of(Messages.failure(Messages.language(source), selector.playerName.equals(ALL_WORLDS)
                ? "multickworld.tp.all_worlds_only" : "multickworld.tp.all_worlds_options"));
    }

    /** Mixin linkage for completing {@code targets} and {@code destination}: vanilla's entries plus players in other worlds. */
    public static CompletableFuture<Suggestions> suggest(RequiredArgumentBuilder<CommandSourceStack, ?> argument,
            CommandContext<CommandSourceStack> ctx, SuggestionsBuilder builder) {
        MinecraftServer here = ctx.getSource().getServer();
        var names = Presence.players().stream().filter(player -> player.world() != here).map(PlacedPlayer::name);
        if (argument.getName().equals("targets")) names = Stream.concat(Stream.of(ALL_WORLDS), names);
        return argument.getType().listSuggestions(ctx, builder).thenCombine(SharedSuggestionProvider.suggest(names, builder),
                (vanilla, added) -> Suggestions.merge(builder.getInput(), List.of(vanilla, added)));
    }

    private static PlacedPlayer placed(ServerPlayer player, MinecraftServer world) {
        return new PlacedPlayer(player.getUUID(), player.getScoreboardName(), world,
                player.connection.connection instanceof Presence.FakeConnection);
    }

    /** The player a plain-name argument refers to, if they are not in this world but in another running one. */
    private static PlacedPlayer elsewhere(CommandContext<CommandSourceStack> ctx, String argument) {
        EntitySelector selector = ctx.getArgument(argument, EntitySelector.class);
        String name = selector.playerName;
        MinecraftServer here = ctx.getSource().getServer();
        if (name == null || selector.usesSelector() || here.getPlayerList().getPlayerByName(name) != null) return null;
        for (PlacedPlayer player : Presence.players()) {
            if (player.world() != here && player.world().isRunning() && player.name().equalsIgnoreCase(name)) return player;
        }
        return null;
    }

    private static void send(CommandSourceStack source, List<PlacedPlayer> targets, PlacedPlayer destination) {
        MinecraftServer here = source.getServer();
        ServerPlayer executor = executor(source);
        String language = Messages.language(source);
        List<CompletableFuture<Landing>> landings = new ArrayList<>(targets.size());
        for (PlacedPlayer target : targets) {
            boolean notify = executor == null || !target.id().equals(executor.getUUID());
            var landing = new CompletableFuture<Landing>();
            landings.add(landing);
            Consumer<ServerPlayer> arrival = player -> {
                Landing result = null;
                try {
                    if (player != null) result = land(player, destination, language, notify);
                } catch (RuntimeException unexpected) {
                    // It must neither disconnect the player being placed nor withhold the other targets' feedback.
                    MultickWorld.LOGGER.error("Could not teleport {} to {}", target.name(), destination.name(), unexpected);
                }
                landing.complete(result);
            };
            Handoff.queue(target.world(), () -> {
                ServerPlayer player = target.world().getPlayerList().getPlayer(target.id());
                // Since the command ran, Carpet can have replaced the player with a shadow of the same UUID.
                boolean ready = player != null && placed(player, target.world()).fake() == target.fake()
                        && (target.fake() || Handoff.canMove(player));
                if (!ready) landing.complete(null);
                else if (target.world() == destination.world()) arrival.accept(player);
                else Handoff.move(player, destination.world(), arrival);
            }, () -> landing.complete(null));
        }
        CommandSource output = ((CommandSourceStackMixin) source).multickworld$source();
        Relay relay = executor == null ? null : new Relay(executor.getUUID(), executor.connection.connection,
                output.acceptsSuccess(), output.acceptsFailure(), output.shouldInformAdmins());
        CompletableFuture.allOf(landings.toArray(CompletableFuture[]::new)).thenRun(() -> Handoff.queue(here,
                () -> report(relay == null ? source : source.withSource(output(here, relay)), landings, true),
                () -> {
                    // The source world stopped first: follow the player who ran the command to their next world.
                    if (relay != null) report(source.withSource(relay), landings, false);
                }));
    }

    private static Landing land(ServerPlayer player, PlacedPlayer destination, String language, boolean notify) {
        ServerPlayer to = destination.world().getPlayerList().getPlayer(destination.id());
        // A closed connection stays in the player list until the next connection tick.
        if (to == null || !to.connection.connection.isConnected()) {
            var world = WorldManager.get().nameOf(destination.world());
            if (notify) {
                player.createCommandSourceStack().sendFailure(Messages.failure(Messages.language(player),
                        "multickworld.tp.destination_gone", destination.name(), world));
            }
            return new Landing(null, null, Messages.failure(language, "multickworld.tp.destination_gone", destination.name(), world));
        }
        try {
            TeleportCommand.teleportToEntity(to.createCommandSourceStack().withSuppressedOutput(), List.of(player), to);
        } catch (CommandSyntaxException invalidPosition) {
            return new Landing(null, null, ComponentUtils.fromMessage(invalidPosition.getRawMessage()));
        }
        return new Landing(player.getDisplayName(), to.getDisplayName(), null);
    }

    private static void report(CommandSourceStack source, List<CompletableFuture<Landing>> landings, boolean broadcast) {
        List<Landing> arrived = new ArrayList<>(landings.size());
        Set<Component> failures = new LinkedHashSet<>();
        for (var landing : landings) {
            Landing result = landing.join();
            if (result == null) continue;
            if (result.failure() == null) arrived.add(result);
            else failures.add(result.failure());
        }
        failures.forEach(source::sendFailure);
        if (arrived.isEmpty()) return;

        Landing first = arrived.get(0);
        boolean single = arrived.size() == 1;
        String key = single ? "commands.teleport.success.entity.single" : "commands.teleport.success.entity.multiple";
        Object subject = single ? first.target() : (Object) arrived.size();
        //? if >=1.19 {
        Component message = Component.translatable(key, subject, first.destination());
        //?} else {
        /*Component message = new net.minecraft.network.chat.TranslatableComponent(key, subject, first.destination());
        *///?}
        //? if >=1.20 {
        source.sendSuccess(() -> message, broadcast);
        //?} else {
        /*source.sendSuccess(message, broadcast);
        *///?}
    }

    /** The player who receives the replies of {@code source}; {@code /execute as} changes its entity but not this player. */
    private static ServerPlayer executor(CommandSourceStack source) {
        CommandSource output = ((CommandSourceStackMixin) source).multickworld$source();
        for (ServerPlayer player : source.getServer().getPlayerList().getPlayers()) {
            if (output(player) == output) return player;
        }
        return null;
    }

    private static CommandSource output(ServerPlayer player) {
        //? if >=1.21.2 {
        return player.commandSource();
        //?} else {
        /*return player;
        *///?}
    }

    /** Where to reply to a player now: vanilla's admin broadcast skips them only if this is their current output. */
    private static CommandSource output(MinecraftServer world, Relay relay) {
        ServerPlayer player = world.getPlayerList().getPlayer(relay.player());
        return player != null && player.connection.connection == relay.connection() ? output(player) : relay;
    }

    /** Delivers the replies whose recipients are placed in {@code world}; those of players between worlds keep waiting. */
    private static void deliver(MinecraftServer world) {
        for (Reply reply : REPLIES) {
            if (!reply.connection().isConnected()) {
                REPLIES.remove(reply);
                continue;
            }
            ServerPlayer player = world.getPlayerList().getPlayer(reply.player());
            if (player == null || player.connection.connection != reply.connection() || !Handoff.canMove(player)) continue;
            REPLIES.remove(reply);
            //? if >=1.19 {
            player.sendSystemMessage(reply.message());
            //?} else {
            /*player.sendMessage(reply.message(), net.minecraft.Util.NIL_UUID);
            *///?}
        }
    }

    /** Replies to a player who is not in the world where they ran the command; the flags are those of their output there. */
    private record Relay(UUID player, Connection connection, boolean acceptsSuccess, boolean acceptsFailure,
                         boolean shouldInformAdmins) implements CommandSource {
        //? if >=1.19 {
        @Override public void sendSystemMessage(Component message) {
        //?} else {
        /*@Override public void sendMessage(Component message, UUID sender) {
        *///?}
            REPLIES.add(new Reply(player, connection, message));
        }
    }
}
