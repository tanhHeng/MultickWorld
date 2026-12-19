package com.multickworld.text;

import com.google.gson.Gson;
import com.google.gson.reflect.TypeToken;
import com.multickworld.MultickWorld;
import com.multickworld.world.WorldName;
import java.io.IOException;
import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;
import java.util.HashMap;
import java.util.Locale;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.concurrent.ConcurrentHashMap;
import java.util.regex.Pattern;
import net.minecraft.ChatFormatting;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.network.chat.ClickEvent;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.HoverEvent;
import net.minecraft.network.chat.MutableComponent;
import net.minecraft.server.level.ServerPlayer;

public final class Messages {
    private static final String[] LANGUAGES = {"en_us", "zh_cn"};
    private static final Pattern FORMAT = Pattern.compile("%(?:(\\d+)\\$)?s|%%|%");
    private static final Set<String> WARNED = ConcurrentHashMap.newKeySet();
    private static volatile Map<String, Map<String, String>> languages = Map.of();

    private Messages() {
    }

    public static void load() {
        var builtins = new HashMap<String, Map<String, String>>();
        for (String language : LANGUAGES) {
            String path = "/assets/multickworld/lang/" + language + ".json";
            try (var reader = new InputStreamReader(Messages.class.getResourceAsStream(path), StandardCharsets.UTF_8)) {
                Map<String, String> values = new Gson().fromJson(reader, new TypeToken<Map<String, String>>() {}.getType());
                builtins.put(language, Map.copyOf(values));
            } catch (IOException failure) {
                MultickWorld.LOGGER.warn("Cannot read {}", path, failure);
            }
        }
        languages = Map.copyOf(builtins);
    }

    public static String language(CommandSourceStack source) {
        return source.getEntity() instanceof ServerPlayer player ? language(player) : "en_us";
    }

    public static String language(ServerPlayer player) {
        //? if >=1.20.2 {
        return player.clientInformation().language().toLowerCase(Locale.ROOT);
        //?} else {
        /*return ((ClientLanguage) player).multickworld$language().toLowerCase(Locale.ROOT);
        *///?}
    }

    public static Optional<Component> message(String language, String key, Object... args) {
        return Optional.of(render(language, key, args));
    }

    public static Component failure(String language, String key, Object... args) {
        return render(language, key, args);
    }

    private static Component render(String language, String key, Object[] args) {
        var snapshot = languages;
        String format = snapshot.getOrDefault(language, Map.of()).get(key);
        if (format == null) format = snapshot.getOrDefault("en_us", Map.of()).get(key);
        if (format == null) {
            if (WARNED.add(key)) MultickWorld.LOGGER.warn("Missing message: {}", key);
            return literal(key);
        }
        MutableComponent line = format(language, format, args);
        return switch (key) {
            case "multickworld.world.creating", "multickworld.world.starting" -> line.withStyle(ChatFormatting.GRAY);
            case "multickworld.world.moved" -> line.withStyle(ChatFormatting.YELLOW);
            case "multickworld.list.running" -> bullet(ChatFormatting.GREEN, line);
            case "multickworld.list.stopped" -> bullet(ChatFormatting.GRAY, line);
            default -> line;
        };
    }

    private static Component bullet(ChatFormatting color, Component line) {
        return literal("").append(literal("● ").withStyle(color)).append(line);
    }

    private static MutableComponent literal(String text) {
        //? if >=1.19 {
        return Component.literal(text);
        //?} else {
        /*return new net.minecraft.network.chat.TextComponent(text);
        *///?}
    }

    private static MutableComponent format(String language, String format, Object[] args) {
        var result = literal("");
        var matcher = FORMAT.matcher(format);
        int end = 0;
        int next = 0;
        while (matcher.find()) {
            if (matcher.start() != end) result.append(format.substring(end, matcher.start()));
            end = matcher.end();
            if (matcher.group().equals("%%")) {
                result.append("%");
                continue;
            }
            int index = matcher.group(1) == null ? next++ : Integer.parseInt(matcher.group(1)) - 1;
            if (matcher.group().equals("%") || index < 0 || index >= args.length) {
                throw new IllegalArgumentException("Invalid placeholder: " + matcher.group());
            }
            Object arg = args[index];
            if (arg instanceof WorldName name) result.append(world(language, name));
            else if (arg instanceof Component component) result.append(component);
            else result.append((String) arg);
        }
        if (end != format.length()) result.append(format.substring(end));
        return result;
    }

    public static Component world(String language, WorldName name) {
        var result = literal(name.value()).withStyle(ChatFormatting.AQUA);
        String command = "/world tp " + name.value();
        //? if >=1.21.5 {
        result.withStyle(style -> style.withClickEvent(new ClickEvent.SuggestCommand(command)));
        message(language, "multickworld.world.hover", name.value()).ifPresent(hover ->
                result.withStyle(style -> style.withHoverEvent(new HoverEvent.ShowText(hover))));
        //?} else {
        /*result.withStyle(style -> style.withClickEvent(new ClickEvent(ClickEvent.Action.SUGGEST_COMMAND, command)));
        message(language, "multickworld.world.hover", name.value()).ifPresent(hover ->
                result.withStyle(style -> style.withHoverEvent(new HoverEvent(HoverEvent.Action.SHOW_TEXT, hover))));
        *///?}
        return result;
    }
}
